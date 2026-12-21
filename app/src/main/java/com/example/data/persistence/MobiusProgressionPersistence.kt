package com.example.data.persistence

import android.content.Context
import android.content.SharedPreferences
import com.example.domain.jewelry.ChaosJewelryAffixInstance
import com.example.domain.jewelry.ChaosJewelryAffixRegistry
import com.example.domain.jewelry.ChaosJewelryGenerator
import com.example.domain.jewelry.ChaosJewelryItem
import com.example.domain.jewelry.ChaosJewelryRarity
import com.example.domain.jewelry.ChaosJewelryType
import com.example.domain.jewelry.ChaosMoveRegistry
import com.example.domain.jewelry.OldKingdomTempleRewardState
import com.example.domain.model.ChaosEmeraldColor
import com.example.domain.model.CharacterAffinityState
import com.example.domain.model.HeldEquipmentItem
import com.example.domain.model.IdleAssignmentState
import com.example.domain.model.IdleProductionCategory
import com.example.domain.model.PersistentMobiusState
import com.example.domain.model.SerializableCharacterProgressionRecord
import com.example.domain.progression.IdleOperationsCatalog
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persistence contract for surviving full app restarts cleanly across ViewModel / Activity recreation.
 */
interface MobiusProgressionPersistence {
  fun loadState(): PersistentMobiusState?
  fun saveState(state: PersistentMobiusState)
  fun clear()
}

/**
 * Ephemeral in-memory persistence adapter preserving clean default behavior in isolated unit tests.
 */
class NoOpMobiusPersistence : MobiusProgressionPersistence {
  override fun loadState(): PersistentMobiusState? = null
  override fun saveState(state: PersistentMobiusState) = Unit
  override fun clear() = Unit
}

/**
 * In-memory persistence double supporting deterministic multi-session restart tests without Android SharedPreferences.
 */
class InMemoryMobiusPersistence(
  initialState: PersistentMobiusState? = null,
) : MobiusProgressionPersistence {
  private var stored: PersistentMobiusState? = initialState

  override fun loadState(): PersistentMobiusState? = stored
  override fun saveState(state: PersistentMobiusState) {
    stored = state
  }

  override fun clear() {
    stored = null
  }
}

/**
 * Android SharedPreferences-backed JSON store persisting:
 * - Gold Rings & Chaos Shards
 * - Seven Chaos Emerald Essence balances independently
 * - Character affinities (confirmed & pending)
 * - Held item inventory & single-slot equipment assignments per character
 * - Duplicate-grant & mission-claim protection sets
 * - Character levels, move levels, passives, and campaign stage unlocks
 */
class SharedPreferencesMobiusPersistence(
  context: Context,
  prefsName: String = DEFAULT_PREFS_NAME,
) : MobiusProgressionPersistence {

  private val prefs: SharedPreferences =
    context.applicationContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE)

  override fun loadState(): PersistentMobiusState? {
    val raw = prefs.getString(KEY_SNAPSHOT_JSON, null) ?: return null
    return MobiusPersistenceCodec.decodeOrNull(raw)
  }

  override fun saveState(state: PersistentMobiusState) {
    prefs.edit()
      .putString(KEY_SNAPSHOT_JSON, MobiusPersistenceCodec.encode(state))
      .apply()
  }

  override fun clear() {
    prefs.edit().remove(KEY_SNAPSHOT_JSON).apply()
  }

  companion object {
    const val DEFAULT_PREFS_NAME = "mobius_heroes_progression_store"
    private const val KEY_SNAPSHOT_JSON = "persistent_mobius_state_json"
  }
}

/**
 * Pure JSON codec + integrity validator that safely recovers from unknown/corrupted item IDs,
 * negative counts, or conflicting multi-character assignments when an item quantity is exceeded.
 */
object MobiusPersistenceCodec {

  fun encode(state: PersistentMobiusState): String {
    val root = JSONObject()
    root.put("version", state.version)
    root.put("goldRings", state.goldRings.coerceAtLeast(0))
    root.put("chaosShards", state.chaosShards.coerceAtLeast(0))
    root.put("favoriteCharacterId", state.favoriteCharacterId)

    val essenceObj = JSONObject()
    ChaosEmeraldColor.entries.forEach { color ->
      essenceObj.put(color.essenceId, (state.essenceInventory[color] ?: 0).coerceAtLeast(0))
    }
    root.put("essenceInventory", essenceObj)

    val matObj = JSONObject()
    state.materialInventory.forEach { (k, v) -> matObj.put(k, v.coerceAtLeast(0)) }
    root.put("materialInventory", matObj)

    val heldObj = JSONObject()
    state.heldItemInventory.forEach { (k, v) -> heldObj.put(k, v.coerceAtLeast(0)) }
    root.put("heldItemInventory", heldObj)

    val equippedObj = JSONObject()
    state.equippedItemByCharacter.forEach { (charId, itemId) -> equippedObj.put(charId, itemId) }
    root.put("equippedItemByCharacter", equippedObj)

    val affinityObj = JSONObject()
    state.characterAffinities.forEach { (charId, affinity) ->
      val aObj = JSONObject().apply {
        put("preferredColor", affinity.preferredEssenceColor?.name ?: JSONObject.NULL)
        put("isPending", affinity.isPending)
        put("statusLabel", affinity.statusLabel)
        put("affinitySummary", affinity.affinitySummary)
      }
      affinityObj.put(charId, aObj)
    }
    root.put("characterAffinities", affinityObj)

    root.put("acquiredGrantIds", JSONArray(state.acquiredGrantIds.toList()))
    root.put("claimedMissionRewardIds", JSONArray(state.claimedMissionRewardIds.toList()))
    root.put("purchasedShopListingIds", JSONArray(state.purchasedShopListingIds.toList()))
    root.put("unlockedCharacterIds", JSONArray(state.unlockedCharacterIds.toList()))
    root.put("completedLevelIds", JSONArray(state.completedLevelIds.toList()))
    root.put("unlockedLevelIds", JSONArray(state.unlockedLevelIds.toList()))
    root.put("completedZoneIds", JSONArray(state.completedZoneIds.toList()))
    root.put("deployedCharacterIds", JSONArray(state.deployedCharacterIds))

    val charsArray = JSONArray()
    state.progressionCharacters.forEach { rec ->
      val recObj = JSONObject().apply {
        put("characterId", rec.characterId)
        put("level", rec.level)
        put("currentPoints", rec.currentPoints)
        put("postBattleRemainingSeconds", rec.postBattleRemainingSeconds)
        put("postBattleTotalSeconds", rec.postBattleTotalSeconds)
        put("moveUpgradeLevels", JSONObject(rec.moveUpgradeLevels))
        put("selectedPassiveIds", JSONObject(rec.selectedPassiveIds))
      }
      charsArray.put(recObj)
    }
    root.put("progressionCharacters", charsArray)

    val idleArray = JSONArray()
    state.idleAssignments.values.forEach { assignment ->
      val aObj = JSONObject().apply {
        put("characterId", assignment.characterId)
        put("regionId", assignment.regionId ?: JSONObject.NULL)
        put("environmentId", assignment.environmentId)
        put("category", assignment.category.name)
        put("assignedEssenceColor", assignment.assignedEssenceColor.name)
        put("assignmentDurationMillis", assignment.assignmentDurationMillis)
        put("maxAccumulationMillis", assignment.maxAccumulationMillis)
        put("startedAtMillis", assignment.startedAtMillis)
        put("lastCollectedAtMillis", assignment.lastCollectedAtMillis)
        put("accumulatedCarryRings", assignment.accumulatedCarryRings.coerceAtLeast(0))
        put("accumulatedCarryShards", assignment.accumulatedCarryShards.coerceAtLeast(0))
        put("accumulatedCarryEssence", assignment.accumulatedCarryEssence.coerceAtLeast(0))
        put("collectionNonce", assignment.collectionNonce.coerceAtLeast(0L))
        put("lastClaimToken", assignment.lastClaimToken ?: JSONObject.NULL)
      }
      idleArray.put(aObj)
    }
    root.put("idleAssignments", idleArray)
    root.put("processedIdleClaimTokens", JSONArray(state.processedIdleClaimTokens.toList()))
    root.put("idleLastSavedEpochMillis", state.idleLastSavedEpochMillis.coerceAtLeast(0L))
    root.put("processedShopTransactionTokens", JSONArray(state.processedShopTransactionTokens.toList()))
    root.put("completedAreaIds", JSONArray(state.completedAreaIds.toList()))
    root.put("unlockedSubZoneIds", JSONArray(state.unlockedSubZoneIds.toList()))
    root.put("completedSubZoneIds", JSONArray(state.completedSubZoneIds.toList()))

    val jewelryArray = JSONArray()
    state.chaosJewelryInventory.filterNot { it.isEnemyOnly }.forEach { item ->
      val jObj = JSONObject().apply {
        put("id", item.id)
        put("type", item.type.name)
        put("name", item.name)
        put("rarity", item.rarity.name)
        put("emeraldAlignment", item.emeraldAlignment.name)
        put("chaosMoveId", item.chaosMoveId)
        put("level", item.level.coerceIn(ChaosJewelryItem.MIN_LEVEL, ChaosJewelryItem.MAX_LEVEL))
        put("maxLevel", item.maxLevel)
        put("affix1Id", item.affix1.affixId)
        put("affix1UnlockLevel", item.affix1.unlockLevel)
        put("affix2Id", item.affix2.affixId)
        put("affix2UnlockLevel", item.affix2.unlockLevel)
        put("acquisitionSource", item.acquisitionSource)
        put("createdEpochMillis", item.createdEpochMillis.coerceAtLeast(0L))
        put("rerollCount", item.rerollCount.coerceAtLeast(0))
      }
      jewelryArray.put(jObj)
    }
    root.put("chaosJewelryInventory", jewelryArray)

    val okState = state.oldKingdomRewardState
    val okObj = JSONObject().apply {
      put("isFirstClearClaimed", okState.isFirstClearClaimed)
      put("firstClearClaimedEpochMillis", okState.firstClearClaimedEpochMillis.coerceAtLeast(0L))
      put("firstClearRewardItemId", okState.firstClearRewardItemId ?: JSONObject.NULL)
      put("rewardClaimTransactionId", okState.rewardClaimTransactionId ?: JSONObject.NULL)
    }
    root.put("oldKingdomRewardState", okObj)
    return root.toString()
  }

  fun decodeOrNull(rawJson: String): PersistentMobiusState? {
    return try {
      val root = JSONObject(rawJson)
      val essenceObj = root.optJSONObject("essenceInventory")
      val essenceMap = ChaosEmeraldColor.entries.associateWith { color ->
        val byEssenceId = essenceObj?.optInt(color.essenceId, -1) ?: -1
        if (byEssenceId >= 0) byEssenceId else (essenceObj?.optInt(color.name, 0) ?: 0).coerceAtLeast(0)
      }

      val matObj = root.optJSONObject("materialInventory")
      val materialMap = buildMap {
        matObj?.keys()?.forEachRemaining { key ->
          put(key, matObj.optInt(key, 0).coerceAtLeast(0))
        }
      }

      val heldObj = root.optJSONObject("heldItemInventory")
      val heldMap = buildMap {
        heldObj?.keys()?.forEachRemaining { key ->
          val qty = heldObj.optInt(key, 0).coerceAtLeast(0)
          if (qty > 0) put(key, qty)
        }
      }

      val equippedObj = root.optJSONObject("equippedItemByCharacter")
      val equippedMap = buildMap {
        equippedObj?.keys()?.forEachRemaining { charId ->
          val itemId = equippedObj.optString(charId, "")
          if (itemId.isNotBlank()) put(charId, itemId)
        }
      }

      val affinityObj = root.optJSONObject("characterAffinities")
      val affinityMap = buildMap {
        affinityObj?.keys()?.forEachRemaining { charId ->
          val aObj = affinityObj.optJSONObject(charId) ?: return@forEachRemaining
          val rawColor = aObj.optString("preferredColor", "")
          val color = ChaosEmeraldColor.entries.firstOrNull { it.name == rawColor }
          val pending = aObj.optBoolean("isPending", color == null)
          put(
            charId,
            CharacterAffinityState(
              preferredEssenceColor = if (pending) null else color,
              isPending = pending || color == null,
              statusLabel = aObj.optString("statusLabel", if (color != null && !pending) "Preferred: ${color.colorName}" else "Affinity Pending"),
              affinitySummary = aObj.optString("affinitySummary", ""),
            ),
          )
        }
      }

      fun readStringSet(key: String): Set<String> {
        val arr = root.optJSONArray(key) ?: return emptySet()
        return buildSet {
          for (i in 0 until arr.length()) {
            val s = arr.optString(i, "")
            if (s.isNotBlank()) add(s)
          }
        }
      }

      val deployedArr = root.optJSONArray("deployedCharacterIds")
      val deployed = buildList {
        if (deployedArr != null) {
          for (i in 0 until deployedArr.length()) {
            val s = deployedArr.optString(i, "")
            if (s.isNotBlank()) add(s)
          }
        }
      }

      val charsArr = root.optJSONArray("progressionCharacters")
      val charRecords = buildList {
        if (charsArr != null) {
          for (i in 0 until charsArr.length()) {
            val obj = charsArr.optJSONObject(i) ?: continue
            val moveLevelsObj = obj.optJSONObject("moveUpgradeLevels")
            val moveLevels = buildMap {
              moveLevelsObj?.keys()?.forEachRemaining { slot ->
                put(slot, moveLevelsObj.optInt(slot, 1).coerceAtLeast(1))
              }
            }
            val passivesObj = obj.optJSONObject("selectedPassiveIds")
            val passives = buildMap {
              passivesObj?.keys()?.forEachRemaining { slot ->
                val pid = passivesObj.optString(slot, "")
                if (pid.isNotBlank()) put(slot, pid)
              }
            }
            val charId = obj.optString("characterId", "")
            if (charId.isNotBlank()) {
              add(
                SerializableCharacterProgressionRecord(
                  characterId = charId,
                  level = obj.optInt("level", 1).coerceAtLeast(1),
                  moveUpgradeLevels = moveLevels,
                  selectedPassiveIds = passives,
                  currentPoints = obj.optInt("currentPoints", 0).coerceAtLeast(0),
                  postBattleRemainingSeconds = obj.optInt("postBattleRemainingSeconds", 0).coerceAtLeast(0),
                  postBattleTotalSeconds = obj.optInt("postBattleTotalSeconds", 0).coerceAtLeast(0),
                ),
              )
            }
          }
        }
      }

      val idleArr = root.optJSONArray("idleAssignments")
      val idleMap = buildMap {
        if (idleArr != null) {
          for (i in 0 until idleArr.length()) {
            val obj = idleArr.optJSONObject(i) ?: continue
            val charId = obj.optString("characterId", "")
            if (charId.isBlank()) continue
            val rawRegionId = if (obj.isNull("regionId")) null else obj.optString("regionId", "").takeIf { it.isNotBlank() }
            val categoryName = obj.optString("category", IdleProductionCategory.BALANCED_PATROL.name)
            val category = IdleProductionCategory.entries.firstOrNull { it.name == categoryName }
              ?: IdleProductionCategory.BALANCED_PATROL
            val colorName = obj.optString("assignedEssenceColor", ChaosEmeraldColor.GREEN.name)
            val color = ChaosEmeraldColor.entries.firstOrNull { it.name == colorName }
              ?: ChaosEmeraldColor.GREEN
            val rawToken = if (obj.isNull("lastClaimToken")) null else obj.optString("lastClaimToken", "").takeIf { it.isNotBlank() }
            put(
              charId,
              IdleAssignmentState(
                characterId = charId,
                regionId = rawRegionId,
                environmentId = obj.optString("environmentId", "env_coast").ifBlank { "env_coast" },
                category = category,
                assignedEssenceColor = color,
                assignmentDurationMillis = obj.optLong("assignmentDurationMillis", 4L * 3_600_000L).coerceAtLeast(60_000L),
                maxAccumulationMillis = obj.optLong("maxAccumulationMillis", IdleOperationsCatalog.balanceConfig.maxAccumulationWindowMillis)
                  .coerceIn(60_000L, IdleOperationsCatalog.balanceConfig.maxAccumulationWindowMillis),
                startedAtMillis = obj.optLong("startedAtMillis", 0L).coerceAtLeast(0L),
                lastCollectedAtMillis = obj.optLong("lastCollectedAtMillis", 0L).coerceAtLeast(0L),
                accumulatedCarryRings = obj.optInt("accumulatedCarryRings", 0).coerceAtLeast(0),
                accumulatedCarryShards = obj.optInt("accumulatedCarryShards", 0).coerceAtLeast(0),
                accumulatedCarryEssence = obj.optInt("accumulatedCarryEssence", 0).coerceAtLeast(0),
                collectionNonce = obj.optLong("collectionNonce", 0L).coerceAtLeast(0L),
                lastClaimToken = rawToken,
              ),
            )
          }
        }
      }

      val jewelryArr = root.optJSONArray("chaosJewelryInventory")
      val seenJewelryIds = mutableSetOf<String>()
      val decodedJewelry = buildList {
        if (jewelryArr != null) {
          for (i in 0 until jewelryArr.length()) {
            val obj = jewelryArr.optJSONObject(i) ?: continue
            val id = obj.optString("id", "")
            if (id.isBlank() || !seenJewelryIds.add(id)) continue
            val type = ChaosJewelryType.entries.firstOrNull { it.name == obj.optString("type", "") } ?: continue
            val rarity = ChaosJewelryRarity.entries.firstOrNull { it.name == obj.optString("rarity", "") } ?: continue
            val alignment = ChaosEmeraldColor.entries.firstOrNull { it.name == obj.optString("emeraldAlignment", "") } ?: continue
            val moveId = obj.optString("chaosMoveId", "")
            if (ChaosMoveRegistry.findById(moveId) == null) continue
            val affix1Id = obj.optString("affix1Id", "")
            val affix2Id = obj.optString("affix2Id", "")
            if (affix1Id == affix2Id) continue
            if (ChaosJewelryAffixRegistry.findById(affix1Id) == null || ChaosJewelryAffixRegistry.findById(affix2Id) == null) continue
            val unlock1 = obj.optInt("affix1UnlockLevel", ChaosJewelryAffixInstance.AFFIX_1_MIN_UNLOCK_LEVEL)
            val unlock2 = obj.optInt("affix2UnlockLevel", ChaosJewelryAffixInstance.AFFIX_2_MIN_UNLOCK_LEVEL)
            if (unlock1 !in ChaosJewelryAffixInstance.AFFIX_1_MIN_UNLOCK_LEVEL..ChaosJewelryAffixInstance.AFFIX_1_MAX_UNLOCK_LEVEL) continue
            if (unlock2 !in ChaosJewelryAffixInstance.AFFIX_2_MIN_UNLOCK_LEVEL..ChaosJewelryAffixInstance.AFFIX_2_MAX_UNLOCK_LEVEL) continue
            val level = obj.optInt("level", ChaosJewelryItem.MIN_LEVEL)
              .coerceIn(ChaosJewelryItem.MIN_LEVEL, ChaosJewelryItem.MAX_LEVEL)
            val itemName = obj.optString("name", "").ifBlank { "${rarity.displayName} ${alignment.colorName} ${type.displayName}" }
            val candidate = ChaosJewelryItem(
              id = id,
              type = type,
              name = itemName,
              rarity = rarity,
              emeraldAlignment = alignment,
              chaosMoveId = moveId,
              level = level,
              maxLevel = ChaosJewelryItem.MAX_LEVEL,
              affix1 = ChaosJewelryAffixInstance(slotIndex = 1, affixId = affix1Id, unlockLevel = unlock1),
              affix2 = ChaosJewelryAffixInstance(slotIndex = 2, affixId = affix2Id, unlockLevel = unlock2),
              acquisitionSource = obj.optString("acquisitionSource", "Chaos Discovery").ifBlank { "Chaos Discovery" },
              createdEpochMillis = obj.optLong("createdEpochMillis", 0L).coerceAtLeast(0L),
              isEnemyOnly = false,
              rerollCount = obj.optInt("rerollCount", 0).coerceAtLeast(0),
            )
            if (ChaosJewelryGenerator.validateItem(candidate).isEmpty()) {
              add(candidate)
            }
          }
        }
      }

      val okObj = root.optJSONObject("oldKingdomRewardState")
      val decodedOldKingdom = if (okObj != null) {
        val rewardId = if (okObj.isNull("firstClearRewardItemId")) null else okObj.optString("firstClearRewardItemId", "").takeIf { it.isNotBlank() }
        val txId = if (okObj.isNull("rewardClaimTransactionId")) null else okObj.optString("rewardClaimTransactionId", "").takeIf { it.isNotBlank() }
        OldKingdomTempleRewardState(
          isFirstClearClaimed = okObj.optBoolean("isFirstClearClaimed", false),
          firstClearClaimedEpochMillis = okObj.optLong("firstClearClaimedEpochMillis", 0L).coerceAtLeast(0L),
          firstClearRewardItemId = rewardId,
          rewardClaimTransactionId = txId,
        )
      } else {
        OldKingdomTempleRewardState()
      }

      PersistentMobiusState(
        version = root.optInt("version", PersistentMobiusState.CURRENT_SCHEMA_VERSION).coerceAtLeast(1),
        goldRings = root.optLong("goldRings", 0L).coerceIn(0L, 999_999_999L).toInt(),
        chaosShards = root.optLong("chaosShards", 0L).coerceIn(0L, 999_999_999L).toInt(),
        essenceInventory = essenceMap,
        materialInventory = materialMap,
        heldItemInventory = heldMap,
        equippedItemByCharacter = equippedMap,
        characterAffinities = affinityMap,
        acquiredGrantIds = readStringSet("acquiredGrantIds"),
        claimedMissionRewardIds = readStringSet("claimedMissionRewardIds"),
        purchasedShopListingIds = readStringSet("purchasedShopListingIds"),
        unlockedCharacterIds = readStringSet("unlockedCharacterIds"),
        completedLevelIds = readStringSet("completedLevelIds"),
        unlockedLevelIds = readStringSet("unlockedLevelIds"),
        completedZoneIds = readStringSet("completedZoneIds"),
        deployedCharacterIds = deployed,
        favoriteCharacterId = root.optString("favoriteCharacterId", ""),
        progressionCharacters = charRecords,
        idleAssignments = idleMap,
        processedIdleClaimTokens = readStringSet("processedIdleClaimTokens"),
        idleLastSavedEpochMillis = root.optLong("idleLastSavedEpochMillis", 0L).coerceAtLeast(0L),
        processedShopTransactionTokens = readStringSet("processedShopTransactionTokens"),
        completedAreaIds = readStringSet("completedAreaIds"),
        unlockedSubZoneIds = readStringSet("unlockedSubZoneIds"),
        completedSubZoneIds = readStringSet("completedSubZoneIds"),
        chaosJewelryInventory = decodedJewelry,
        oldKingdomRewardState = decodedOldKingdom,
      )
    } catch (_: Throwable) {
      null
    }
  }

  /**
   * Validates persisted inventory & equipment mappings against the authoritative catalog AND
   * player-owned individual [ChaosJewelryItem] instances so stale/unknown item IDs, unowned equips,
   * or duplicate single-instance assignments recover cleanly.
   */
  fun sanitizeEquipmentAssignments(
    rawHeldInventory: Map<String, Int>,
    rawEquippedByCharacter: Map<String, String>,
    catalogById: Map<String, HeldEquipmentItem>,
    validCharacterIds: Set<String>,
    ownedJewelry: List<ChaosJewelryItem> = emptyList(),
  ): Pair<Map<String, Int>, Map<String, String>> {
    val jewelryById = ownedJewelry.filterNot { it.isEnemyOnly }.associateBy { it.id }

    val sanitizedHeld = rawHeldInventory.mapNotNull { (itemId, qty) ->
      val item = catalogById[itemId]
      if (item != null && !item.isConsumable && qty > 0) {
        val cappedQty = if (ChaosEmeraldColor.fromEmeraldItemId(itemId) != null) qty.coerceAtMost(1) else qty
        itemId to cappedQty
      } else {
        null
      }
    }.toMap()

    val usageCounts = mutableMapOf<String, Int>()
    val sanitizedEquipped = linkedMapOf<String, String>()
    rawEquippedByCharacter.forEach { (charId, itemId) ->
      if (charId !in validCharacterIds) return@forEach
      val ownedJewelryItem = jewelryById[itemId]
      if (ownedJewelryItem != null) {
        val usedQty = usageCounts[itemId] ?: 0
        if (usedQty < 1) {
          sanitizedEquipped[charId] = itemId
          usageCounts[itemId] = 1
        }
        return@forEach
      }
      val item = catalogById[itemId] ?: return@forEach
      if (item.isConsumable) return@forEach
      val ownedQty = sanitizedHeld[itemId] ?: 0
      val usedQty = usageCounts[itemId] ?: 0
      if (usedQty < ownedQty) {
        sanitizedEquipped[charId] = itemId
        usageCounts[itemId] = usedQty + 1
      }
    }
    return sanitizedHeld to sanitizedEquipped
  }

  /**
   * Validates persisted idle assignments against unlocked characters & approved operation regions,
   * recovering safely from unknown/placeholder regions, locked characters, or anomalous future timestamps.
   */
  fun sanitizeIdleAssignments(
    rawAssignments: Map<String, IdleAssignmentState>,
    unlockedCharacterIds: Set<String>,
    nowMillis: Long,
  ): Map<String, IdleAssignmentState> {
    val safeNow = nowMillis.coerceAtLeast(1L)
    val balance = IdleOperationsCatalog.balanceConfig
    return buildMap {
      rawAssignments.forEach { (charId, raw) ->
        if (charId !in unlockedCharacterIds) return@forEach
        val validRegion = raw.regionId?.takeIf { IdleOperationsCatalog.isApprovedOperationRegion(it) }
          ?.let { IdleOperationsCatalog.findRegion(it) }
        val resolvedEssence = if (validRegion != null && !validRegion.supportsEssenceColor(raw.assignedEssenceColor)) {
          validRegion.primaryEssenceColor
        } else {
          raw.assignedEssenceColor
        }
        val safeLastCollected = when {
          raw.lastCollectedAtMillis <= 0L -> safeNow
          raw.lastCollectedAtMillis > safeNow -> raw.lastCollectedAtMillis // preserved so clock rollback detection clamps elapsed to 0 cleanly
          else -> raw.lastCollectedAtMillis
        }
        put(
          charId,
          raw.copy(
            characterId = charId,
            regionId = validRegion?.id,
            environmentId = validRegion?.linkedEnvironmentId ?: raw.environmentId.ifBlank { "env_coast" },
            assignedEssenceColor = resolvedEssence,
            maxAccumulationMillis = raw.maxAccumulationMillis.coerceIn(60_000L, balance.maxAccumulationWindowMillis),
            startedAtMillis = raw.startedAtMillis.coerceAtLeast(1L),
            lastCollectedAtMillis = safeLastCollected,
            accumulatedCarryRings = raw.accumulatedCarryRings.coerceIn(0, balance.maxSingleClaimRings),
            accumulatedCarryShards = raw.accumulatedCarryShards.coerceIn(0, balance.maxSingleClaimShards),
            accumulatedCarryEssence = raw.accumulatedCarryEssence.coerceIn(0, balance.maxSingleClaimEssence),
            collectionNonce = raw.collectionNonce.coerceAtLeast(0L),
          ),
        )
      }
    }
  }
}
