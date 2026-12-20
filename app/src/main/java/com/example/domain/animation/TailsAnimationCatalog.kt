package com.example.domain.animation

/**
 * Production pixel-art animation catalog for Tails (`hero_slot_02`).
 *
 * Phase 4C completes all 11 core gameplay animation states as individually illustrated
 * multi-frame cycles packed across:
 * - `drawable-nodpi/tails_anim_a_atlas_v1.png` (1376x768): idle (4), run (4), flight (3), attack (4)
 * - `drawable-nodpi/tails_anim_b_atlas_v1.png` (1376x768): short_jump (2), long_jump (2), landing (2),
 *   victory (2), react_hit (4), low_health (2), defeat (2)
 * - `drawable-nodpi/tails_core_atlas_v1.png` (1264x848): preserved Phase 4B reference poses
 *
 * All frame rectangles are pixel-verified against decoded lossless ARGB PNG bounds.
 */
object TailsAnimationCatalog {
  const val CHARACTER_ID = "hero_slot_02"
  const val ATLAS_CORE_V1 = "tails_core_atlas_v1"
  const val ATLAS_WIDTH_PX = 1264
  const val ATLAS_HEIGHT_PX = 848

  const val ATLAS_ANIM_A_V1 = "tails_anim_a_atlas_v1"
  const val ATLAS_ANIM_B_V1 = "tails_anim_b_atlas_v1"
  const val ANIM_SHEET_WIDTH_PX = 1376
  const val ANIM_SHEET_HEIGHT_PX = 768

  // Tails palette anchors
  const val TAILS_FUR_BASE_HEX = 0xFFF39C12L
  const val TAILS_GLASS_CORE_HEX = 0xFFFFB020L
  const val TAILS_GLASS_RIM_HEX = 0xFFFFF3B0L
  const val TAILS_GLASS_DEEP_HEX = 0xFF9E5B00L
  const val TAILS_GLASS_ACCENT_HEX = 0xFF4CC9F0L

  // All 11 Phase 4C production multi-frame animation clips
  const val CLIP_IDLE = "tails_idle"
  const val CLIP_RUN = "tails_run"
  const val CLIP_SHORT_JUMP = "tails_short_jump"
  const val CLIP_LONG_JUMP = "tails_long_jump"
  const val CLIP_FLIGHT = "tails_flight"
  const val CLIP_LANDING = "tails_landing"
  const val CLIP_ATTACK = "tails_attack"
  const val CLIP_HIT_REACT = "tails_react_hit"
  const val CLIP_LOW_HEALTH = "tails_emo_low_health"
  const val CLIP_DEFEAT = "tails_emo_defeat"
  const val CLIP_VICTORY = "tails_victory"

  // Backwards-compatible alias from Phase 4B
  const val ALIAS_JUMP = "tails_jump"

  val PACKED_CLIP_IDS: Set<String> = setOf(
    CLIP_IDLE,
    CLIP_RUN,
    CLIP_SHORT_JUMP,
    CLIP_LONG_JUMP,
    CLIP_FLIGHT,
    CLIP_LANDING,
    CLIP_ATTACK,
    CLIP_HIT_REACT,
    CLIP_LOW_HEALTH,
    CLIP_DEFEAT,
    CLIP_VICTORY,
  )

  val ATLAS_DIMENSIONS: Map<String, Pair<Int, Int>> = mapOf(
    ATLAS_CORE_V1 to (ATLAS_WIDTH_PX to ATLAS_HEIGHT_PX),
    ATLAS_ANIM_A_V1 to (ANIM_SHEET_WIDTH_PX to ANIM_SHEET_HEIGHT_PX),
    ATLAS_ANIM_B_V1 to (ANIM_SHEET_WIDTH_PX to ANIM_SHEET_HEIGHT_PX),
  )

  val manifest: CharacterSpriteManifest = CharacterSpriteManifest(
    characterId = CHARACTER_ID,
    atlasResourceName = ATLAS_ANIM_A_V1,
    basePaletteHex = TAILS_FUR_BASE_HEX,
    glassCoreHex = TAILS_GLASS_CORE_HEX,
    glassRimHex = TAILS_GLASS_RIM_HEX,
    glassDeepHex = TAILS_GLASS_DEEP_HEX,
    glassAccentHex = TAILS_GLASS_ACCENT_HEX,
    aliases = mapOf(
      "tails_combat_ready" to CLIP_IDLE,
      "tails_mission_run" to CLIP_RUN,
      ALIAS_JUMP to CLIP_SHORT_JUMP,
      "tails_hover" to CLIP_FLIGHT,
    ),
    clips = listOf(
      AnimationClipSpec(
        clipId = CLIP_IDLE,
        displayName = "Tails Idle / Breathing",
        category = AnimationCategory.CORE,
        frameCount = 4,
        fps = 6,
        loopMode = AnimationLoopMode.LOOP,
        pivot = SpritePivot(0.5f, 1.0f),
        frames = listOf(
          FrameRect(x = 101, y = 18, width = 137, height = 174),
          FrameRect(x = 437, y = 18, width = 143, height = 172),
          FrameRect(x = 785, y = 18, width = 146, height = 174),
          FrameRect(x = 1120, y = 18, width = 144, height = 172),
        ),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_ANIM_A_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_RUN,
        displayName = "Tails Run Cycle",
        category = AnimationCategory.CORE,
        frameCount = 4,
        fps = 12,
        loopMode = AnimationLoopMode.LOOP,
        pivot = SpritePivot(0.5f, 1.0f),
        frames = listOf(
          FrameRect(x = 91, y = 214, width = 176, height = 171),
          FrameRect(x = 425, y = 226, width = 188, height = 155),
          FrameRect(x = 777, y = 214, width = 175, height = 171),
          FrameRect(x = 1107, y = 210, width = 193, height = 171),
        ),
        dustEventFrames = listOf(0, 2),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_ANIM_A_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_SHORT_JUMP,
        displayName = "Tails Short Jump",
        category = AnimationCategory.CORE,
        frameCount = 2,
        fps = 10,
        loopMode = AnimationLoopMode.HOLD,
        holdFrameIndex = 1,
        pivot = SpritePivot(0.5f, 1.0f),
        frames = listOf(
          FrameRect(x = 88, y = 24, width = 166, height = 164),
          FrameRect(x = 436, y = 12, width = 160, height = 166),
        ),
        aerialFrames = listOf(1),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_ANIM_B_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_LONG_JUMP,
        displayName = "Tails Long Jump",
        category = AnimationCategory.CORE,
        frameCount = 2,
        fps = 9,
        loopMode = AnimationLoopMode.HOLD,
        holdFrameIndex = 1,
        pivot = SpritePivot(0.5f, 1.0f),
        frames = listOf(
          FrameRect(x = 777, y = 2, width = 178, height = 186),
          FrameRect(x = 1096, y = 32, width = 214, height = 137),
        ),
        aerialFrames = listOf(0, 1),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_ANIM_B_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_FLIGHT,
        displayName = "Tails Twin-Tail Flight / Hover",
        category = AnimationCategory.MOVE,
        frameCount = 3,
        fps = 14,
        loopMode = AnimationLoopMode.LOOP,
        pivot = SpritePivot(0.5f, 1.0f),
        frames = listOf(
          FrameRect(x = 88, y = 398, width = 181, height = 188),
          FrameRect(x = 424, y = 388, width = 171, height = 190),
          FrameRect(x = 1112, y = 398, width = 181, height = 188),
        ),
        vfxMotif = GlassVfxMotif.CHEVRON_SURGE,
        aerialFrames = listOf(0, 1, 2),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_ANIM_A_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_LANDING,
        displayName = "Tails Landing & Recovery",
        category = AnimationCategory.CORE,
        frameCount = 2,
        fps = 12,
        loopMode = AnimationLoopMode.ONCE,
        pivot = SpritePivot(0.5f, 1.0f),
        frames = listOf(
          FrameRect(x = 81, y = 221, width = 183, height = 161),
          FrameRect(x = 425, y = 216, width = 183, height = 164),
        ),
        dustEventFrames = listOf(0),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_ANIM_B_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_ATTACK,
        displayName = "Tails Tail-Swipe Attack",
        category = AnimationCategory.MOVE,
        frameCount = 4,
        fps = 14,
        loopMode = AnimationLoopMode.ONCE,
        pivot = SpritePivot(0.5f, 1.0f),
        frames = listOf(
          FrameRect(x = 93, y = 608, width = 167, height = 155),
          FrameRect(x = 419, y = 589, width = 181, height = 177),
          FrameRect(x = 745, y = 606, width = 211, height = 160),
          FrameRect(x = 1130, y = 601, width = 137, height = 167),
        ),
        vfxMotif = GlassVfxMotif.SLASH_CRESCENT,
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_ANIM_A_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_HIT_REACT,
        displayName = "Tails Damage Reaction",
        category = AnimationCategory.REACTION,
        frameCount = 4,
        fps = 12,
        loopMode = AnimationLoopMode.ONCE,
        pivot = SpritePivot(0.5f, 1.0f),
        frames = listOf(
          FrameRect(x = 73, y = 399, width = 195, height = 178),
          FrameRect(x = 430, y = 406, width = 196, height = 168),
          FrameRect(x = 766, y = 396, width = 198, height = 169),
          FrameRect(x = 1115, y = 413, width = 185, height = 162),
        ),
        vfxMotif = GlassVfxMotif.IMPACT_SHARD_LIGHT,
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_ANIM_B_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_LOW_HEALTH,
        displayName = "Tails Low Health",
        category = AnimationCategory.EMOTION,
        frameCount = 2,
        fps = 4,
        loopMode = AnimationLoopMode.LOOP,
        pivot = SpritePivot(0.5f, 1.0f),
        frames = listOf(
          FrameRect(x = 78, y = 594, width = 195, height = 174),
          FrameRect(x = 418, y = 594, width = 207, height = 174),
        ),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_ANIM_B_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_DEFEAT,
        displayName = "Tails Defeat",
        category = AnimationCategory.EMOTION,
        frameCount = 2,
        fps = 4,
        loopMode = AnimationLoopMode.HOLD,
        holdFrameIndex = 1,
        pivot = SpritePivot(0.5f, 1.0f),
        frames = listOf(
          FrameRect(x = 744, y = 611, width = 222, height = 155),
          FrameRect(x = 1083, y = 628, width = 233, height = 139),
        ),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_ANIM_B_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_VICTORY,
        displayName = "Tails Victory",
        category = AnimationCategory.COMPLETION,
        frameCount = 2,
        fps = 6,
        loopMode = AnimationLoopMode.HOLD,
        holdFrameIndex = 1,
        pivot = SpritePivot(0.5f, 1.0f),
        frames = listOf(
          FrameRect(x = 776, y = 200, width = 167, height = 181),
          FrameRect(x = 1133, y = 198, width = 143, height = 186),
        ),
        vfxMotif = GlassVfxMotif.S_RANK_PRISM_GLINT,
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_ANIM_B_V1,
      ),
    ),
  )
}
