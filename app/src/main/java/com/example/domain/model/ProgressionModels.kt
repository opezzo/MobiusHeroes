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
  CHAOS_ESSENCE,
  ;

  fun displayLabel(essenceColor: ChaosEmeraldColor? = null): String = when (this) {
    GOLD_RINGS -> "Coins"
    CHAOS_SHARDS -> "Shards"
    CHAOS_ESSENCE -> essenceColor?.let { "${it.colorName} Essence" } ?: "Essence"
  }
}

enum class ShopSectionCategory(val label: String) {
  SUPPLIES("Supplies"),
  CHAOS_ESSENCE("Essence"),
  HELD_EQUIPMENT("Held Gear"),
  PHYSICAL_EMERALDS("Emeralds"),
  FUTURE_OFFERS("Future"),
}

enum class ShopItemCategory(val label: String) {
  LEVELING_MATERIAL("Material"),
  CHARACTER_UNLOCK("Character"),
  PROFILE_COSMETIC("Cosmetic"),
  CHAOS_ESSENCE("Chaos Essence"),
  HELD_EQUIPMENT("Held Equipment"),
  PHYSICAL_CHAOS_EMERALD("Physical Emerald"),
  FUTURE_OFFER("Planned Reward"),
  ;

  fun defaultSection(): ShopSectionCategory = when (this) {
    LEVELING_MATERIAL, CHARACTER_UNLOCK, PROFILE_COSMETIC -> ShopSectionCategory.SUPPLIES
    CHAOS_ESSENCE -> ShopSectionCategory.CHAOS_ESSENCE
    HELD_EQUIPMENT -> ShopSectionCategory.HELD_EQUIPMENT
    PHYSICAL_CHAOS_EMERALD -> ShopSectionCategory.PHYSICAL_EMERALDS
    FUTURE_OFFER -> ShopSectionCategory.FUTURE_OFFERS
  }
}

/**
 * Deterministic gameplay-funded in-game shop listing.
 * Zero real-money purchases, billing SDKs, loot boxes, or paywalled exclusives.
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
  val section: ShopSectionCategory = category.defaultSection(),
  val priceEssenceColor: ChaosEmeraldColor? = null,
  val rewardEssenceColor: ChaosEmeraldColor? = null,
  val rewardEssenceQuantity: Int = 0,
  val rewardHeldItemId: String? = null,
  val rewardHeldItemQuantity: Int = 0,
  val unlockCharacterId: String? = null,
  val rewardCosmeticId: String? = null,
  val maxOwnedQuantity: Int? = null,
  val isOneTimePurchase: Boolean = category in setOf(
    ShopItemCategory.CHARACTER_UNLOCK,
    ShopItemCategory.PROFILE_COSMETIC,
    ShopItemCategory.HELD_EQUIPMENT,
    ShopItemCategory.PHYSICAL_CHAOS_EMERALD,
  ),
  val isPurchasable: Boolean = category != ShopItemCategory.FUTURE_OFFER,
  val availabilityLabel: String = if (category == ShopItemCategory.FUTURE_OFFER) {
    "Planned Gameplay Reward · Unavailable"
  } else {
    "Gameplay Earned"
  },
  val resonanceHint: String? = null,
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
