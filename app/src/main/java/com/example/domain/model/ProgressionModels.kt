package com.example.domain.model

/**
 * Zero-microtransaction game economy wallet.
 * Both Gold Rings and Chaos Shards are strictly earned through gameplay.
 */
data class EconomyWallet(
  val goldRings: Int,
  val chaosShards: Int,
)

/**
 * Individual vertical Idle Banner bound to one unlocked character.
 * Leveling the character levels the banner and scales passive output.
 */
data class IdleBannerState(
  val characterId: String,
  val assignedEnvironmentId: String,
  val pendingRings: Int,
  val pendingShards: Int,
  val ringsPerHourPlaceholder: Int,
  val shardsPerHourPlaceholder: Int,
  val progressFraction: Float, // 0..1 visual cycle indicator
)

/**
 * Temporary 4th Friend-Assist slot for eligible replay missions.
 * Strictly separate from permanent 3-character combat deployment.
 */
data class FriendAssistEntry(
  val friendId: String,
  val playerHandle: String,
  val accountLevel: Int,
  val favoriteCharacterId: String,
  val powerRatingPlaceholder: Int,
  val statusLabel: String,
  val isPlaceholder: Boolean = true,
)

enum class ShopCurrency {
  GOLD_RINGS,
  CHAOS_SHARDS,
}

enum class ShopItemCategory(val label: String) {
  LEVELING_MATERIAL("Material"),
  CHARACTER_UNLOCK("Character"),
  PROFILE_COSMETIC("Cosmetic"),
}

/**
 * Deterministic in-game shop listing.
 * Zero real-money purchases, loot boxes, or paywalled exclusives.
 */
data class ShopListing(
  val id: String,
  val title: String,
  val description: String,
  val category: ShopItemCategory,
  val currency: ShopCurrency,
  val cost: Int,
  val isPurchased: Boolean = false,
  val isPlaceholder: Boolean = true,
  val rewardMaterialId: String? = null,
  val rewardMaterialQuantity: Int = 0,
)

/**
 * Achievement categories defined in the foundational Player Profile brief.
 */
enum class AchievementCategory(val label: String) {
  ADVENTURE("Adventure"),
  COLLECTION("Collection"),
  COMBAT("Combat"),
  MASTERY("Mastery"),
  EXPLORATION("Exploration"),
  SOCIAL("Social"),
  ENDGAME("Endgame"),
}

data class AchievementEntry(
  val id: String,
  val category: AchievementCategory,
  val title: String,
  val description: String,
  val progressCurrent: Int,
  val progressTarget: Int,
  val rewardLabel: String,
  val isCompleted: Boolean,
)

data class ChallengeEntry(
  val id: String,
  val title: String,
  val objective: String,
  val progressCurrent: Int,
  val progressTarget: Int,
  val rewardLabel: String,
)

enum class CustomizationSlot(val label: String) {
  BACKGROUND("Card Background"),
  POSE("Character Pose"),
  FRAME("Card Frame"),
  EFFECT("Visual Effect"),
  TITLE("Profile Title"),
  NAMEPLATE("Nameplate"),
}

data class ProfileCustomizationOption(
  val id: String,
  val slot: CustomizationSlot,
  val label: String,
  val unlockMethod: String,
  val accentColorHex: Long,
  val isUnlocked: Boolean = true,
)

data class PlayerProfile(
  val playerName: String,
  val accountLevel: Int,
  val accountXpFraction: Float,
  val favoriteCharacterId: String, // Independent from Showcase & Combat Deployment
  val equippedBackgroundId: String,
  val equippedPoseId: String,
  val equippedFrameId: String,
  val equippedEffectId: String,
  val equippedTitleId: String,
  val equippedNameplateId: String,
  val zonesDiscovered: Int,
  val secretsFound: Int,
  val battlesClearedPlaceholder: Int,
)
