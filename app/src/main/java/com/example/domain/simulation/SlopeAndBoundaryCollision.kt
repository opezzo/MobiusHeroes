package com.example.domain.simulation

import com.example.domain.level.TerrainSegmentDefinition
import com.example.domain.level.TerrainSegmentKind
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * Deterministic linear slope surface resolver supporting both ascending (`endY > startY`) and
 * descending (`endY < startY`) terrain segments.
 *
 * Computes exact ground elevation, tangent orientation (`angleRadians`), and unit upward surface
 * normal (`normalX`, `normalY`) in logical world coordinates (`+X` forward, `+Y` upward).
 */
class LinearSlopeSurfaceResolver : SlopeSurfaceResolver {

  override fun sampleSlopeAt(
    segment: TerrainSegmentDefinition,
    worldX: Float,
  ): SlopeSurfaceSample? {
    if (segment.kind != TerrainSegmentKind.SLOPE) return null
    require(worldX.isFinite()) { "worldX must be finite, got $worldX." }
    if (worldX < segment.startX || worldX > segment.endX) return null
    return sampleClamped(segment, worldX)
  }

  /**
   * Samples [segment] at [worldX] clamped to `[segment.startX, segment.endX]`, useful for
   * continuity checks across flat-to-slope and slope-to-flat transitions.
   */
  fun sampleClamped(
    segment: TerrainSegmentDefinition,
    worldX: Float,
  ): SlopeSurfaceSample {
    require(segment.kind == TerrainSegmentKind.SLOPE) {
      "Segment '${segment.id}' must have kind SLOPE, got ${segment.kind}."
    }
    val dx = (segment.endX - segment.startX).toDouble()
    require(dx > 0.0) { "Slope segment '${segment.id}' requires endX > startX." }
    val dy = (segment.endY - segment.startY).toDouble()
    val clampedX = worldX.toDouble().coerceIn(segment.startX.toDouble(), segment.endX.toDouble())
    val t = ((clampedX - segment.startX.toDouble()) / dx).coerceIn(0.0, 1.0)
    val surfaceY = (segment.startY.toDouble() + dy * t).toFloat()

    val length = hypot(dx, dy)
    // Unit upward normal to forward tangent (dx, dy) is (-dy / len, dx / len).
    val normalX = (-dy / length).toFloat()
    val normalY = (dx / length).toFloat()
    val angleRadians = atan2(dy, dx).toFloat()

    return SlopeSurfaceSample(
      surfaceId = segment.id,
      surfaceY = surfaceY,
      normalX = normalX,
      normalY = normalY,
      angleRadians = angleRadians,
    )
  }
}

/**
 * Solid vertical side-wall boundary in logical world space (`+X` forward, `+Y` upward).
 *
 * When a character's horizontal path encounters a configured wall within `[minY, maxY]`,
 * their world X is blocked at the wall face (`wallFaceX = x - halfThickness`) through a bounded
 * local offset adjustment without breaking automatic forward world progression.
 */
data class SolidVerticalWall(
  val id: String,
  val x: Float,
  val minY: Float,
  val maxY: Float,
  val halfThicknessUnits: Float = DEFAULT_HALF_THICKNESS_UNITS,
  val surfaceTag: String? = null,
) {
  init {
    require(id.isNotBlank()) { "SolidVerticalWall.id must not be blank." }
    require(x.isFinite()) { "SolidVerticalWall.x must be finite, got $x." }
    require(minY.isFinite() && maxY.isFinite() && minY < maxY) {
      "SolidVerticalWall '$id' requires finite minY ($minY) < maxY ($maxY)."
    }
    require(halfThicknessUnits.isFinite() && halfThicknessUnits >= 0f) {
      "halfThicknessUnits must be finite and >= 0, got $halfThicknessUnits."
    }
  }

  val frontFaceX: Float get() = x - halfThicknessUnits
  val backFaceX: Float get() = x + halfThicknessUnits

  fun overlapsVertically(characterY: Float, characterHeightUnits: Float): Boolean {
    val topY = characterY + characterHeightUnits
    return topY > minY && characterY < maxY
  }

  companion object {
    const val DEFAULT_HALF_THICKNESS_UNITS: Float = 8f
  }
}

/**
 * Event emitted when a squad member is blocked horizontally by a [SolidVerticalWall].
 */
data class WallCollisionEvent(
  val slotIndex: Int,
  val characterId: String,
  val wallId: String,
  val blockedAtX: Float,
  val worldY: Float,
)

/**
 * Policy determining when pit-fall events trigger full squad checkpoint recovery.
 */
enum class PitRecoveryPolicy {
  /** Recover the squad as soon as any single deployed member falls below [WorldBoundaryConfig.pitFloorY]. */
  ON_ANY_MEMBER_PIT_FALL,

  /** Recover the squad only once all three deployed members have fallen below [WorldBoundaryConfig.pitFloorY]. */
  ON_ALL_MEMBERS_PIT_FALL,
}

/**
 * Configurable vertical boundary thresholds for bottom-pit detection and wall collision height.
 */
data class WorldBoundaryConfig(
  val pitFloorY: Float = DEFAULT_PIT_FLOOR_Y,
  val characterCollisionHeightUnits: Float = DEFAULT_CHARACTER_HEIGHT_UNITS,
  val pitRecoveryPolicy: PitRecoveryPolicy = PitRecoveryPolicy.ON_ANY_MEMBER_PIT_FALL,
) {
  init {
    require(pitFloorY.isFinite()) { "pitFloorY must be finite, got $pitFloorY." }
    require(characterCollisionHeightUnits.isFinite() && characterCollisionHeightUnits > 0f) {
      "characterCollisionHeightUnits must be finite and > 0, got $characterCollisionHeightUnits."
    }
  }

  companion object {
    const val DEFAULT_PIT_FLOOR_Y: Float = -64f
    const val DEFAULT_CHARACTER_HEIGHT_UNITS: Float = 48f
  }
}

/**
 * Event emitted when a squad member drops below [WorldBoundaryConfig.pitFloorY].
 */
data class PitFallEvent(
  val slotIndex: Int,
  val characterId: String,
  val worldPosition: WorldPoint,
  val pitFloorY: Float,
)

/**
 * Explicit outcome describing a deterministic squad recovery to an active checkpoint or level start.
 */
data class SquadRecoveryEvent(
  val checkpointId: String?,
  val checkpointOrderIndex: Int,
  val restoredProgressionX: Float,
  val restoredY: Float,
  val triggeringSlots: List<Int>,
)
