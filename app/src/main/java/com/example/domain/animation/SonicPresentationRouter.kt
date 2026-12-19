package com.example.domain.animation

import com.example.ui.screens.ProgressionSlide

/**
 * Presentation and gameplay states for Sonic that map cleanly to the 13 approved
 * Wave 1 production clips (plus the preserved `sonic_exit_victory` alias).
 */
enum class SonicPresentationState {
  IDLE,
  IDLE_JOG,
  MISSION_SPRINT,
  COMBAT_READY,
  SLEEP,
  HAPPY,
  SAD,
  ANGRY,
  CURIOUS,
  SURPRISE,
  AFRAID,
  LOW_HEALTH,
  VICTORY,
  EXIT_VICTORY,
}

/**
 * Centralized, deterministic animation clip router connecting Mobius Heroes screens and
 * gameplay states to Sonic's approved Wave 1 sprite atlases without hardcoding clip IDs
 * across UI composables.
 */
object SonicPresentationRouter {

  /**
   * Resolves the canonical clip or preserved alias ID for any [SonicPresentationState].
   */
  fun clipIdFor(state: SonicPresentationState): String = when (state) {
    SonicPresentationState.IDLE -> SonicAnimationCatalog.CLIP_IDLE
    SonicPresentationState.IDLE_JOG -> SonicAnimationCatalog.CLIP_IDLE_RUN
    SonicPresentationState.MISSION_SPRINT -> SonicAnimationCatalog.CLIP_MISSION_RUN
    SonicPresentationState.COMBAT_READY -> SonicAnimationCatalog.CLIP_COMBAT_READY
    SonicPresentationState.SLEEP -> SonicAnimationCatalog.CLIP_SLEEP
    SonicPresentationState.HAPPY -> SonicAnimationCatalog.CLIP_HAPPY
    SonicPresentationState.SAD -> SonicAnimationCatalog.CLIP_SAD
    SonicPresentationState.ANGRY -> SonicAnimationCatalog.CLIP_ANGRY
    SonicPresentationState.CURIOUS -> SonicAnimationCatalog.CLIP_CURIOUS
    SonicPresentationState.SURPRISE -> SonicAnimationCatalog.CLIP_SURPRISE
    SonicPresentationState.AFRAID -> SonicAnimationCatalog.CLIP_AFRAID
    SonicPresentationState.LOW_HEALTH -> SonicAnimationCatalog.CLIP_LOW_HEALTH
    SonicPresentationState.VICTORY -> SonicAnimationCatalog.CLIP_VICTORY
    SonicPresentationState.EXIT_VICTORY -> SonicAnimationCatalog.ALIAS_EXIT_VICTORY
  }

  /** Team runway showcase: full mission sprint when scrolling along the living backdrop. */
  fun teamRunwayClip(isScrolling: Boolean = true): String =
    if (isScrolling) SonicAnimationCatalog.CLIP_MISSION_RUN else SonicAnimationCatalog.CLIP_IDLE

  /** Team builder / slot picker cards: combat-ready stance for active squad members, idle otherwise. */
  fun teamSlotClip(isDeployed: Boolean): String =
    if (isDeployed) SonicAnimationCatalog.CLIP_COMBAT_READY else SonicAnimationCatalog.CLIP_IDLE

  /** Idle resource collection banner: joyful celebration on claim, idle jog while actively gathering. */
  fun idleBannerClip(recentlyClaimed: Boolean, isGathering: Boolean = true): String = when {
    recentlyClaimed -> SonicAnimationCatalog.CLIP_HAPPY
    isGathering -> SonicAnimationCatalog.CLIP_IDLE_RUN
    else -> SonicAnimationCatalog.CLIP_SLEEP
  }

  /** Friend assist cards: victory pose when slotted as active 4th replay assist, idle otherwise. */
  fun friendAssistClip(isSelected: Boolean): String =
    if (isSelected) SonicAnimationCatalog.ALIAS_EXIT_VICTORY else SonicAnimationCatalog.CLIP_IDLE

  /** Roster showcase pager: deployed heroes show combat stance; favorite shows victory; default idle. */
  fun rosterShowcaseClip(isActivePage: Boolean, isDeployed: Boolean, isFavorite: Boolean): String = when {
    !isActivePage -> SonicAnimationCatalog.CLIP_IDLE
    isFavorite -> SonicAnimationCatalog.CLIP_VICTORY
    isDeployed -> SonicAnimationCatalog.CLIP_COMBAT_READY
    else -> SonicAnimationCatalog.CLIP_IDLE
  }

  /** Character progression inspection slides: contextual presentation across tabs and level-up. */
  fun progressionSlideClip(slide: ProgressionSlide, recentlyLeveledUp: Boolean = false): String = when {
    recentlyLeveledUp -> SonicAnimationCatalog.CLIP_HAPPY
    slide == ProgressionSlide.MOVES -> SonicAnimationCatalog.CLIP_COMBAT_READY
    slide == ProgressionSlide.ATTRIBUTES -> SonicAnimationCatalog.CLIP_CURIOUS
    slide == ProgressionSlide.REVIVAL -> SonicAnimationCatalog.CLIP_LOW_HEALTH
    else -> SonicAnimationCatalog.CLIP_IDLE
  }

  /** Player profile card: maps equipped profile poses directly to Wave 1 production clips. */
  fun profilePoseClip(poseOptionId: String?): String = when (poseOptionId) {
    "pose_sprint" -> SonicAnimationCatalog.CLIP_MISSION_RUN
    "pose_guard" -> SonicAnimationCatalog.CLIP_COMBAT_READY
    else -> SonicAnimationCatalog.CLIP_IDLE
  }

  /** Combat preview battlefield: combat-ready stance in boss encounters, idle in standard staging, low-health when critical. */
  fun combatPreviewClip(isBossMode: Boolean, hpFraction: Float = 1f): String = when {
    hpFraction <= 0.25f -> SonicAnimationCatalog.CLIP_LOW_HEALTH
    isBossMode -> SonicAnimationCatalog.CLIP_COMBAT_READY
    else -> SonicAnimationCatalog.CLIP_IDLE
  }

  /**
   * Glass VFX preview lab: uses the requested clip directly once packed, and routes unpacked
   * Wave 2–4 preview clips to the closest approved Wave 1 v8 clip so the live Stage 4 Glass VFX
   * layer always composites cleanly over real v8 Sonic pixel art.
   */
  fun vfxLabClip(requestedClipId: String, manifest: CharacterSpriteManifest = SonicAnimationCatalog.manifest): String {
    if (manifest.hasPackedAtlasFor(requestedClipId)) {
      return requestedClipId
    }
    return when (requestedClipId) {
      SonicAnimationCatalog.CLIP_ATK_H01_M1,
      SonicAnimationCatalog.CLIP_ATK_H01_M2,
      SonicAnimationCatalog.CLIP_ATK_H01_ULT -> SonicAnimationCatalog.CLIP_ANGRY
      SonicAnimationCatalog.CLIP_S_RANK_VICTORY -> SonicAnimationCatalog.CLIP_VICTORY
      SonicAnimationCatalog.CLIP_GUARD,
      SonicAnimationCatalog.CLIP_DODGE -> SonicAnimationCatalog.CLIP_COMBAT_READY
      SonicAnimationCatalog.CLIP_HIT_LIGHT -> SonicAnimationCatalog.CLIP_SURPRISE
      SonicAnimationCatalog.CLIP_HIT_HEAVY,
      SonicAnimationCatalog.CLIP_HIT_POWERFUL -> SonicAnimationCatalog.CLIP_LOW_HEALTH
      SonicAnimationCatalog.CLIP_BURNED,
      SonicAnimationCatalog.CLIP_POISONED -> SonicAnimationCatalog.CLIP_LOW_HEALTH
      SonicAnimationCatalog.CLIP_FROZEN -> SonicAnimationCatalog.CLIP_AFRAID
      SonicAnimationCatalog.CLIP_HEAL_ALLY -> SonicAnimationCatalog.CLIP_HAPPY
      else -> SonicAnimationCatalog.CLIP_COMBAT_READY
    }
  }
}
