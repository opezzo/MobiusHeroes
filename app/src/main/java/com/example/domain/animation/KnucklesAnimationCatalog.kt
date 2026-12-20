package com.example.domain.animation

/**
 * Production pixel-art animation catalog for Knuckles (`hero_slot_03`).
 *
 * Phase 4C completes all 11 core gameplay animation states as individually illustrated
 * multi-frame cycles packed across:
 * - `drawable-nodpi/knuckles_anim_a_atlas_v1.png` (1376x768): idle (4), run (6), glide (4), attack (4)
 * - `drawable-nodpi/knuckles_anim_b_atlas_v1.png` (1376x768): short_jump (2), long_jump (2), landing (2),
 *   victory (2), react_hit (4), low_health (2), defeat (2)
 * - `drawable-nodpi/knuckles_core_atlas_v1.png` (1264x848): preserved Phase 4B reference poses
 *
 * All frame rectangles are pixel-verified against decoded lossless ARGB PNG bounds with
 * emerald shoe cuffs preserved and zero cross-cell overlap.
 */
object KnucklesAnimationCatalog {
  const val CHARACTER_ID = "hero_slot_03"
  const val ATLAS_CORE_V1 = "knuckles_core_atlas_v1"
  const val ATLAS_WIDTH_PX = 1264
  const val ATLAS_HEIGHT_PX = 848

  const val ATLAS_ANIM_A_V1 = "knuckles_anim_a_atlas_v1"
  const val ATLAS_ANIM_B_V1 = "knuckles_anim_b_atlas_v1"
  const val ANIM_SHEET_WIDTH_PX = 1376
  const val ANIM_SHEET_HEIGHT_PX = 768

  // Knuckles palette anchors
  const val KNUCKLES_FUR_BASE_HEX = 0xFFD62828L
  const val KNUCKLES_GLASS_CORE_HEX = 0xFFE53935L
  const val KNUCKLES_GLASS_RIM_HEX = 0xFFFFB3B3L
  const val KNUCKLES_GLASS_DEEP_HEX = 0xFF6B0000L
  const val KNUCKLES_GLASS_ACCENT_HEX = 0xFFFFCA2CL

  // All 11 Phase 4C production multi-frame animation clips
  const val CLIP_IDLE = "knuckles_idle"
  const val CLIP_RUN = "knuckles_run"
  const val CLIP_SHORT_JUMP = "knuckles_short_jump"
  const val CLIP_LONG_JUMP = "knuckles_long_jump"
  const val CLIP_GLIDE = "knuckles_glide"
  const val CLIP_LANDING = "knuckles_landing"
  const val CLIP_ATTACK = "knuckles_attack"
  const val CLIP_HIT_REACT = "knuckles_react_hit"
  const val CLIP_LOW_HEALTH = "knuckles_emo_low_health"
  const val CLIP_DEFEAT = "knuckles_emo_defeat"
  const val CLIP_VICTORY = "knuckles_victory"

  // Backwards-compatible alias from Phase 4B
  const val ALIAS_JUMP = "knuckles_jump"

  val PACKED_CLIP_IDS: Set<String> = setOf(
    CLIP_IDLE,
    CLIP_RUN,
    CLIP_SHORT_JUMP,
    CLIP_LONG_JUMP,
    CLIP_GLIDE,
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
    basePaletteHex = KNUCKLES_FUR_BASE_HEX,
    glassCoreHex = KNUCKLES_GLASS_CORE_HEX,
    glassRimHex = KNUCKLES_GLASS_RIM_HEX,
    glassDeepHex = KNUCKLES_GLASS_DEEP_HEX,
    glassAccentHex = KNUCKLES_GLASS_ACCENT_HEX,
    aliases = mapOf(
      "knuckles_combat_ready" to CLIP_IDLE,
      "knuckles_mission_run" to CLIP_RUN,
      ALIAS_JUMP to CLIP_SHORT_JUMP,
    ),
    clips = listOf(
      AnimationClipSpec(
        clipId = CLIP_IDLE,
        displayName = "Knuckles Idle Brawler Stance",
        category = AnimationCategory.CORE,
        frameCount = 4,
        fps = 5,
        loopMode = AnimationLoopMode.LOOP,
        pivot = SpritePivot(0.5f, 1.0f),
        frames = listOf(
          FrameRect(x = 35, y = 7, width = 140, height = 194),
          FrameRect(x = 238, y = 2, width = 137, height = 197),
          FrameRect(x = 436, y = 14, width = 137, height = 186),
          FrameRect(x = 630, y = 7, width = 141, height = 194),
        ),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_ANIM_A_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_RUN,
        displayName = "Knuckles Run Cycle",
        category = AnimationCategory.CORE,
        frameCount = 6,
        fps = 14,
        loopMode = AnimationLoopMode.LOOP,
        pivot = SpritePivot(0.5f, 1.0f),
        frames = listOf(
          FrameRect(x = 29, y = 204, width = 183, height = 182),
          FrameRect(x = 263, y = 222, width = 171, height = 161),
          FrameRect(x = 484, y = 204, width = 184, height = 182),
          FrameRect(x = 716, y = 205, width = 185, height = 180),
          FrameRect(x = 938, y = 194, width = 174, height = 195),
          FrameRect(x = 1157, y = 195, width = 171, height = 194),
        ),
        dustEventFrames = listOf(0, 3),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_ANIM_A_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_SHORT_JUMP,
        displayName = "Knuckles Short Jump",
        category = AnimationCategory.CORE,
        frameCount = 2,
        fps = 10,
        loopMode = AnimationLoopMode.HOLD,
        holdFrameIndex = 1,
        pivot = SpritePivot(0.5f, 1.0f),
        frames = listOf(
          FrameRect(x = 39, y = 10, width = 174, height = 242),
          FrameRect(x = 279, y = 11, width = 143, height = 220),
        ),
        aerialFrames = listOf(1),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_ANIM_B_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_LONG_JUMP,
        displayName = "Knuckles Long Jump",
        category = AnimationCategory.CORE,
        frameCount = 2,
        fps = 9,
        loopMode = AnimationLoopMode.HOLD,
        holdFrameIndex = 1,
        pivot = SpritePivot(0.5f, 1.0f),
        frames = listOf(
          FrameRect(x = 489, y = 1, width = 196, height = 251),
          FrameRect(x = 725, y = 18, width = 165, height = 220),
        ),
        aerialFrames = listOf(0, 1),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_ANIM_B_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_GLIDE,
        displayName = "Knuckles Glide",
        category = AnimationCategory.MOVE,
        frameCount = 4,
        fps = 10,
        loopMode = AnimationLoopMode.LOOP,
        pivot = SpritePivot(0.5f, 0.85f),
        frames = listOf(
          FrameRect(x = 26, y = 408, width = 279, height = 137),
          FrameRect(x = 376, y = 407, width = 279, height = 143),
          FrameRect(x = 727, y = 408, width = 275, height = 134),
          FrameRect(x = 1073, y = 409, width = 278, height = 136),
        ),
        vfxMotif = GlassVfxMotif.CHEVRON_SURGE,
        aerialFrames = listOf(0, 1, 2, 3),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_ANIM_A_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_LANDING,
        displayName = "Knuckles Landing & Recovery",
        category = AnimationCategory.CORE,
        frameCount = 2,
        fps = 12,
        loopMode = AnimationLoopMode.ONCE,
        pivot = SpritePivot(0.5f, 1.0f),
        frames = listOf(
          FrameRect(x = 943, y = 58, width = 174, height = 179),
          FrameRect(x = 1194, y = 10, width = 148, height = 240),
        ),
        dustEventFrames = listOf(0),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_ANIM_B_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_ATTACK,
        displayName = "Knuckles Brawler Fist Combo",
        category = AnimationCategory.MOVE,
        frameCount = 4,
        fps = 14,
        loopMode = AnimationLoopMode.ONCE,
        pivot = SpritePivot(0.5f, 1.0f),
        frames = listOf(
          FrameRect(x = 58, y = 571, width = 148, height = 197),
          FrameRect(x = 301, y = 578, width = 235, height = 190),
          FrameRect(x = 612, y = 564, width = 194, height = 204),
          FrameRect(x = 1159, y = 590, width = 164, height = 178),
        ),
        vfxMotif = GlassVfxMotif.SLASH_CRESCENT,
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_ANIM_A_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_HIT_REACT,
        displayName = "Knuckles Damage Reaction",
        category = AnimationCategory.REACTION,
        frameCount = 4,
        fps = 12,
        loopMode = AnimationLoopMode.ONCE,
        pivot = SpritePivot(0.5f, 1.0f),
        frames = listOf(
          FrameRect(x = 928, y = 287, width = 206, height = 221),
          FrameRect(x = 1163, y = 295, width = 206, height = 215),
          FrameRect(x = 31, y = 539, width = 179, height = 229),
          FrameRect(x = 258, y = 537, width = 179, height = 231),
        ),
        vfxMotif = GlassVfxMotif.IMPACT_SHARD_LIGHT,
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_ANIM_B_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_LOW_HEALTH,
        displayName = "Knuckles Low Health",
        category = AnimationCategory.EMOTION,
        frameCount = 2,
        fps = 4,
        loopMode = AnimationLoopMode.LOOP,
        pivot = SpritePivot(0.5f, 1.0f),
        frames = listOf(
          FrameRect(x = 490, y = 533, width = 177, height = 235),
          FrameRect(x = 703, y = 557, width = 193, height = 211),
        ),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_ANIM_B_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_DEFEAT,
        displayName = "Knuckles Defeat",
        category = AnimationCategory.EMOTION,
        frameCount = 2,
        fps = 4,
        loopMode = AnimationLoopMode.HOLD,
        holdFrameIndex = 1,
        pivot = SpritePivot(0.5f, 1.0f),
        frames = listOf(
          FrameRect(x = 925, y = 582, width = 202, height = 186),
          FrameRect(x = 1165, y = 601, width = 194, height = 167),
        ),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_ANIM_B_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_VICTORY,
        displayName = "Knuckles Victory",
        category = AnimationCategory.COMPLETION,
        frameCount = 2,
        fps = 5,
        loopMode = AnimationLoopMode.HOLD,
        holdFrameIndex = 1,
        pivot = SpritePivot(0.5f, 1.0f),
        frames = listOf(
          FrameRect(x = 488, y = 259, width = 185, height = 251),
          FrameRect(x = 726, y = 267, width = 145, height = 243),
        ),
        vfxMotif = GlassVfxMotif.S_RANK_PRISM_GLINT,
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_ANIM_B_V1,
      ),
    ),
  )
}
