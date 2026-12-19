package com.example.domain.animation

import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

/**
 * Playback mode for a sliced sprite animation clip.
 */
enum class AnimationLoopMode {
  LOOP,
  ONCE,
  HOLD,
}

/**
 * Logical grouping for roster animation catalogs.
 */
enum class AnimationCategory {
  CORE,
  MOVE,
  REACTION,
  DEFENSE,
  RECOVERY,
  EMOTION,
  STATUS,
  SUPPORT,
  ENTRANCE_EXIT,
  COMPLETION,
}

/**
 * Signature translucent beveled-glass VFX motif rendered separately
 * from character pixel sprites (never baked into PNG sheets).
 */
enum class GlassVfxMotif {
  NONE,
  SLASH_CRESCENT,
  CHEVRON_SURGE,
  ORBIT_SHATTER_VOLLEY,
  S_RANK_PRISM_GLINT,
  HEX_GUARD_PANE,
  REFRACTION_GHOST,
  IMPACT_SHARD_LIGHT,
  IMPACT_SHARD_HEAVY,
  IMPACT_SHARD_POWERFUL,
  STATUS_BURNED,
  STATUS_POISONED,
  STATUS_FROZEN,
  SUPPORT_HALO,
}

/**
 * Production tracking status for each clip in a character manifest.
 */
enum class ClipArtStatus {
  APPROVED_PREVIEW,
  NEEDS_CLEANUP,
  PENDING_GENERATION,
  PACKED_ATLAS,
}

/**
 * Source rectangle in pixels inside a packed character PNG sprite atlas.
 */
@JsonClass(generateAdapter = true)
data class FrameRect(
  val x: Int,
  val y: Int,
  val width: Int,
  val height: Int,
)

/**
 * Normalized anchor pivot within a frame. Default (0.5, 1.0) locks feet center to the baseline.
 */
@JsonClass(generateAdapter = true)
data class SpritePivot(
  val x: Float = 0.5f,
  val y: Float = 1.0f,
)

/**
 * Descriptor for one animation clip inside a character sprite manifest.
 */
@JsonClass(generateAdapter = true)
data class AnimationClipSpec(
  val clipId: String,
  val displayName: String,
  val category: AnimationCategory,
  val frameCount: Int,
  val fps: Int,
  val loopMode: AnimationLoopMode,
  val holdFrameIndex: Int? = null,
  val pivot: SpritePivot = SpritePivot(),
  val frames: List<FrameRect> = emptyList(),
  val vfxMotif: GlassVfxMotif = GlassVfxMotif.NONE,
  val hitStopFrames: Int = 0,
  val maxGlassShards: Int = 0,
  val dustEventFrames: List<Int> = emptyList(),
  val aerialFrames: List<Int> = emptyList(),
  val linkedMoveId: String? = null,
  val artStatus: ClipArtStatus = ClipArtStatus.PENDING_GENERATION,
  val atlasResourceName: String? = null,
) {
  /**
   * Resolves the 0-based frame index at [elapsedMs] respecting [loopMode] and [holdFrameIndex].
   */
  fun frameIndexAt(elapsedMs: Long): Int {
    if (frameCount <= 1 || fps <= 0 || elapsedMs <= 0L) return 0
    val frameDurationMs = (1000L / fps).coerceAtLeast(1L)
    val rawFrame = (elapsedMs / frameDurationMs).toInt()
    return when (loopMode) {
      AnimationLoopMode.LOOP -> rawFrame % frameCount
      AnimationLoopMode.ONCE -> rawFrame.coerceAtMost(frameCount - 1)
      AnimationLoopMode.HOLD -> {
        val targetHold = (holdFrameIndex ?: (frameCount - 1)).coerceIn(0, frameCount - 1)
        rawFrame.coerceAtMost(targetHold)
      }
    }
  }

  val isPackedAtlasReady: Boolean
    get() = artStatus == ClipArtStatus.PACKED_ATLAS && frames.size == frameCount && frameCount > 0
}

/**
 * Self-contained character sprite manifest serialized with Moshi codegen.
 * New Mobius Heroes roster characters drop into the same pipeline via JSON without custom screens.
 */
@JsonClass(generateAdapter = true)
data class CharacterSpriteManifest(
  val characterId: String,
  val atlasResourceName: String? = null,
  val basePaletteHex: Long,
  val glassCoreHex: Long,
  val glassRimHex: Long,
  val glassDeepHex: Long,
  val glassAccentHex: Long,
  val clips: List<AnimationClipSpec>,
  val aliases: Map<String, String> = emptyMap(),
) {
  /**
   * Resolves a canonical clip ID or an alias (e.g., status_stunned -> react_stunned).
   */
  fun resolveClip(clipOrAliasId: String): AnimationClipSpec? {
    val canonicalId = aliases[clipOrAliasId] ?: clipOrAliasId
    return clips.firstOrNull { it.clipId == canonicalId }
  }

  /**
   * Resolves the move animation clip attached to a placeholder or finalized move ID.
   */
  fun resolveClipForMove(moveId: String): AnimationClipSpec? =
    clips.firstOrNull { it.linkedMoveId == moveId }

  /**
   * Resolves the packed atlas resource name for [clipOrAliasId], preferring a per-clip atlas
   * override when specified and falling back to the manifest-level [atlasResourceName].
   */
  fun resolveAtlasResourceName(clipOrAliasId: String): String? {
    val clipAtlas = resolveClip(clipOrAliasId)?.atlasResourceName?.takeIf { it.isNotBlank() }
    return clipAtlas ?: atlasResourceName?.takeIf { it.isNotBlank() }
  }

  /**
   * Returns true if the manifest points to a packed PNG atlas and the clip has sliced frame rects.
   */
  fun hasPackedAtlasFor(clipOrAliasId: String): Boolean =
    !resolveAtlasResourceName(clipOrAliasId).isNullOrBlank() && (resolveClip(clipOrAliasId)?.isPackedAtlasReady == true)
}

/**
 * Moshi serializer/deserializer for [CharacterSpriteManifest] JSON descriptors.
 */
object SpriteManifestJson {
  private val moshi: Moshi by lazy {
    Moshi.Builder()
      .addLast(KotlinJsonAdapterFactory())
      .build()
  }

  private val adapter by lazy {
    moshi.adapter(CharacterSpriteManifest::class.java)
  }

  fun toJson(manifest: CharacterSpriteManifest): String = adapter.toJson(manifest)

  fun fromJson(json: String): CharacterSpriteManifest? = adapter.fromJson(json)
}
