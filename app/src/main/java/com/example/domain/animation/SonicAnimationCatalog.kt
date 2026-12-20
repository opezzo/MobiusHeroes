package com.example.domain.animation

/**
 * Production benchmark animation catalog for Sonic (`hero_slot_01`) following the
 * locked Stage 1 palette (#1448A8 royal sapphire blue), Stage 3 43-clip manifest
 * (+ 3 shared aliases), and Stage 4 Glass VFX timings.
 *
 * Move IDs (`h01_m1`, `h01_m2`, `h01_ult`) intentionally preserve existing `[TBD]`
 * progression hooks without inventing canonical Sonic move names.
 */
object SonicAnimationCatalog {
  const val CHARACTER_ID = "hero_slot_01"

  // Locked Stage 1 Sonic color anchors
  const val SONIC_FUR_BASE_HEX = 0xFF1448A8L
  const val SONIC_GLASS_CORE_HEX = 0xFF1E6BFFL
  const val SONIC_GLASS_RIM_HEX = 0xFF8FE8FFL
  const val SONIC_GLASS_DEEP_HEX = 0xFF082468L
  const val SONIC_GLASS_ACCENT_HEX = 0xFFFFCA2CL

  // Core locomotion & combat stance IDs
  const val CLIP_IDLE = "sonic_idle"
  const val CLIP_IDLE_RUN = "sonic_idle_run"
  const val CLIP_MISSION_RUN = "sonic_mission_run"
  const val CLIP_COMBAT_READY = "sonic_combat_ready"

  // Move hook IDs ([TBD] progression slots)
  const val CLIP_ATK_H01_M1 = "sonic_atk_h01_m1"
  const val CLIP_ATK_H01_M2 = "sonic_atk_h01_m2"
  const val CLIP_ATK_H01_ULT = "sonic_atk_h01_ult"

  // Combat reactions & defense
  const val CLIP_HIT_LIGHT = "sonic_react_hit_light"
  const val CLIP_HIT_HEAVY = "sonic_react_hit_heavy"
  const val CLIP_HIT_POWERFUL = "sonic_react_hit_powerful"
  const val CLIP_KNOCKBACK = "sonic_react_knockback"
  const val CLIP_KNOCKBACK_LAND = "sonic_react_knockback_land"
  const val CLIP_GUARD = "sonic_def_guard"
  const val CLIP_DODGE = "sonic_def_dodge"

  // Stun, knockdown & recovery
  const val CLIP_STUNNED = "sonic_react_stunned"
  const val CLIP_KNOCKDOWN = "sonic_react_knockdown"
  const val CLIP_UNCONSCIOUS = "sonic_react_unconscious"
  const val CLIP_RECOVER_STUN = "sonic_react_recover_stun"
  const val CLIP_RECOVER_KNOCKDOWN = "sonic_react_recover_knockdown"

  // Emotions
  const val CLIP_SURPRISE = "sonic_emo_surprise"
  const val CLIP_HAPPY = "sonic_emo_happy"
  const val CLIP_SAD = "sonic_emo_sad"
  const val CLIP_ANGRY = "sonic_emo_angry"
  const val CLIP_CURIOUS = "sonic_emo_curious"
  const val CLIP_LOW_HEALTH = "sonic_emo_low_health"
  const val CLIP_SLEEP = "sonic_emo_sleep"
  const val CLIP_DEFEAT = "sonic_emo_defeat"
  const val CLIP_AFRAID = "sonic_emo_afraid"
  const val CLIP_VICTORY = "sonic_emo_victory"

  // Status conditions (3 unique + 2 aliases to Batch 3)
  const val CLIP_BURNED = "sonic_status_burned"
  const val CLIP_POISONED = "sonic_status_poisoned"
  const val CLIP_FROZEN = "sonic_status_frozen"
  const val ALIAS_STATUS_STUNNED = "sonic_status_stunned"
  const val ALIAS_STATUS_UNCONSCIOUS = "sonic_status_unconscious"

  // Support actions
  const val CLIP_HEAL_ALLY = "sonic_support_heal_ally"
  const val CLIP_SHIELD_ALLY = "sonic_support_shield_ally"
  const val CLIP_BOOST_ALLY = "sonic_support_boost_ally"
  const val CLIP_REVIVE_ALLY = "sonic_support_revive_ally"

  // Entrances, exits & mission completion (6 unique + 1 alias to victory)
  const val CLIP_BATTLE_ENTRANCE = "sonic_enter_battle"
  const val CLIP_DEPLOYMENT = "sonic_enter_deployment"
  const val CLIP_TO_COMBAT_READY = "sonic_enter_to_combat_ready"
  const val CLIP_DEFEAT_EXIT = "sonic_exit_defeat"
  const val CLIP_WITHDRAW = "sonic_exit_withdraw"
  const val CLIP_STANDARD_COMPLETION = "sonic_win_standard"
  const val CLIP_S_RANK_VICTORY = "sonic_win_s_rank"
  const val ALIAS_EXIT_VICTORY = "sonic_exit_victory"

  // Phase 4D gameplay traversal & recovery clip IDs
  const val CLIP_SHORT_JUMP = "sonic_short_jump"
  const val CLIP_LONG_JUMP = "sonic_long_jump"
  const val CLIP_AIR_BURST = "sonic_air_burst"
  const val CLIP_LANDING = "sonic_landing"

  const val ATLAS_IDLE_V1 = "sonic_idle_atlas_v1" // Preserved Phase 2B recovery reference
  const val ATLAS_WAVE1_CORE_V1 = "sonic_wave1_core_atlas_v1"
  const val ATLAS_WAVE1_EMO_A_V1 = "sonic_wave1_emo_a_atlas_v1"
  const val ATLAS_WAVE1_EMO_B_V1 = "sonic_wave1_emo_b_atlas_v1"
  const val ATLAS_WAVE1_EMO_C_V1 = "sonic_wave1_emo_c_atlas_v1"
  const val ATLAS_GAMEPLAY_A_V1 = "sonic_gameplay_a_atlas_v1"
  const val ATLAS_GAMEPLAY_B_V1 = "sonic_gameplay_b_atlas_v1"

  const val CELL_WIDTH_PX = 320
  const val CELL_HEIGHT_PX = 368
  const val GAMEPLAY_ATLAS_WIDTH_PX = 1376
  const val GAMEPLAY_ATLAS_HEIGHT_PX = 768
  private const val ATLAS_COLUMNS = 6

  val GAMEPLAY_ATLAS_DIMENSIONS: Map<String, Pair<Int, Int>> = mapOf(
    ATLAS_GAMEPLAY_A_V1 to (GAMEPLAY_ATLAS_WIDTH_PX to GAMEPLAY_ATLAS_HEIGHT_PX),
    ATLAS_GAMEPLAY_B_V1 to (GAMEPLAY_ATLAS_WIDTH_PX to GAMEPLAY_ATLAS_HEIGHT_PX),
  )

  val WAVE1_PACKED_CLIP_IDS: Set<String> = setOf(
    CLIP_IDLE,
    CLIP_IDLE_RUN,
    CLIP_MISSION_RUN,
    CLIP_COMBAT_READY,
    CLIP_SLEEP,
    CLIP_HAPPY,
    CLIP_SAD,
    CLIP_ANGRY,
    CLIP_CURIOUS,
    CLIP_SURPRISE,
    CLIP_AFRAID,
    CLIP_LOW_HEALTH,
    CLIP_VICTORY,
  )

  /**
   * All 11 required gameplay states now backed by verified packed pixel-art animation frames.
   * Non-gameplay Wave 2–4 clips (status, support, entrance/exit, extra hits/guard/dodge) stay
   * explicitly marked APPROVED_PREVIEW / PENDING_GENERATION until illustrated.
   */
  val GAMEPLAY_COMPLETE_CLIP_IDS: Set<String> = setOf(
    CLIP_IDLE,
    CLIP_MISSION_RUN,
    CLIP_SHORT_JUMP,
    CLIP_LONG_JUMP,
    CLIP_AIR_BURST,
    CLIP_LANDING,
    CLIP_ATK_H01_M1,
    CLIP_HIT_LIGHT,
    CLIP_LOW_HEALTH,
    CLIP_DEFEAT,
    CLIP_VICTORY,
  )

  private fun gridFrames(startSlot: Int, count: Int): List<FrameRect> =
    List(count) { idx ->
      val slot = startSlot + idx
      val col = slot % ATLAS_COLUMNS
      val row = slot / ATLAS_COLUMNS
      FrameRect(
        x = col * CELL_WIDTH_PX,
        y = row * CELL_HEIGHT_PX,
        width = CELL_WIDTH_PX,
        height = CELL_HEIGHT_PX,
      )
    }

  val manifest: CharacterSpriteManifest = CharacterSpriteManifest(
    characterId = CHARACTER_ID,
    atlasResourceName = ATLAS_WAVE1_CORE_V1,
    basePaletteHex = SONIC_FUR_BASE_HEX,
    glassCoreHex = SONIC_GLASS_CORE_HEX,
    glassRimHex = SONIC_GLASS_RIM_HEX,
    glassDeepHex = SONIC_GLASS_DEEP_HEX,
    glassAccentHex = SONIC_GLASS_ACCENT_HEX,
    aliases = mapOf(
      ALIAS_STATUS_STUNNED to CLIP_STUNNED,
      ALIAS_STATUS_UNCONSCIOUS to CLIP_UNCONSCIOUS,
      ALIAS_EXIT_VICTORY to CLIP_VICTORY,
    ),
    clips = listOf(
      // Core (4) — Wave 1 Approved & Packed in sonic_wave1_core_atlas_v1 (1920x1840)
      AnimationClipSpec(
        clipId = CLIP_IDLE,
        displayName = "Core Idle",
        category = AnimationCategory.CORE,
        frameCount = 8,
        fps = 8,
        loopMode = AnimationLoopMode.LOOP,
        frames = gridFrames(startSlot = 0, count = 8),
        pivot = SpritePivot(x = 0.5f, y = 1.0f),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_WAVE1_CORE_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_IDLE_RUN,
        displayName = "Idle Jog",
        category = AnimationCategory.CORE,
        frameCount = 8,
        fps = 12,
        loopMode = AnimationLoopMode.LOOP,
        frames = gridFrames(startSlot = 8, count = 8),
        pivot = SpritePivot(x = 0.5f, y = 1.0f),
        dustEventFrames = listOf(1, 5),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_WAVE1_CORE_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_MISSION_RUN,
        displayName = "Mission Sprint",
        category = AnimationCategory.CORE,
        frameCount = 6,
        fps = 14,
        loopMode = AnimationLoopMode.LOOP,
        frames = gridFrames(startSlot = 16, count = 6),
        pivot = SpritePivot(x = 0.5f, y = 1.0f),
        dustEventFrames = listOf(0, 3),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_WAVE1_CORE_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_COMBAT_READY,
        displayName = "Combat Ready",
        category = AnimationCategory.CORE,
        frameCount = 6,
        fps = 8,
        loopMode = AnimationLoopMode.LOOP,
        frames = gridFrames(startSlot = 22, count = 6),
        pivot = SpritePivot(x = 0.5f, y = 1.0f),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_WAVE1_CORE_V1,
      ),

      // Phase 4D Gameplay Traversal & Recovery (4) — packed in sonic_gameplay_a_atlas_v1 (1376x768)
      AnimationClipSpec(
        clipId = CLIP_SHORT_JUMP,
        displayName = "Short Jump",
        category = AnimationCategory.CORE,
        frameCount = 2,
        fps = 10,
        loopMode = AnimationLoopMode.ONCE,
        frames = listOf(
          FrameRect(x = 121, y = 41, width = 113, height = 153),
          FrameRect(x = 457, y = 18, width = 114, height = 160),
        ),
        pivot = SpritePivot(x = 0.5f, y = 1.0f),
        aerialFrames = listOf(0, 1),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_GAMEPLAY_A_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_LONG_JUMP,
        displayName = "Long Jump",
        category = AnimationCategory.CORE,
        frameCount = 2,
        fps = 8,
        loopMode = AnimationLoopMode.ONCE,
        frames = listOf(
          FrameRect(x = 807, y = 8, width = 140, height = 186),
          FrameRect(x = 1112, y = 37, width = 177, height = 126),
        ),
        pivot = SpritePivot(x = 0.5f, y = 1.0f),
        aerialFrames = listOf(0, 1),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_GAMEPLAY_A_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_AIR_BURST,
        displayName = "Air Burst",
        category = AnimationCategory.CORE,
        frameCount = 4,
        fps = 14,
        loopMode = AnimationLoopMode.ONCE,
        frames = listOf(
          FrameRect(x = 110, y = 228, width = 128, height = 155),
          FrameRect(x = 395, y = 215, width = 209, height = 179),
          FrameRect(x = 748, y = 242, width = 233, height = 127),
          FrameRect(x = 1134, y = 235, width = 141, height = 138),
        ),
        pivot = SpritePivot(x = 0.5f, y = 0.85f),
        vfxMotif = GlassVfxMotif.CHEVRON_SURGE,
        maxGlassShards = 12,
        aerialFrames = listOf(0, 1, 2, 3),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_GAMEPLAY_A_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_LANDING,
        displayName = "Landing & Recovery",
        category = AnimationCategory.CORE,
        frameCount = 2,
        fps = 12,
        loopMode = AnimationLoopMode.ONCE,
        frames = listOf(
          FrameRect(x = 90, y = 618, width = 160, height = 150),
          FrameRect(x = 453, y = 614, width = 135, height = 154),
        ),
        pivot = SpritePivot(x = 0.5f, y = 1.0f),
        dustEventFrames = listOf(0),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_GAMEPLAY_A_V1,
      ),

      // Moves (3) — mapped to existing [TBD] placeholder move IDs; h01_m1 packed in sonic_gameplay_a_atlas_v1
      AnimationClipSpec(
        clipId = CLIP_ATK_H01_M1,
        displayName = "Momentum Strike [TBD]",
        category = AnimationCategory.MOVE,
        frameCount = 4,
        fps = 14,
        loopMode = AnimationLoopMode.ONCE,
        frames = listOf(
          FrameRect(x = 106, y = 438, width = 133, height = 152),
          FrameRect(x = 415, y = 419, width = 205, height = 164),
          FrameRect(x = 772, y = 420, width = 179, height = 169),
          FrameRect(x = 1138, y = 433, width = 133, height = 157),
        ),
        pivot = SpritePivot(x = 0.5f, y = 1.0f),
        vfxMotif = GlassVfxMotif.SLASH_CRESCENT,
        hitStopFrames = 2,
        maxGlassShards = 10,
        dustEventFrames = listOf(0, 3),
        linkedMoveId = "h01_m1",
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_GAMEPLAY_A_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_ATK_H01_M2,
        displayName = "Vector Surge [TBD]",
        category = AnimationCategory.MOVE,
        frameCount = 6,
        fps = 14,
        loopMode = AnimationLoopMode.ONCE,
        vfxMotif = GlassVfxMotif.CHEVRON_SURGE,
        hitStopFrames = 3,
        maxGlassShards = 16,
        dustEventFrames = listOf(1, 3),
        linkedMoveId = "h01_m2",
        artStatus = ClipArtStatus.APPROVED_PREVIEW,
      ),
      AnimationClipSpec(
        clipId = CLIP_ATK_H01_ULT,
        displayName = "Overdrive Volley [TBD]",
        category = AnimationCategory.MOVE,
        frameCount = 6,
        fps = 16,
        loopMode = AnimationLoopMode.ONCE,
        vfxMotif = GlassVfxMotif.ORBIT_SHATTER_VOLLEY,
        hitStopFrames = 4,
        maxGlassShards = 28,
        aerialFrames = listOf(2, 3),
        dustEventFrames = listOf(0, 4),
        linkedMoveId = "h01_ult",
        artStatus = ClipArtStatus.APPROVED_PREVIEW,
      ),

      // Combat Reactions & Defense (7)
      AnimationClipSpec(
        clipId = CLIP_HIT_LIGHT,
        displayName = "Light Hit",
        category = AnimationCategory.REACTION,
        frameCount = 4,
        fps = 12,
        loopMode = AnimationLoopMode.ONCE,
        frames = listOf(
          FrameRect(x = 52, y = 34, width = 235, height = 336),
          FrameRect(x = 357, y = 33, width = 317, height = 342),
          FrameRect(x = 728, y = 31, width = 268, height = 302),
          FrameRect(x = 1090, y = 55, width = 229, height = 315),
        ),
        pivot = SpritePivot(x = 0.5f, y = 1.0f),
        vfxMotif = GlassVfxMotif.IMPACT_SHARD_LIGHT,
        hitStopFrames = 1,
        maxGlassShards = 6,
        aerialFrames = listOf(1, 2),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_GAMEPLAY_B_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_HIT_HEAVY,
        displayName = "Heavy Hit",
        category = AnimationCategory.REACTION,
        frameCount = 6,
        fps = 12,
        loopMode = AnimationLoopMode.ONCE,
        vfxMotif = GlassVfxMotif.IMPACT_SHARD_HEAVY,
        hitStopFrames = 2,
        maxGlassShards = 12,
        dustEventFrames = listOf(2, 4),
        artStatus = ClipArtStatus.APPROVED_PREVIEW,
      ),
      AnimationClipSpec(
        clipId = CLIP_HIT_POWERFUL,
        displayName = "Powerful Hit",
        category = AnimationCategory.REACTION,
        frameCount = 6,
        fps = 14,
        loopMode = AnimationLoopMode.ONCE,
        vfxMotif = GlassVfxMotif.IMPACT_SHARD_POWERFUL,
        hitStopFrames = 4,
        maxGlassShards = 20,
        aerialFrames = listOf(1, 2),
        dustEventFrames = listOf(4),
        artStatus = ClipArtStatus.APPROVED_PREVIEW,
      ),
      AnimationClipSpec(
        clipId = CLIP_KNOCKBACK,
        displayName = "Knockback",
        category = AnimationCategory.REACTION,
        frameCount = 6,
        fps = 14,
        loopMode = AnimationLoopMode.ONCE,
        aerialFrames = listOf(1, 2, 3, 4),
        artStatus = ClipArtStatus.APPROVED_PREVIEW,
      ),
      AnimationClipSpec(
        clipId = CLIP_KNOCKBACK_LAND,
        displayName = "Knockback Land",
        category = AnimationCategory.REACTION,
        frameCount = 6,
        fps = 14,
        loopMode = AnimationLoopMode.ONCE,
        dustEventFrames = listOf(0, 1, 2),
        artStatus = ClipArtStatus.APPROVED_PREVIEW,
      ),
      AnimationClipSpec(
        clipId = CLIP_GUARD,
        displayName = "Guard",
        category = AnimationCategory.DEFENSE,
        frameCount = 6,
        fps = 12,
        loopMode = AnimationLoopMode.HOLD,
        holdFrameIndex = 2,
        vfxMotif = GlassVfxMotif.HEX_GUARD_PANE,
        hitStopFrames = 2,
        maxGlassShards = 8,
        dustEventFrames = listOf(3),
        artStatus = ClipArtStatus.APPROVED_PREVIEW,
      ),
      AnimationClipSpec(
        clipId = CLIP_DODGE,
        displayName = "Dodge",
        category = AnimationCategory.DEFENSE,
        frameCount = 6,
        fps = 16,
        loopMode = AnimationLoopMode.ONCE,
        vfxMotif = GlassVfxMotif.REFRACTION_GHOST,
        maxGlassShards = 4,
        aerialFrames = listOf(3),
        dustEventFrames = listOf(4),
        artStatus = ClipArtStatus.APPROVED_PREVIEW,
      ),

      // Stun, Knockdown & Recovery (5)
      AnimationClipSpec(
        clipId = CLIP_STUNNED,
        displayName = "Stunned",
        category = AnimationCategory.RECOVERY,
        frameCount = 6,
        fps = 8,
        loopMode = AnimationLoopMode.LOOP,
        artStatus = ClipArtStatus.APPROVED_PREVIEW,
      ),
      AnimationClipSpec(
        clipId = CLIP_KNOCKDOWN,
        displayName = "Knockdown",
        category = AnimationCategory.RECOVERY,
        frameCount = 6,
        fps = 12,
        loopMode = AnimationLoopMode.ONCE,
        aerialFrames = listOf(1, 2),
        dustEventFrames = listOf(3),
        artStatus = ClipArtStatus.APPROVED_PREVIEW,
      ),
      AnimationClipSpec(
        clipId = CLIP_UNCONSCIOUS,
        displayName = "Unconscious",
        category = AnimationCategory.RECOVERY,
        frameCount = 4,
        fps = 4,
        loopMode = AnimationLoopMode.LOOP,
        artStatus = ClipArtStatus.APPROVED_PREVIEW,
      ),
      AnimationClipSpec(
        clipId = CLIP_RECOVER_STUN,
        displayName = "Recover Stun",
        category = AnimationCategory.RECOVERY,
        frameCount = 6,
        fps = 14,
        loopMode = AnimationLoopMode.ONCE,
        artStatus = ClipArtStatus.APPROVED_PREVIEW,
      ),
      AnimationClipSpec(
        clipId = CLIP_RECOVER_KNOCKDOWN,
        displayName = "Recover Knockdown",
        category = AnimationCategory.RECOVERY,
        frameCount = 6,
        fps = 14,
        loopMode = AnimationLoopMode.ONCE,
        aerialFrames = listOf(2, 3),
        dustEventFrames = listOf(4),
        artStatus = ClipArtStatus.APPROVED_PREVIEW,
      ),

      // Emotions (10) — 9 Wave 1 Approved & Packed across sonic_wave1_emo_a/b/c_atlas_v1 (defeat stays Wave 4)
      AnimationClipSpec(
        clipId = CLIP_SURPRISE,
        displayName = "Surprise",
        category = AnimationCategory.EMOTION,
        frameCount = 6,
        fps = 12,
        loopMode = AnimationLoopMode.ONCE,
        frames = gridFrames(startSlot = 14, count = 6),
        pivot = SpritePivot(x = 0.5f, y = 1.0f),
        aerialFrames = listOf(2, 3),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_WAVE1_EMO_B_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_HAPPY,
        displayName = "Happy",
        category = AnimationCategory.EMOTION,
        frameCount = 6,
        fps = 12,
        loopMode = AnimationLoopMode.ONCE,
        frames = gridFrames(startSlot = 8, count = 6),
        pivot = SpritePivot(x = 0.5f, y = 1.0f),
        aerialFrames = listOf(1, 2),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_WAVE1_EMO_A_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_SAD,
        displayName = "Sad",
        category = AnimationCategory.EMOTION,
        frameCount = 6,
        fps = 7,
        loopMode = AnimationLoopMode.LOOP,
        frames = gridFrames(startSlot = 14, count = 6),
        pivot = SpritePivot(x = 0.5f, y = 1.0f),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_WAVE1_EMO_A_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_ANGRY,
        displayName = "Angry",
        category = AnimationCategory.EMOTION,
        frameCount = 6,
        fps = 10,
        loopMode = AnimationLoopMode.HOLD,
        holdFrameIndex = 5,
        frames = gridFrames(startSlot = 0, count = 6),
        pivot = SpritePivot(x = 0.5f, y = 1.0f),
        dustEventFrames = listOf(2),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_WAVE1_EMO_B_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_CURIOUS,
        displayName = "Curious",
        category = AnimationCategory.EMOTION,
        frameCount = 8,
        fps = 9,
        loopMode = AnimationLoopMode.LOOP,
        frames = gridFrames(startSlot = 6, count = 8),
        pivot = SpritePivot(x = 0.5f, y = 1.0f),
        dustEventFrames = listOf(2, 4),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_WAVE1_EMO_B_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_LOW_HEALTH,
        displayName = "Low Health",
        category = AnimationCategory.EMOTION,
        frameCount = 6,
        fps = 8,
        loopMode = AnimationLoopMode.LOOP,
        frames = gridFrames(startSlot = 6, count = 6),
        pivot = SpritePivot(x = 0.5f, y = 1.0f),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_WAVE1_EMO_C_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_SLEEP,
        displayName = "Sleep",
        category = AnimationCategory.EMOTION,
        frameCount = 8,
        fps = 5,
        loopMode = AnimationLoopMode.LOOP,
        frames = gridFrames(startSlot = 0, count = 8),
        pivot = SpritePivot(x = 0.5f, y = 1.0f),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_WAVE1_EMO_A_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_DEFEAT,
        displayName = "Defeat",
        category = AnimationCategory.EMOTION,
        frameCount = 4,
        fps = 8,
        loopMode = AnimationLoopMode.HOLD,
        holdFrameIndex = 3,
        frames = listOf(
          FrameRect(x = 34, y = 456, width = 282, height = 309),
          FrameRect(x = 388, y = 459, width = 254, height = 306),
          FrameRect(x = 725, y = 477, width = 282, height = 287),
          FrameRect(x = 1041, y = 502, width = 318, height = 266),
        ),
        pivot = SpritePivot(x = 0.5f, y = 1.0f),
        dustEventFrames = listOf(1),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_GAMEPLAY_B_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_AFRAID,
        displayName = "Afraid",
        category = AnimationCategory.EMOTION,
        frameCount = 6,
        fps = 10,
        loopMode = AnimationLoopMode.LOOP,
        frames = gridFrames(startSlot = 0, count = 6),
        pivot = SpritePivot(x = 0.5f, y = 1.0f),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_WAVE1_EMO_C_V1,
      ),
      AnimationClipSpec(
        clipId = CLIP_VICTORY,
        displayName = "Victory",
        category = AnimationCategory.EMOTION,
        frameCount = 6,
        fps = 12,
        loopMode = AnimationLoopMode.ONCE,
        frames = gridFrames(startSlot = 12, count = 6),
        pivot = SpritePivot(x = 0.5f, y = 1.0f),
        aerialFrames = listOf(1, 2, 3),
        artStatus = ClipArtStatus.PACKED_ATLAS,
        atlasResourceName = ATLAS_WAVE1_EMO_C_V1,
      ),

      // Status Conditions (3 unique; stunned & unconscious aliased above)
      AnimationClipSpec(
        clipId = CLIP_BURNED,
        displayName = "Burned",
        category = AnimationCategory.STATUS,
        frameCount = 6,
        fps = 10,
        loopMode = AnimationLoopMode.LOOP,
        vfxMotif = GlassVfxMotif.STATUS_BURNED,
        maxGlassShards = 12,
        artStatus = ClipArtStatus.PENDING_GENERATION,
      ),
      AnimationClipSpec(
        clipId = CLIP_POISONED,
        displayName = "Poisoned",
        category = AnimationCategory.STATUS,
        frameCount = 6,
        fps = 8,
        loopMode = AnimationLoopMode.LOOP,
        vfxMotif = GlassVfxMotif.STATUS_POISONED,
        maxGlassShards = 12,
        artStatus = ClipArtStatus.PENDING_GENERATION,
      ),
      AnimationClipSpec(
        clipId = CLIP_FROZEN,
        displayName = "Frozen",
        category = AnimationCategory.STATUS,
        frameCount = 6,
        fps = 6,
        loopMode = AnimationLoopMode.HOLD,
        holdFrameIndex = 2,
        vfxMotif = GlassVfxMotif.STATUS_FROZEN,
        maxGlassShards = 12,
        artStatus = ClipArtStatus.PENDING_GENERATION,
      ),

      // Support Actions (4)
      AnimationClipSpec(
        clipId = CLIP_HEAL_ALLY,
        displayName = "Heal Ally",
        category = AnimationCategory.SUPPORT,
        frameCount = 6,
        fps = 12,
        loopMode = AnimationLoopMode.ONCE,
        vfxMotif = GlassVfxMotif.SUPPORT_HALO,
        maxGlassShards = 14,
        artStatus = ClipArtStatus.PENDING_GENERATION,
      ),
      AnimationClipSpec(
        clipId = CLIP_SHIELD_ALLY,
        displayName = "Shield Ally",
        category = AnimationCategory.SUPPORT,
        frameCount = 6,
        fps = 12,
        loopMode = AnimationLoopMode.ONCE,
        vfxMotif = GlassVfxMotif.SUPPORT_HALO,
        maxGlassShards = 14,
        artStatus = ClipArtStatus.PENDING_GENERATION,
      ),
      AnimationClipSpec(
        clipId = CLIP_BOOST_ALLY,
        displayName = "Boost Ally",
        category = AnimationCategory.SUPPORT,
        frameCount = 6,
        fps = 12,
        loopMode = AnimationLoopMode.ONCE,
        vfxMotif = GlassVfxMotif.SUPPORT_HALO,
        maxGlassShards = 14,
        artStatus = ClipArtStatus.PENDING_GENERATION,
      ),
      AnimationClipSpec(
        clipId = CLIP_REVIVE_ALLY,
        displayName = "Revive Ally",
        category = AnimationCategory.SUPPORT,
        frameCount = 6,
        fps = 12,
        loopMode = AnimationLoopMode.ONCE,
        vfxMotif = GlassVfxMotif.SUPPORT_HALO,
        maxGlassShards = 14,
        artStatus = ClipArtStatus.PENDING_GENERATION,
      ),

      // Entrances, Exits & Mission Completion (7 unique; victory exit aliased above)
      AnimationClipSpec(
        clipId = CLIP_BATTLE_ENTRANCE,
        displayName = "Battle Entrance",
        category = AnimationCategory.ENTRANCE_EXIT,
        frameCount = 6,
        fps = 14,
        loopMode = AnimationLoopMode.ONCE,
        dustEventFrames = listOf(3, 4),
        artStatus = ClipArtStatus.PENDING_GENERATION,
      ),
      AnimationClipSpec(
        clipId = CLIP_DEPLOYMENT,
        displayName = "Deployment",
        category = AnimationCategory.ENTRANCE_EXIT,
        frameCount = 6,
        fps = 14,
        loopMode = AnimationLoopMode.ONCE,
        aerialFrames = listOf(1, 2),
        dustEventFrames = listOf(3),
        artStatus = ClipArtStatus.PENDING_GENERATION,
      ),
      AnimationClipSpec(
        clipId = CLIP_TO_COMBAT_READY,
        displayName = "To Combat Ready",
        category = AnimationCategory.ENTRANCE_EXIT,
        frameCount = 6,
        fps = 12,
        loopMode = AnimationLoopMode.ONCE,
        artStatus = ClipArtStatus.PENDING_GENERATION,
      ),
      AnimationClipSpec(
        clipId = CLIP_DEFEAT_EXIT,
        displayName = "Defeat Exit",
        category = AnimationCategory.ENTRANCE_EXIT,
        frameCount = 6,
        fps = 12,
        loopMode = AnimationLoopMode.ONCE,
        artStatus = ClipArtStatus.PENDING_GENERATION,
      ),
      AnimationClipSpec(
        clipId = CLIP_WITHDRAW,
        displayName = "Withdraw",
        category = AnimationCategory.ENTRANCE_EXIT,
        frameCount = 6,
        fps = 14,
        loopMode = AnimationLoopMode.ONCE,
        dustEventFrames = listOf(1, 2),
        artStatus = ClipArtStatus.PENDING_GENERATION,
      ),
      AnimationClipSpec(
        clipId = CLIP_STANDARD_COMPLETION,
        displayName = "Standard Completion",
        category = AnimationCategory.COMPLETION,
        frameCount = 6,
        fps = 12,
        loopMode = AnimationLoopMode.ONCE,
        artStatus = ClipArtStatus.PENDING_GENERATION,
      ),
      AnimationClipSpec(
        clipId = CLIP_S_RANK_VICTORY,
        displayName = "S-Rank Victory",
        category = AnimationCategory.COMPLETION,
        frameCount = 6,
        fps = 14,
        loopMode = AnimationLoopMode.ONCE,
        vfxMotif = GlassVfxMotif.S_RANK_PRISM_GLINT,
        maxGlassShards = 18,
        artStatus = ClipArtStatus.APPROVED_PREVIEW,
      ),
    ),
  )
}

/**
 * Central registry mapping hero IDs to their sprite manifests.
 * Additional roster heroes register here as their art benchmarks are approved.
 */
object CharacterSpriteRegistry {
  private val manifests: Map<String, CharacterSpriteManifest> = mapOf(
    SonicAnimationCatalog.CHARACTER_ID to SonicAnimationCatalog.manifest,
    TailsAnimationCatalog.CHARACTER_ID to TailsAnimationCatalog.manifest,
    KnucklesAnimationCatalog.CHARACTER_ID to KnucklesAnimationCatalog.manifest,
  )

  fun manifestFor(characterId: String): CharacterSpriteManifest? = manifests[characterId]

  fun registeredCharacterIds(): Set<String> = manifests.keys
}
