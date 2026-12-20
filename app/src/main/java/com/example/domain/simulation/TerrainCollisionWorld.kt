package com.example.domain.simulation

import com.example.domain.level.LevelDefinition
import com.example.domain.level.LevelTerrainDefinition
import com.example.domain.level.TerrainSegmentDefinition
import com.example.domain.level.TerrainSegmentKind
import kotlin.math.abs

/**
 * Deterministic, pure-Kotlin world-space terrain and platform collision resolver.
 *
 * Supports:
 * - Flat ground surfaces, one-way platform tops, and bridge tops.
 * - Ascending and descending sloped terrain via [SlopeSurfaceResolver] (defaulting to
 *   [LinearSlopeSurfaceResolver]) with seamless flat-to-slope and slope-to-flat transitions.
 * - Explicit non-collidable [gaps] and configurable solid vertical side walls ([solidWalls]).
 * - Direct mapping from Phase 2 [LevelTerrainDefinition] / [LevelDefinition] without mutating them.
 */
class TerrainCollisionWorld(
  surfaces: List<TerrainSurface>,
  gaps: List<TerrainGapSpan> = emptyList(),
  slopeSegments: List<TerrainSegmentDefinition> = emptyList(),
  val config: TerrainCollisionConfig = TerrainCollisionConfig(),
  val slopeResolver: SlopeSurfaceResolver = LinearSlopeSurfaceResolver(),
  solidWalls: List<SolidVerticalWall> = emptyList(),
) {
  /**
   * Deterministically sorted flat collidable surfaces: ascending `startX`, descending `surfaceY`, then `id`.
   */
  val surfaces: List<TerrainSurface> = surfaces.sortedWith(
    compareBy<TerrainSurface> { it.startX }
      .thenByDescending { it.surfaceY }
      .thenBy { it.id },
  )

  val gaps: List<TerrainGapSpan> = gaps.sortedWith(
    compareBy<TerrainGapSpan> { it.startX }.thenBy { it.id },
  )

  /**
   * Deterministic slope terrain segments evaluated by [slopeResolver].
   */
  val slopeSegments: List<TerrainSegmentDefinition> = slopeSegments.sortedWith(
    compareBy<TerrainSegmentDefinition> { it.startX }.thenBy { it.id },
  )

  /**
   * Solid vertical side walls sorted by ascending `x`, then `id`.
   */
  val solidWalls: List<SolidVerticalWall> = solidWalls.sortedWith(
    compareBy<SolidVerticalWall> { it.x }.thenBy { it.id },
  )

  /**
   * Returns all flat collidable surfaces horizontally overlapping [worldX] (sorted highest `surfaceY` first).
   */
  fun surfacesAtX(worldX: Float): List<TerrainSurface> {
    require(worldX.isFinite()) { "worldX must be finite, got $worldX." }
    return surfaces
      .filter { it.supportsX(worldX, config.characterFootHalfWidthUnits) }
      .sortedWith(compareByDescending<TerrainSurface> { it.surfaceY }.thenBy { it.id })
  }

  /**
   * Samples all active sloped segments supporting [worldX] via [slopeResolver] (sorted highest `surfaceY` first).
   */
  fun sampleSlopesAtX(worldX: Float): List<Pair<TerrainSegmentDefinition, SlopeSurfaceSample>> {
    require(worldX.isFinite()) { "worldX must be finite, got $worldX." }
    val halfFoot = config.characterFootHalfWidthUnits
    return slopeSegments.mapNotNull { seg ->
      val inSpan = worldX + halfFoot >= seg.startX && worldX - halfFoot <= seg.endX
      if (!inSpan) {
        null
      } else {
        val sampleX = worldX.coerceIn(seg.startX, seg.endX)
        slopeResolver.sampleSlopeAt(seg, sampleX)?.let { seg to it }
      }
    }.sortedWith(compareByDescending<Pair<TerrainSegmentDefinition, SlopeSurfaceSample>> { it.second.surfaceY }.thenBy { it.first.id })
  }

  /**
   * Returns `true` if [worldX] lies strictly inside any explicit [TerrainGapSpan].
   */
  fun isInsideGap(worldX: Float): Boolean {
    require(worldX.isFinite()) { "worldX must be finite, got $worldX." }
    return gaps.any { it.containsX(worldX) }
  }

  /**
   * Returns the first [SolidVerticalWall] blocking forward motion from [prevWorldX] to [nextWorldX]
   * for a character spanning `[worldY, worldY + characterHeightUnits]`.
   */
  fun findBlockingWall(
    prevWorldX: Float,
    nextWorldX: Float,
    worldY: Float,
    characterHeightUnits: Float,
  ): SolidVerticalWall? {
    require(prevWorldX.isFinite() && nextWorldX.isFinite() && worldY.isFinite()) {
      "Wall collision query coordinates must be finite."
    }
    val halfFoot = config.characterFootHalfWidthUnits
    return solidWalls.firstOrNull { wall ->
      wall.overlapsVertically(worldY, characterHeightUnits) &&
        (prevWorldX + halfFoot <= wall.frontFaceX + WALL_ENTRY_EPSILON) &&
        (nextWorldX + halfFoot > wall.frontFaceX)
    }
  }

  /**
   * Finds any flat or sloped surface supporting a character standing at ([worldX], [surfaceY])
   * within [TerrainCollisionConfig.groundedSupportToleranceUnits].
   */
  fun findSupportingSurfaceAt(
    worldX: Float,
    surfaceY: Float,
    preferredSurfaceId: String? = null,
  ): TerrainSurface? {
    require(worldX.isFinite() && surfaceY.isFinite()) {
      "worldX ($worldX) and surfaceY ($surfaceY) must be finite."
    }
    val tolerance = config.groundedSupportToleranceUnits
    val flatCandidates = surfacesAtX(worldX).filter { abs(it.surfaceY - surfaceY) <= tolerance }
    val slopeCandidates = sampleSlopesAtX(worldX)
      .filter { (_, sample) -> abs(sample.surfaceY - surfaceY) <= tolerance }
      .map { (seg, sample) -> slopeToSurface(seg, sample) }

    val allCandidates = (flatCandidates + slopeCandidates)
      .sortedWith(compareByDescending<TerrainSurface> { it.surfaceY }.thenBy { it.id })
    if (allCandidates.isEmpty()) return null
    if (preferredSurfaceId != null) {
      allCandidates.firstOrNull { it.id == preferredSurfaceId }?.let { return it }
    }
    return allCandidates.first()
  }

  /**
   * Resolves deterministic [GroundContactInput] for one character prior to executing a fixed
   * vertical physics step, handling flat surfaces, platform tops, ascending/descending slopes,
   * flat-to-slope / slope-to-flat transitions, and edge departures.
   */
  fun resolveGroundContact(
    nextWorldX: Float,
    currentY: Float,
    isGrounded: Boolean,
    previousSurfaceId: String? = null,
    previousWorldX: Float = nextWorldX,
  ): SurfaceContactResolution {
    require(nextWorldX.isFinite() && previousWorldX.isFinite() && currentY.isFinite()) {
      "nextWorldX ($nextWorldX), previousWorldX ($previousWorldX), and currentY ($currentY) must be finite."
    }

    if (isGrounded) {
      return resolveGroundedContact(
        prevWorldX = previousWorldX,
        nextWorldX = nextWorldX,
        currentY = currentY,
        previousSurfaceId = previousSurfaceId,
      )
    }

    return resolveAirborneContact(
      prevWorldX = previousWorldX,
      nextWorldX = nextWorldX,
      currentY = currentY,
    )
  }

  private fun resolveGroundedContact(
    prevWorldX: Float,
    nextWorldX: Float,
    currentY: Float,
    previousSurfaceId: String?,
  ): SurfaceContactResolution {
    val tolerance = config.groundedSupportToleranceUnits
    val prevSlopeSeg = previousSurfaceId?.let { id -> slopeSegments.firstOrNull { it.id == id } }

    // 1. Check active slope segments at nextWorldX for continuous slope following (flat->slope or slope->slope).
    val slopeMatches = sampleSlopesAtX(nextWorldX).filter { (seg, _) ->
      val prevSampleX = prevWorldX.coerceIn(seg.startX, seg.endX)
      val prevSample = slopeResolver.sampleSlopeAt(seg, prevSampleX)
      val matchesPrevElevation = prevSample != null && abs(prevSample.surfaceY - currentY) <= tolerance
      val continuesSameSlope = previousSurfaceId == seg.id && prevSample != null &&
        abs(prevSample.surfaceY - currentY) <= maxOf(tolerance, abs(seg.endY - seg.startY) * 0.25f)
      val continuesFromPrevSlope = prevSlopeSeg != null &&
        abs(seg.startY - prevSlopeSeg.endY) <= tolerance &&
        prevWorldX <= prevSlopeSeg.endX + tolerance
      matchesPrevElevation || continuesSameSlope || continuesFromPrevSlope
    }

    if (slopeMatches.isNotEmpty()) {
      val chosen = slopeMatches.firstOrNull { it.first.id == previousSurfaceId } ?: slopeMatches.first()
      val (seg, sample) = chosen
      return SurfaceContactResolution(
        groundContact = GroundContactInput.GroundedAt(sample.surfaceY),
        supportingSurface = slopeToSurface(seg, sample),
        contactKind = SurfaceContactKind.GROUNDED_ON_SURFACE,
        slopeSample = sample,
      )
    }

    // 2. Check flat surfaces at nextWorldX (handles flat->flat and seamless slope->flat exit transitions).
    val flatCandidates = surfacesAtX(nextWorldX)
    val directFlat = flatCandidates.filter { abs(it.surfaceY - currentY) <= tolerance }
    if (directFlat.isNotEmpty()) {
      val chosen = directFlat.firstOrNull { it.id == previousSurfaceId } ?: directFlat.first()
      return SurfaceContactResolution(
        groundContact = GroundContactInput.GroundedAt(chosen.surfaceY),
        supportingSurface = chosen,
        contactKind = SurfaceContactKind.GROUNDED_ON_SURFACE,
      )
    }

    // 3. Seamless slope-to-flat transition when stepping past a steep slope's endX onto an adjoining flat surface.
    if (prevSlopeSeg != null) {
      val slopeExitY = if (nextWorldX >= prevSlopeSeg.endX) prevSlopeSeg.endY else prevSlopeSeg.startY
      val adjoiningFlat = flatCandidates.firstOrNull { abs(it.surfaceY - slopeExitY) <= tolerance }
      if (adjoiningFlat != null) {
        return SurfaceContactResolution(
          groundContact = GroundContactInput.GroundedAt(adjoiningFlat.surfaceY),
          supportingSurface = adjoiningFlat,
          contactKind = SurfaceContactKind.GROUNDED_ON_SURFACE,
        )
      }
    }

    // 4. No continuous ground or slope support at nextWorldX -> step off edge into falling physics.
    return SurfaceContactResolution(
      groundContact = GroundContactInput.Airborne,
      supportingSurface = null,
      contactKind = SurfaceContactKind.STEPPED_OFF_EDGE,
      steppedOffSurfaceId = previousSurfaceId,
    )
  }

  private fun resolveAirborneContact(
    prevWorldX: Float,
    nextWorldX: Float,
    currentY: Float,
  ): SurfaceContactResolution {
    val overshootTol = config.sweepTopOvershootToleranceUnits
    val maxReachableFlatY = currentY + overshootTol

    val bestFlat = surfacesAtX(nextWorldX)
      .firstOrNull { it.surfaceY <= maxReachableFlatY }

    // For slopes, ensure character's feet were at/above the slope at prevWorldX so they never
    // snap upward from underneath a slope, while still catching swept landings on ascending slopes.
    val bestSlope = sampleSlopesAtX(nextWorldX).firstOrNull { (seg, nextSample) ->
      val prevSampleX = prevWorldX.coerceIn(seg.startX, seg.endX)
      val prevSampleY = slopeResolver.sampleSlopeAt(seg, prevSampleX)?.surfaceY ?: nextSample.surfaceY
      val wasAboveSlopeAtStart = currentY + overshootTol >= prevSampleY
      val withinStepRise = nextSample.surfaceY <= maxOf(currentY, prevSampleY) + maxOf(overshootTol, abs(nextSample.surfaceY - prevSampleY) + overshootTol)
      wasAboveSlopeAtStart && withinStepRise
    }

    val chosenSlopeY = bestSlope?.second?.surfaceY
    val chosenFlatY = bestFlat?.surfaceY

    return when {
      bestFlat != null && (chosenSlopeY == null || chosenFlatY!! >= chosenSlopeY) -> {
        SurfaceContactResolution(
          groundContact = GroundContactInput.GroundedAt(bestFlat.surfaceY),
          supportingSurface = bestFlat,
          contactKind = SurfaceContactKind.AIRBORNE,
        )
      }

      bestSlope != null -> {
        val (seg, sample) = bestSlope
        SurfaceContactResolution(
          groundContact = GroundContactInput.GroundedAt(sample.surfaceY),
          supportingSurface = slopeToSurface(seg, sample),
          contactKind = SurfaceContactKind.AIRBORNE,
          slopeSample = sample,
        )
      }

      else -> {
        SurfaceContactResolution(
          groundContact = GroundContactInput.Airborne,
          supportingSurface = null,
          contactKind = SurfaceContactKind.AIRBORNE,
        )
      }
    }
  }

  private fun slopeToSurface(
    segment: TerrainSegmentDefinition,
    sample: SlopeSurfaceSample,
  ): TerrainSurface = TerrainSurface(
    id = segment.id,
    kind = CollidableSurfaceKind.SLOPE,
    startX = segment.startX,
    endX = segment.endX,
    surfaceY = sample.surfaceY,
    oneWay = segment.oneWay,
    surfaceTag = segment.surfaceTag,
  )

  companion object {
    private const val WALL_ENTRY_EPSILON: Float = 0.5f

    /**
     * Builds a [TerrainCollisionWorld] directly from a Phase 2 [LevelTerrainDefinition].
     */
    fun fromTerrainDefinition(
      terrain: LevelTerrainDefinition,
      config: TerrainCollisionConfig = TerrainCollisionConfig(),
      slopeResolver: SlopeSurfaceResolver = LinearSlopeSurfaceResolver(),
      solidWalls: List<SolidVerticalWall> = emptyList(),
    ): TerrainCollisionWorld {
      val surfaces = mutableListOf<TerrainSurface>()
      val gaps = mutableListOf<TerrainGapSpan>()
      val slopes = mutableListOf<TerrainSegmentDefinition>()

      for (seg in terrain.segments) {
        when (seg.kind) {
          TerrainSegmentKind.GROUND -> surfaces.add(
            TerrainSurface(
              id = seg.id,
              kind = CollidableSurfaceKind.GROUND,
              startX = seg.startX,
              endX = seg.endX,
              surfaceY = seg.startY,
              oneWay = seg.oneWay,
              surfaceTag = seg.surfaceTag,
            ),
          )

          TerrainSegmentKind.PLATFORM -> surfaces.add(
            TerrainSurface(
              id = seg.id,
              kind = CollidableSurfaceKind.PLATFORM_TOP,
              startX = seg.startX,
              endX = seg.endX,
              surfaceY = seg.startY,
              oneWay = true,
              surfaceTag = seg.surfaceTag,
            ),
          )

          TerrainSegmentKind.BRIDGE -> surfaces.add(
            TerrainSurface(
              id = seg.id,
              kind = CollidableSurfaceKind.BRIDGE_TOP,
              startX = seg.startX,
              endX = seg.endX,
              surfaceY = seg.startY,
              oneWay = true,
              surfaceTag = seg.surfaceTag,
            ),
          )

          TerrainSegmentKind.GAP -> gaps.add(
            TerrainGapSpan(
              id = seg.id,
              startX = seg.startX,
              endX = seg.endX,
              surfaceTag = seg.surfaceTag,
            ),
          )

          TerrainSegmentKind.SLOPE -> slopes.add(seg)
        }
      }

      return TerrainCollisionWorld(
        surfaces = surfaces,
        gaps = gaps,
        slopeSegments = slopes,
        config = config,
        slopeResolver = slopeResolver,
        solidWalls = solidWalls,
      )
    }

    /**
     * Builds a [TerrainCollisionWorld] directly from a Phase 2 [LevelDefinition].
     */
    fun fromLevelDefinition(
      level: LevelDefinition,
      config: TerrainCollisionConfig = TerrainCollisionConfig(),
      slopeResolver: SlopeSurfaceResolver = LinearSlopeSurfaceResolver(),
      solidWalls: List<SolidVerticalWall> = emptyList(),
    ): TerrainCollisionWorld = fromTerrainDefinition(
      terrain = level.terrain,
      config = config,
      slopeResolver = slopeResolver,
      solidWalls = solidWalls,
    )
  }
}
