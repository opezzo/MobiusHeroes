package com.example.domain.shop

import com.example.domain.model.ChaosEmeraldColor
import com.example.domain.model.EconomyWallet
import com.example.domain.model.HeroCharacter
import com.example.domain.model.ShopCurrency
import com.example.domain.model.ShopItemCategory
import com.example.domain.model.ShopListing

enum class ShopRejectionKind {
  INVALID_OFFER,
  UNAVAILABLE_FUTURE_OFFER,
  DUPLICATE_TRANSACTION,
  ALREADY_OWNED,
  OWNERSHIP_CAP_REACHED,
  INSUFFICIENT_FUNDS,
  ARITHMETIC_OVERFLOW,
}

data class ShopTransactionSnapshot(
  val wallet: EconomyWallet,
  val essenceInventory: Map<ChaosEmeraldColor, Int>,
  val materialInventory: Map<String, Int>,
  val heldItemInventory: Map<String, Int>,
  val characters: List<HeroCharacter>,
  val purchasedShopListingIds: Set<String>,
  val processedTransactionTokens: Set<String> = emptySet(),
)

sealed interface ShopPurchaseResult {
  data class Success(
    val listing: ShopListing,
    val updatedWallet: EconomyWallet,
    val updatedEssenceInventory: Map<ChaosEmeraldColor, Int>,
    val updatedMaterialInventory: Map<String, Int>,
    val updatedHeldItemInventory: Map<String, Int>,
    val unlockedCharacterId: String?,
    val updatedPurchasedListingIds: Set<String>,
    val updatedProcessedTokens: Set<String>,
    val summaryMessage: String,
  ) : ShopPurchaseResult

  data class Rejected(
    val kind: ShopRejectionKind,
    val reason: String,
  ) : ShopPurchaseResult
}

/**
 * Pure Kotlin transaction engine for the gameplay-funded Shop:
 * - Atomic pre-validation (no partial balance deductions or inventory mutations on failure)
 * - Positive cost, overflow-safe addition, and underflow-safe subtraction checks
 * - Duplicate purchase prevention via one-time locks, live held/unlock ownership sync, & transaction tokens
 * - Physical Chaos Emerald uniqueness (max 1 per account) synced across Shop & Gameplay rewards
 */
object ShopTransactionEngine {

  private const val MAX_STORED_TX_TOKENS = 256

  fun isListingOwned(
    listing: ShopListing,
    purchasedShopListingIds: Set<String>,
    heldItemInventory: Map<String, Int>,
    characters: List<HeroCharacter>,
  ): Boolean {
    if (!listing.isPurchasable) return false
    return when (listing.category) {
      ShopItemCategory.PHYSICAL_CHAOS_EMERALD,
      ShopItemCategory.HELD_EQUIPMENT -> {
        val itemId = listing.rewardHeldItemId
        val ownedQty = if (itemId != null) (heldItemInventory[itemId] ?: 0) else 0
        val cap = listing.maxOwnedQuantity ?: 1
        ownedQty >= cap || (listing.isOneTimePurchase && listing.id in purchasedShopListingIds)
      }
      ShopItemCategory.CHARACTER_UNLOCK -> {
        val targetId = listing.unlockCharacterId ?: "hero_slot_06"
        val unlocked = characters.firstOrNull { it.id == targetId }?.isUnlocked == true
        unlocked || listing.id in purchasedShopListingIds
      }
      ShopItemCategory.PROFILE_COSMETIC -> listing.id in purchasedShopListingIds
      ShopItemCategory.LEVELING_MATERIAL,
      ShopItemCategory.CHAOS_ESSENCE -> listing.isOneTimePurchase && listing.id in purchasedShopListingIds
      ShopItemCategory.FUTURE_OFFER -> false
    }
  }

  fun resolveEffectiveListings(
    catalog: List<ShopListing>,
    purchasedShopListingIds: Set<String>,
    heldItemInventory: Map<String, Int>,
    characters: List<HeroCharacter>,
  ): List<ShopListing> = catalog.map { listing ->
    val owned = isListingOwned(listing, purchasedShopListingIds, heldItemInventory, characters)
    if (listing.isPurchased == owned) listing else listing.copy(isPurchased = owned)
  }

  fun availableBalanceFor(
    listing: ShopListing,
    wallet: EconomyWallet,
    essenceInventory: Map<ChaosEmeraldColor, Int>,
  ): Int = when (listing.currency) {
    ShopCurrency.GOLD_RINGS -> wallet.goldRings.coerceAtLeast(0)
    ShopCurrency.CHAOS_SHARDS -> wallet.chaosShards.coerceAtLeast(0)
    ShopCurrency.CHAOS_ESSENCE -> listing.priceEssenceColor?.let { (essenceInventory[it] ?: 0).coerceAtLeast(0) } ?: 0
  }

  fun executePurchase(
    listing: ShopListing?,
    snapshot: ShopTransactionSnapshot,
    transactionToken: String? = null,
  ): ShopPurchaseResult {
    if (listing == null) {
      return ShopPurchaseResult.Rejected(
        kind = ShopRejectionKind.INVALID_OFFER,
        reason = "Offer does not exist in Shop catalog.",
      )
    }

    val normalizedToken = transactionToken?.trim()?.takeIf { it.isNotEmpty() }
    if (normalizedToken != null && normalizedToken in snapshot.processedTransactionTokens) {
      return ShopPurchaseResult.Rejected(
        kind = ShopRejectionKind.DUPLICATE_TRANSACTION,
        reason = "Transaction already processed.",
      )
    }

    if (!listing.isPurchasable || listing.category == ShopItemCategory.FUTURE_OFFER) {
      return ShopPurchaseResult.Rejected(
        kind = ShopRejectionKind.UNAVAILABLE_FUTURE_OFFER,
        reason = "${listing.title} is a planned gameplay reward and is not available for purchase yet.",
      )
    }

    val catalogError = ShopCatalog.validateOffer(listing)
    if (catalogError != null) {
      return ShopPurchaseResult.Rejected(
        kind = ShopRejectionKind.INVALID_OFFER,
        reason = catalogError,
      )
    }

    if (
      isListingOwned(
        listing = listing,
        purchasedShopListingIds = snapshot.purchasedShopListingIds,
        heldItemInventory = snapshot.heldItemInventory,
        characters = snapshot.characters,
      )
    ) {
      return ShopPurchaseResult.Rejected(
        kind = ShopRejectionKind.ALREADY_OWNED,
        reason = "${listing.title} is already owned.",
      )
    }

    val available = availableBalanceFor(listing, snapshot.wallet, snapshot.essenceInventory)
    if (available < listing.cost) {
      val currencyLabel = listing.currency.displayLabel(listing.priceEssenceColor)
      val shortfall = listing.cost - available
      return ShopPurchaseResult.Rejected(
        kind = ShopRejectionKind.INSUFFICIENT_FUNDS,
        reason = "Need $shortfall more $currencyLabel (${available}/${listing.cost}).",
      )
    }

    // Overflow-safe check on reward inventory before deducting currency
    val nextMaterials = snapshot.materialInventory.toMutableMap()
    val nextEssence = snapshot.essenceInventory.toMutableMap()
    val nextHeld = snapshot.heldItemInventory.toMutableMap()
    var unlockedHeroId: String? = null

    when (listing.category) {
      ShopItemCategory.LEVELING_MATERIAL -> {
        val matId = listing.rewardMaterialId!!
        val current = (nextMaterials[matId] ?: 0).coerceAtLeast(0)
        val sum = current.toLong() + listing.rewardMaterialQuantity.toLong()
        if (sum > ShopCatalog.MAX_INVENTORY_STACK.toLong()) {
          return ShopPurchaseResult.Rejected(
            kind = ShopRejectionKind.ARITHMETIC_OVERFLOW,
            reason = "Material storage limit reached for ${listing.title}.",
          )
        }
        nextMaterials[matId] = sum.toInt()
      }

      ShopItemCategory.CHAOS_ESSENCE -> {
        val color = listing.rewardEssenceColor!!
        val current = (nextEssence[color] ?: 0).coerceAtLeast(0)
        val sum = current.toLong() + listing.rewardEssenceQuantity.toLong()
        if (sum > ShopCatalog.MAX_INVENTORY_STACK.toLong()) {
          return ShopPurchaseResult.Rejected(
            kind = ShopRejectionKind.ARITHMETIC_OVERFLOW,
            reason = "${color.essenceDisplayName} storage limit reached.",
          )
        }
        nextEssence[color] = sum.toInt()
      }

      ShopItemCategory.HELD_EQUIPMENT,
      ShopItemCategory.PHYSICAL_CHAOS_EMERALD -> {
        val itemId = listing.rewardHeldItemId!!
        val current = (nextHeld[itemId] ?: 0).coerceAtLeast(0)
        val maxCap = listing.maxOwnedQuantity ?: 1
        val sum = current.toLong() + listing.rewardHeldItemQuantity.toLong()
        if (current >= maxCap || sum > maxCap.toLong()) {
          return ShopPurchaseResult.Rejected(
            kind = ShopRejectionKind.OWNERSHIP_CAP_REACHED,
            reason = "${listing.title} is unique (max $maxCap per account) and already owned.",
          )
        }
        nextHeld[itemId] = sum.toInt()
      }

      ShopItemCategory.CHARACTER_UNLOCK -> {
        unlockedHeroId = listing.unlockCharacterId ?: "hero_slot_06"
        val alreadyUnlocked = snapshot.characters.firstOrNull { it.id == unlockedHeroId }?.isUnlocked == true
        if (alreadyUnlocked) {
          return ShopPurchaseResult.Rejected(
            kind = ShopRejectionKind.ALREADY_OWNED,
            reason = "Character is already unlocked.",
          )
        }
      }

      ShopItemCategory.PROFILE_COSMETIC -> {
        if (listing.id in snapshot.purchasedShopListingIds) {
          return ShopPurchaseResult.Rejected(
            kind = ShopRejectionKind.ALREADY_OWNED,
            reason = "${listing.title} is already owned.",
          )
        }
      }

      ShopItemCategory.FUTURE_OFFER -> {
        return ShopPurchaseResult.Rejected(
          kind = ShopRejectionKind.UNAVAILABLE_FUTURE_OFFER,
          reason = "Future offer cannot be purchased.",
        )
      }
    }

    // Atomic currency deduction
    var nextWallet = snapshot.wallet
    when (listing.currency) {
      ShopCurrency.GOLD_RINGS -> {
        nextWallet = nextWallet.copy(goldRings = (nextWallet.goldRings - listing.cost).coerceAtLeast(0))
      }
      ShopCurrency.CHAOS_SHARDS -> {
        nextWallet = nextWallet.copy(chaosShards = (nextWallet.chaosShards - listing.cost).coerceAtLeast(0))
      }
      ShopCurrency.CHAOS_ESSENCE -> {
        val payColor = listing.priceEssenceColor!!
        val remaining = ((nextEssence[payColor] ?: 0) - listing.cost).coerceAtLeast(0)
        nextEssence[payColor] = remaining
      }
    }

    val nextPurchased = if (listing.isOneTimePurchase) {
      snapshot.purchasedShopListingIds + listing.id
    } else {
      snapshot.purchasedShopListingIds
    }
    val nextTokens = if (normalizedToken != null) {
      (snapshot.processedTransactionTokens + normalizedToken).toList().takeLast(MAX_STORED_TX_TOKENS).toSet()
    } else {
      snapshot.processedTransactionTokens
    }

    val message = when (listing.category) {
      ShopItemCategory.CHARACTER_UNLOCK -> "Unlocked UNIT-06 & added its themed Idle Banner!"
      ShopItemCategory.PHYSICAL_CHAOS_EMERALD -> "Acquired ${listing.title}! Equip in any Hero's single Held Slot."
      ShopItemCategory.HELD_EQUIPMENT -> "Acquired ${listing.title}! Equip it from Progression or Vault."
      ShopItemCategory.CHAOS_ESSENCE -> "Added ${listing.title} to Essence inventory."
      ShopItemCategory.LEVELING_MATERIAL -> "Claimed ${listing.title} into upgrade inventory."
      ShopItemCategory.PROFILE_COSMETIC -> "Unlocked ${listing.title} for Player Profile."
      ShopItemCategory.FUTURE_OFFER -> ""
    }

    return ShopPurchaseResult.Success(
      listing = listing,
      updatedWallet = nextWallet,
      updatedEssenceInventory = nextEssence,
      updatedMaterialInventory = nextMaterials,
      updatedHeldItemInventory = nextHeld,
      unlockedCharacterId = unlockedHeroId,
      updatedPurchasedListingIds = nextPurchased,
      updatedProcessedTokens = nextTokens,
      summaryMessage = message,
    )
  }
}
