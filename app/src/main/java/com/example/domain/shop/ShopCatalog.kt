package com.example.domain.shop

import com.example.data.placeholder.PlaceholderProgressionCatalog
import com.example.domain.model.ChaosEmeraldColor
import com.example.domain.model.ShopCurrency
import com.example.domain.model.ShopItemCategory
import com.example.domain.model.ShopListing
import com.example.domain.model.ShopSectionCategory
import com.example.domain.progression.ChaosEmeraldCatalog

/**
 * Centralized, 100% gameplay-funded Shop catalog covering all Phase 6D categories:
 * A. Supplies (upgrade materials, character unlock, profile cosmetic)
 * B. Chaos Emerald Essence (all 7 consumable colors)
 * C. Held Equipment (non-consumable relics & combat charms, 1 slot per hero)
 * D. Physical Chaos Emeralds (all 7 unique non-consumable Chaos Emeralds)
 * E. Future Offers (explicitly unavailable planned gameplay rewards)
 *
 * Strictly zero microtransactions, zero billing SKUs, zero loot boxes, and zero paywalls.
 */
object ShopCatalog {

  const val MAX_INVENTORY_STACK = 999_999

  fun defaultShopListings(): List<ShopListing> =
    supplyOffers() +
      essenceOffers() +
      heldEquipmentOffers() +
      physicalEmeraldOffers() +
      futureOffers()

  fun supplyOffers(): List<ShopListing> = listOf(
    ShopListing(
      id = "shop_01",
      title = "Kinetic Core ×5 [Placeholder]",
      description = "Move upgrade material earned strictly via gameplay Coins.",
      category = ShopItemCategory.LEVELING_MATERIAL,
      section = ShopSectionCategory.SUPPLIES,
      currency = ShopCurrency.GOLD_RINGS,
      cost = 250,
      rewardMaterialId = PlaceholderProgressionCatalog.MAT_KINETIC_CORE,
      rewardMaterialQuantity = 5,
      isOneTimePurchase = false,
      availabilityLabel = "Repeatable Supply",
    ),
    ShopListing(
      id = "shop_02",
      title = "Chaos Prism ×4 [Placeholder]",
      description = "Support & special move upgrade material earned via Chaos Shards.",
      category = ShopItemCategory.LEVELING_MATERIAL,
      section = ShopSectionCategory.SUPPLIES,
      currency = ShopCurrency.CHAOS_SHARDS,
      cost = 15,
      rewardMaterialId = PlaceholderProgressionCatalog.MAT_CHAOS_PRISM,
      rewardMaterialQuantity = 4,
      isOneTimePurchase = false,
      availabilityLabel = "Repeatable Supply",
    ),
    ShopListing(
      id = "shop_05",
      title = "Ultimate Crest ×2 [Placeholder]",
      description = "Ultimate move upgrade material earned with gameplay Coins (zero MTX).",
      category = ShopItemCategory.LEVELING_MATERIAL,
      section = ShopSectionCategory.SUPPLIES,
      currency = ShopCurrency.GOLD_RINGS,
      cost = 320,
      rewardMaterialId = PlaceholderProgressionCatalog.MAT_TUNING_CREST,
      rewardMaterialQuantity = 2,
      isOneTimePurchase = false,
      availabilityLabel = "Repeatable Supply",
    ),
    ShopListing(
      id = "shop_supply_essence_cores",
      title = "Kinetic Core ×4 · Essence Trade",
      description = "Convert surplus Green Chaos Essence into Move Upgrade Kinetic Cores (zero MTX).",
      category = ShopItemCategory.LEVELING_MATERIAL,
      section = ShopSectionCategory.SUPPLIES,
      currency = ShopCurrency.CHAOS_ESSENCE,
      priceEssenceColor = ChaosEmeraldColor.GREEN,
      cost = 2,
      rewardMaterialId = PlaceholderProgressionCatalog.MAT_KINETIC_CORE,
      rewardMaterialQuantity = 4,
      isOneTimePurchase = false,
      availabilityLabel = "Essence Exchange · Repeatable",
      isPlaceholder = false,
    ),
    ShopListing(
      id = "shop_03",
      title = "Unlock UNIT-06 [Placeholder]",
      description = "Deterministic unlock demonstrating non-gacha character acquisition.",
      category = ShopItemCategory.CHARACTER_UNLOCK,
      section = ShopSectionCategory.SUPPLIES,
      currency = ShopCurrency.CHAOS_SHARDS,
      cost = 40,
      unlockCharacterId = "hero_slot_06",
      maxOwnedQuantity = 1,
      isOneTimePurchase = true,
      availabilityLabel = "One-Time Squad Unlock",
      resonanceHint = "Adds UNIT-06 to Roster & Idle Operations",
    ),
    ShopListing(
      id = "shop_04",
      title = "Emerald Horizon Frame [Placeholder]",
      description = "In-game earned profile card frame cosmetic (zero microtransactions).",
      category = ShopItemCategory.PROFILE_COSMETIC,
      section = ShopSectionCategory.SUPPLIES,
      currency = ShopCurrency.GOLD_RINGS,
      cost = 400,
      rewardCosmeticId = "frame_gold_ring",
      maxOwnedQuantity = 1,
      isOneTimePurchase = true,
      availabilityLabel = "One-Time Profile Cosmetic",
    ),
  )

  fun essenceOffers(): List<ShopListing> = ChaosEmeraldColor.entries.map { color ->
    val (currency, cost) = when (color) {
      ChaosEmeraldColor.GREEN -> ShopCurrency.GOLD_RINGS to 180
      ChaosEmeraldColor.RED -> ShopCurrency.GOLD_RINGS to 180
      ChaosEmeraldColor.BLUE -> ShopCurrency.GOLD_RINGS to 180
      ChaosEmeraldColor.YELLOW -> ShopCurrency.GOLD_RINGS to 200
      ChaosEmeraldColor.PURPLE -> ShopCurrency.CHAOS_SHARDS to 8
      ChaosEmeraldColor.CYAN -> ShopCurrency.CHAOS_SHARDS to 8
      ChaosEmeraldColor.WHITE -> ShopCurrency.CHAOS_SHARDS to 10
    }
    val affinityHint = when (color) {
      ChaosEmeraldColor.GREEN -> "Preferred affinity: Sonic (-1 Essence per level)"
      ChaosEmeraldColor.RED -> "Preferred affinity: Shadow (-1 Essence per level)"
      else -> "Consumable progression material · Usable by any hero"
    }
    ShopListing(
      id = "shop_essence_${color.name.lowercase()}",
      title = "${color.essenceDisplayName} ×2",
      description = "Consumable progression Essence infused from ${color.defaultSourceHint.lowercase()}. Cannot be equipped.",
      category = ShopItemCategory.CHAOS_ESSENCE,
      section = ShopSectionCategory.CHAOS_ESSENCE,
      currency = currency,
      cost = cost,
      rewardEssenceColor = color,
      rewardEssenceQuantity = 2,
      isOneTimePurchase = false,
      isPlaceholder = false,
      availabilityLabel = "Consumable Material",
      resonanceHint = affinityHint,
    )
  }

  fun heldEquipmentOffers(): List<ShopListing> = listOf(
    ShopListing(
      id = "shop_relic_ring_magnet",
      title = "Ring Magnet Charm",
      description = "Non-consumable Combat Charm (+12 PWR, +8 HP, +4 ATK, +4 Courage). 1 held slot per hero.",
      category = ShopItemCategory.HELD_EQUIPMENT,
      section = ShopSectionCategory.HELD_EQUIPMENT,
      currency = ShopCurrency.GOLD_RINGS,
      cost = 380,
      rewardHeldItemId = ChaosEmeraldCatalog.RELIC_RING_MAGNET_CHARM_ID,
      rewardHeldItemQuantity = 1,
      maxOwnedQuantity = 1,
      isOneTimePurchase = true,
      isPlaceholder = false,
      availabilityLabel = "Unique Held Charm · 1 Slot/Hero",
      resonanceHint = "Usable by any unlocked hero · Swap freely in Vault",
    ),
    ShopListing(
      id = "shop_relic_coastal_wind",
      title = "Coastal Wind Emblem",
      description = "Non-consumable Support Relic (+14 PWR, +10 HP, +5 Counter, +3 DEF). 1 held slot per hero.",
      category = ShopItemCategory.HELD_EQUIPMENT,
      section = ShopSectionCategory.HELD_EQUIPMENT,
      currency = ShopCurrency.CHAOS_SHARDS,
      cost = 20,
      rewardHeldItemId = ChaosEmeraldCatalog.RELIC_COASTAL_WIND_EMBLEM_ID,
      rewardHeldItemQuantity = 1,
      maxOwnedQuantity = 1,
      isOneTimePurchase = true,
      isPlaceholder = false,
      availabilityLabel = "Unique Support Relic · 1 Slot/Hero",
      resonanceHint = "Usable by any unlocked hero · Never consumed on unequip",
    ),
    ShopListing(
      id = "shop_relic_monolith_core",
      title = "Monolith Focus Core",
      description = "Essence-forged Support Relic (+16 PWR, +6 Special, +6 Wisdom, +4 Fortitude). Funded via Red Essence.",
      category = ShopItemCategory.HELD_EQUIPMENT,
      section = ShopSectionCategory.HELD_EQUIPMENT,
      currency = ShopCurrency.CHAOS_ESSENCE,
      priceEssenceColor = ChaosEmeraldColor.RED,
      cost = 3,
      rewardHeldItemId = ChaosEmeraldCatalog.RELIC_MONOLITH_FOCUS_CORE_ID,
      rewardHeldItemQuantity = 1,
      maxOwnedQuantity = 1,
      isOneTimePurchase = true,
      isPlaceholder = false,
      availabilityLabel = "Essence-Funded Unique Relic",
      resonanceHint = "Specializes in Special & Wisdom scaling",
    ),
    ShopListing(
      id = "shop_relic_harbor_aegis",
      title = "Harbor Aegis Plate",
      description = "Non-consumable Combat Charm (+15 PWR, +18 HP, +6 DEF, +4 Fortitude). 1 held slot per hero.",
      category = ShopItemCategory.HELD_EQUIPMENT,
      section = ShopSectionCategory.HELD_EQUIPMENT,
      currency = ShopCurrency.GOLD_RINGS,
      cost = 520,
      rewardHeldItemId = ChaosEmeraldCatalog.RELIC_HARBOR_AEGIS_PLATE_ID,
      rewardHeldItemQuantity = 1,
      maxOwnedQuantity = 1,
      isOneTimePurchase = true,
      isPlaceholder = false,
      availabilityLabel = "Unique Held Charm · 1 Slot/Hero",
      resonanceHint = "Defensive vanguard gear · Usable by any hero",
    ),
  )

  fun physicalEmeraldOffers(): List<ShopListing> = ChaosEmeraldColor.entries.map { color ->
    val emeraldItem = ChaosEmeraldCatalog.getHeldEquipmentById(color.emeraldItemId)!!
    val cost = when (color) {
      ChaosEmeraldColor.GREEN -> 35
      ChaosEmeraldColor.RED -> 35
      ChaosEmeraldColor.BLUE -> 35
      ChaosEmeraldColor.YELLOW -> 40
      ChaosEmeraldColor.CYAN -> 45
      ChaosEmeraldColor.PURPLE -> 50
      ChaosEmeraldColor.WHITE -> 60
    }
    val resonanceNote = when (color) {
      ChaosEmeraldColor.GREEN -> "Resonates naturally with Sonic (+18 Resonance Power & Green Aura)"
      ChaosEmeraldColor.RED -> "Awakens Shadow's Chaos Control (+35% potency & Crimson Aura)"
      else -> "Non-consumable physical artifact · Also earnable via ${color.defaultSourceHint}"
    }
    ShopListing(
      id = "shop_emerald_${color.name.lowercase()}",
      title = color.emeraldDisplayName,
      description = "${emeraldItem.description} Permanent account artifact (1 per account).",
      category = ShopItemCategory.PHYSICAL_CHAOS_EMERALD,
      section = ShopSectionCategory.PHYSICAL_EMERALDS,
      currency = ShopCurrency.CHAOS_SHARDS,
      cost = cost,
      rewardHeldItemId = color.emeraldItemId,
      rewardHeldItemQuantity = 1,
      maxOwnedQuantity = 1,
      isOneTimePurchase = true,
      isPlaceholder = false,
      availabilityLabel = "Unique Physical Artifact (1 Max)",
      resonanceHint = resonanceNote,
    )
  }

  fun futureOffers(): List<ShopListing> = listOf(
    ShopListing(
      id = "shop_future_emerald_trial_relic",
      title = "Super Resonance Emblem",
      description = "Planned late-campaign Held Relic earned exclusively through Zone 2+ Emerald Trials.",
      category = ShopItemCategory.FUTURE_OFFER,
      section = ShopSectionCategory.FUTURE_OFFERS,
      currency = ShopCurrency.CHAOS_SHARDS,
      cost = 90,
      isOneTimePurchase = true,
      isPurchasable = false,
      isPlaceholder = true,
      availabilityLabel = "Coming Soon · Gameplay Earnable Only",
      resonanceHint = "Locked until Emerald Trial campaign release",
    ),
    ShopListing(
      id = "shop_future_ruins_badge",
      title = "Ancient Monoliths Vanguard Seal",
      description = "Planned Zone 2 exploration achievement reward & profile badge unlock.",
      category = ShopItemCategory.FUTURE_OFFER,
      section = ShopSectionCategory.FUTURE_OFFERS,
      currency = ShopCurrency.CHAOS_SHARDS,
      cost = 45,
      isOneTimePurchase = true,
      isPurchasable = false,
      isPlaceholder = true,
      availabilityLabel = "Planned Zone 2 Reward",
      resonanceHint = "Not yet released · Zero paywalls",
    ),
    ShopListing(
      id = "shop_future_companion_crest",
      title = "Horizon Wingman Crest",
      description = "Planned squad milestone cosmetic earned via future multi-act challenges.",
      category = ShopItemCategory.FUTURE_OFFER,
      section = ShopSectionCategory.FUTURE_OFFERS,
      currency = ShopCurrency.GOLD_RINGS,
      cost = 750,
      isOneTimePurchase = true,
      isPurchasable = false,
      isPlaceholder = true,
      availabilityLabel = "Future Milestone Reward",
      resonanceHint = "Unimplemented future reward slot",
    ),
  )

  /**
   * Validates catalog definitions for positive pricing, valid currencies, and non-consumable invariants.
   */
  fun validateOffer(offer: ShopListing): String? {
    if (offer.cost <= 0) return "Offer ${offer.id} must have strictly positive cost (was ${offer.cost})."
    if (offer.currency == ShopCurrency.CHAOS_ESSENCE && offer.priceEssenceColor == null) {
      return "Essence-priced offer ${offer.id} is missing priceEssenceColor."
    }
    if (!offer.isPurchasable) return null
    val hasValidReward = when (offer.category) {
      ShopItemCategory.LEVELING_MATERIAL -> !offer.rewardMaterialId.isNullOrBlank() && offer.rewardMaterialQuantity > 0
      ShopItemCategory.CHAOS_ESSENCE -> offer.rewardEssenceColor != null && offer.rewardEssenceQuantity > 0
      ShopItemCategory.HELD_EQUIPMENT, ShopItemCategory.PHYSICAL_CHAOS_EMERALD -> {
        val held = offer.rewardHeldItemId?.let { ChaosEmeraldCatalog.getHeldEquipmentById(it) }
        held != null && !held.isConsumable && offer.rewardHeldItemQuantity > 0
      }
      ShopItemCategory.CHARACTER_UNLOCK -> !offer.unlockCharacterId.isNullOrBlank()
      ShopItemCategory.PROFILE_COSMETIC -> !offer.rewardCosmeticId.isNullOrBlank() || offer.id == "shop_04"
      ShopItemCategory.FUTURE_OFFER -> false
    }
    if (!hasValidReward) return "Offer ${offer.id} has incomplete or invalid reward configuration."
    return null
  }
}
