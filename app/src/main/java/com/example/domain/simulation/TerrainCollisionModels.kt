package com.example.domain.simulation

import com.example.domain.level.LevelObjectPlacement
import com.example.domain.level.TerrainSegmentDefinition

/**
 * Collidable horizontal surface kinds resolved by Phase 3C world terrain collision.
 */
enum class CollidableSurfaceKind {
  /** Primary solid ground span. */
  GROUND,

  /** Elevated platform top surface (one-way pass-through from underneath). */
  PLATFORM_TOP,

  /** Bridge top surface (one-way pass-through from underneath). */
  BRIDGE_TOP,

  /** Sloped terrain surface evaluated via [SlopeSurfaceResolver]. */
  SLOPE,
}

/**
 * Immutable world-space horizontal surface span supporting landing and grounded traversal.
 * Coordinates use Mobius Heroes logical world units (`+X` forward, `+Y` upward).
 */
data class TerrainSurface(
  val id: String,
  val kind: CollidableSurfaceKind,
  val startX: Float,
  val endX: Float,
  val surfaceY: Float,
  val oneWay: Boolean = kind != CollidableSurfaceKind.GROUND,
  val surfaceTag: String? = null,
) {
  init {
    require(id.isNotBlank()) { "TerrainSurface.id must not be blank." }
    require(startX.isFinite() && endX.isFinite() && startX < endX) {
      "TerrainSurface '$id' requires finite startX ($startX) < endX ($endX)."
    }
    require(surfaceY.isFinite()) {
      "TerrainSurface '$id' requires finite surfaceY, got $surfaceY."
    }
  }

  val width: Float get() = endX - startX

  /**
   * Returns `true` when a character foot footprint centered at [worldX] with [footHalfWidth]
   * horizontally overlaps this surface span `[startX, endX]`.
   */
  fun supportsX(worldX: Float, footHalfWidth: Float = 0f): Boolean {
    require(worldX.isFinite()) { "worldX must be finite, got $worldX." }
    require(footHalfWidth.isFinite() && footHalfWidth >= 0f) {
      "footHalfWidth must be finite and >= 0, got $footHalfWidth."
    }
    return worldX + footHalfWidth >= startX && worldX - footHalfWidth <= endX
  }
}

/**
 * Explicit non-collidable gap span preserved from level terrain data for diagnostics and inspection.
 */
data class TerrainGapSpan(
  val id: String,
  val startX: Float,
  val endX: Float,
  val surfaceTag: String? = null,
) {
  init {
    require(id.isNotBlank()) { "TerrainGapSpan.id must not be blank." }
    require(startX.isFinite() && endX.isFinite() && startX < endX) {
      "TerrainGapSpan '$id' requires finite startX ($startX) < endX ($endX)."
    }
  }

  fun containsX(worldX: Float): Boolean = worldX > startX && worldX < endX
}

/**
 * Tunable world-space terrain collision tolerances and foot-span settings.
 */
data class TerrainCollisionConfig(
  val characterFootHalfWidthUnits: Float = DEFAULT_FOOT_HALF_WIDTH_UNITS,
  val groundedSupportToleranceUnits: Float = DEFAULT_GROUNDED_SUPPORT_TOLERANCE_UNITS,
  val sweepTopOvershootToleranceUnits: Float = DEFAULT_SWEEP_TOP_OVERSHOOT_TOLERANCE_UNITS,
) {
  init {
    require(characterFootHalfWidthUnits.isFinite() && characterFootHalfWidthUnits >= 0f) {
      "characterFootHalfWidthUnits must be finite and >= 0, got $characterFootHalfWidthUnits."
    }
    require(groundedSupportToleranceUnits.isFinite() && groundedSupportToleranceUnits >= 0f) {
      "groundedSupportToleranceUnits must be finite and >= 0, got $groundedSupportToleranceUnits."
    }
    require(sweepTopOvershootToleranceUnits.isFinite() && sweepTopOvershootToleranceUnits >= 0f) {
      "sweepTopOvershootToleranceUnits must be finite and >= 0, got $sweepTopOvershootToleranceUnits."
    }
  }

  companion object {
    const val DEFAULT_FOOT_HALF_WIDTH_UNITS: Float = 0f
    const val DEFAULT_GROUNDED_SUPPORT_TOLERANCE_UNITS: Float = 0.5f
    const val DEFAULT_SWEEP_TOP_OVERSHOOT_TOLERANCE_UNITS: Float = 0.5f
  }
}

/**
 * Explicit outcome classification for a character's surface contact evaluation on one fixed step.
 */
enum class SurfaceContactKind {
  /** Character remains grounded on a supporting surface. */
  GROUNDED_ON_SURFACE,

  /** Character transitioned from airborne onto a surface top during this step. */
  LANDED_ON_SURFACE,

  /** Grounded character left the edge of its supporting surface and began falling. */
  STEPPED_OFF_EDGE,

  /** Character remains airborne with no landing contact on this step. */
  AIRBORNE,
}

/**
 * Deterministic result of resolving a single character's ground contact against [TerrainCollisionWorld].
 */
data class SurfaceContactResolution(
  val groundContact: GroundContactInput,
  val supportingSurface: TerrainSurface?,
  val contactKind: SurfaceContactKind,
  val steppedOffSurfaceId: String? = null,
  val slopeSample: SlopeSurfaceSample? = null,
)

// =============================================================================
// Extension Contracts for Future Phases (Interfaces Only — Not Implemented Yet)
// =============================================================================

/**
 * Sampled slope geometry contract reserved for future slope traversal physics.
 */
data class SlopeSurfaceSample(
  val surfaceId: String,
  val surfaceY: Float,
  val normalX: Float,
  val normalY: Float,
  val angleRadians: Float,
) {
  init {
    require(surfaceId.isNotBlank()) { "surfaceId must not be blank." }
    require(surfaceY.isFinite() && normalX.isFinite() && normalY.isFinite() && angleRadians.isFinite()) {
      "SlopeSurfaceSample numeric fields must be finite."
    }
  }
}

/**
 * Clean extension interface for future slope evaluation (`TerrainSegmentKind.SLOPE`).
 * Phase 3C supplies [NoOpSlopeSurfaceResolver] by default and does not implement slope physics yet.
 */
interface SlopeSurfaceResolver {
  fun sampleSlopeAt(
    segment: TerrainSegmentDefinition,
    worldX: Float,
  ): SlopeSurfaceSample?
}

object NoOpSlopeSurfaceResolver : SlopeSurfaceResolver {
  override fun sampleSlopeAt(
    segment: TerrainSegmentDefinition,
    worldX: Float,
  ): SlopeSurfaceSample? = null
}

/**
 * Immutable context passed to future level object interaction hooks during fixed simulation steps.
 */
data class WorldObjectQueryContext(
  val slotIndex: Int,
  val characterId: String,
  val worldPosition: WorldPoint,
  val velocityY: Float,
  val isGrounded: Boolean,
  val stepSeconds: Double,
)

/** Clean extension contract reserved for future spring launch interactions. */
interface SpringInteractionHook {
  fun evaluateSpring(placement: LevelObjectPlacement, context: WorldObjectQueryContext): Boolean
}

/** Clean extension contract reserved for future speed booster / dash ring interactions. */
interface BoosterInteractionHook {
  fun evaluateBooster(placement: LevelObjectPlacement, context: WorldObjectQueryContext): Boolean
}

/** Clean extension contract reserved for future hazard collision interactions. */
interface HazardInteractionHook {
  fun evaluateHazard(placement: LevelObjectPlacement, context: WorldObjectQueryContext): Boolean
}

/** Clean extension contract reserved for future ring / shard collectible interactions. */
interface CollectibleInteractionHook {
  fun evaluateCollectible(placement: LevelObjectPlacement, context: WorldObjectQueryContext): Boolean
}

/** Clean extension contract reserved for future checkpoint activation interactions. */
interface CheckpointInteractionHook {
  fun evaluateCheckpoint(placement: LevelObjectPlacement, context: WorldObjectQueryContext): Boolean
}

/**
 * Immutable holder for optional future world-object interaction hooks.
 * All hooks default to `null` in Phase 3C so no springs, boosters, hazards, collectibles,
 * or checkpoints execute until their respective phases are implemented.
 */
data class WorldInteractionExtensionRegistry(
  val slopeResolver: SlopeSurfaceResolver = NoOpSlopeSurfaceResolver,
  val springHook: SpringInteractionHook? = null,
  val boosterHook: BoosterInteractionHook? = null,
  val hazardHook: HazardInteractionHook? = null,
  val collectibleHook: CollectibleInteractionHook? = null,
  val checkpointHook: CheckpointInteractionHook? = null,
)
