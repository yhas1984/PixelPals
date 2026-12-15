package com.pixelpals.app.data.backup

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.database.CompanionJournalEntity
import com.pixelpals.app.database.DailyTaskStateEntity
import com.pixelpals.app.database.PetBondEntity
import com.pixelpals.app.database.PetStatusEntity
import com.pixelpals.app.database.TreasureCollectionStateEntity
import com.pixelpals.app.database.TreasureItem
import com.pixelpals.app.feature.treasure.TreasureCatalog
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/** Totals persisted by PetProgress; restored alongside the data, not the wallet. */
data class PetProgressBackup(
    val happinessPoints: Int,
    val totalActiveMinutes: Int,
    val totalInteractions: Int,
    val rareEventsWitnessed: Int,
)

data class EquippedCosmeticBackup(
    val petId: String,
    val cosmeticId: String,
)

/**
 * Versioned local progress snapshot (format v2).
 *
 * Only earned, non-purchasable progress belongs here. Coins (the wallet bond),
 * Play entitlements and coin-bought product entitlements stay on the device
 * and are never read from (or written by) a backup file. The checksum detects
 * accidental corruption; it is not an authentication mechanism.
 */
data class ProgressBackup(
    val exportedAt: Long,
    val selectedPet: String,
    val homes: List<CompanionHomeEntity>,
    val journal: List<CompanionJournalEntity>,
    val bonds: List<PetBondEntity>,
    val statuses: List<PetStatusEntity>,
    val dailyTasks: List<DailyTaskStateEntity>,
    val treasures: List<TreasureItem>,
    val treasureCollection: TreasureCollectionStateEntity = TreasureCollectionStateEntity(),
    val petProgress: PetProgressBackup? = null,
    val userName: String? = null,
    val equippedCosmetics: List<EquippedCosmeticBackup>? = null,
) {
    val adoptedPets: Int get() = homes.count { it.adoptedAt > 0 }

    companion object {
        const val WALLET_ID: String = "wallet"
    }
}

object ProgressBackupCodec {
    const val FORMAT: String = "pixelpals-progress"
    const val VERSION: Int = 2
    private const val LEGACY_VERSION: Int = 1
    private const val MAX_ROWS: Int = 5_000
    private const val MAX_TEXT: Int = 500

    fun encode(backup: ProgressBackup): String {
        val payload = JSONObject()
            .put("format", FORMAT)
            .put("version", VERSION)
            .put("exportedAt", backup.exportedAt)
            .put("selectedPet", backup.selectedPet)
            .put("homes", JSONArray(backup.homes.map { it.toJson() }))
            .put("journal", JSONArray(backup.journal.map { it.toJson() }))
            .put("bonds", JSONArray(backup.bonds
                .filter { it.petId != ProgressBackup.WALLET_ID }
                .map { it.copy(softCurrency = 0).toJson() }))
            .put("statuses", JSONArray(backup.statuses.map { it.toJson() }))
            .put("dailyTasks", JSONArray(backup.dailyTasks.map { it.toJson() }))
            .put("treasures", JSONArray(backup.treasures.map { it.toJson() }))
            .put("treasureCollection", backup.treasureCollection.toJson())
            .put("petProgress", (backup.petProgress ?: PetProgressBackup(0, 0, 0, 0)).toJson())
            .put("userName", backup.userName.orEmpty())
            .put("equippedCosmetics", JSONArray(backup.equippedCosmetics.orEmpty().map { it.toJson() }))
        val body = payload.toString()
        return JSONObject().put("checksum", sha256(body)).put("payload", payload).toString()
    }

    /** Returns null for anything that is not a valid, intact, supported backup. */
    fun decode(text: String): ProgressBackup? = runCatching {
        val root = JSONObject(text)
        val payload = root.getJSONObject("payload")
        require(root.getString("checksum") == sha256(payload.toString())) { "checksum" }
        require(payload.getString("format") == FORMAT) { "format" }
        val version = payload.getInt("version")
        require(version == LEGACY_VERSION || version == VERSION) { "version" }
        val legacy = version == LEGACY_VERSION
        val selectedPet = payload.getString("selectedPet")
        require(PetType.entries.any { it.name == selectedPet }) { "selectedPet" }
        val treasures = payload.rows("treasures") { treasureFrom(it) }
        require(treasures.map { it.emoji }.toSet().size == treasures.size) { "treasures" }
        // v1 backups could contain the wallet bond and per-pet legacy currency.
        // The currency is discarded and the wallet row is never part of v2.
        val bonds = if (legacy) {
            payload.rows("bonds") { bondFrom(it, allowWallet = true) }
                .filter { it.petId != ProgressBackup.WALLET_ID }
        } else {
            payload.rows("bonds") { bondFrom(it, allowWallet = false) }
        }
        val equippedCosmetics = if (legacy) {
            null
        } else {
            payload.rows("equippedCosmetics") { equippedFrom(it) }.also { rows ->
                require(rows.map { it.petId }.toSet().size == rows.size) { "equippedCosmetics" }
            }
        }
        ProgressBackup(
            exportedAt = payload.getLong("exportedAt").also { require(it > 0) },
            selectedPet = selectedPet,
            homes = payload.rows("homes") { homeFrom(it) },
            journal = payload.rows("journal") { journalFrom(it) },
            bonds = bonds,
            statuses = payload.rows("statuses") { statusFrom(it) },
            dailyTasks = payload.rows("dailyTasks") { dailyFrom(it) },
            treasures = treasures,
            treasureCollection = if (legacy) TreasureCollectionStateEntity()
            else treasureStateFrom(payload.getJSONObject("treasureCollection")),
            petProgress = if (legacy) null
            else petProgressFrom(payload.getJSONObject("petProgress")),
            userName = if (legacy) null else payload.text("userName"),
            equippedCosmetics = equippedCosmetics,
        )
    }.getOrNull()

    private fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun <T> JSONObject.rows(key: String, map: (JSONObject) -> T): List<T> {
        val array = getJSONArray(key)
        require(array.length() <= MAX_ROWS) { key }
        return List(array.length()) { map(array.getJSONObject(it)) }
    }

    private fun JSONObject.text(key: String): String =
        getString(key).also { require(it.length <= MAX_TEXT) { key } }

    private fun JSONObject.petId(key: String = "petId", allowWallet: Boolean = false): String =
        text(key).also { id ->
            require(
                (allowWallet && id == ProgressBackup.WALLET_ID) ||
                    PetType.entries.any { it.name.lowercase() == id }
            ) { key }
        }

    private fun JSONObject.nonNegative(key: String): Int =
        getInt(key).also { require(it >= 0) { key } }

    private fun JSONObject.timestamp(key: String): Long =
        getLong(key).also { require(it >= 0) { key } }

    private fun CompanionHomeEntity.toJson() = JSONObject()
        .put("petId", petId).put("nickname", nickname).put("environment", environment)
        .put("adoptedAt", adoptedAt).put("feedCount", feedCount).put("playCount", playCount)
        .put("touchCount", touchCount).put("lastLearnedAt", lastLearnedAt)
        .put("favoriteObject", favoriteObject).put("desktopObject", desktopObject)
        .put("selectedTreasureId", selectedTreasureId ?: JSONObject.NULL)

    private fun homeFrom(o: JSONObject) = CompanionHomeEntity(
        petId = o.petId(), nickname = o.text("nickname"), environment = o.text("environment"),
        adoptedAt = o.timestamp("adoptedAt"), feedCount = o.nonNegative("feedCount"),
        playCount = o.nonNegative("playCount"), touchCount = o.nonNegative("touchCount"),
        lastLearnedAt = o.timestamp("lastLearnedAt"), favoriteObject = o.text("favoriteObject"),
        desktopObject = o.text("desktopObject"),
        selectedTreasureId = if (o.isNull("selectedTreasureId")) null else o.text("selectedTreasureId"),
    )

    private fun CompanionJournalEntity.toJson() = JSONObject()
        .put("id", id).put("petId", petId).put("kind", kind).put("detail", detail)
        .put("occurredAt", occurredAt)

    private fun journalFrom(o: JSONObject) = CompanionJournalEntity(
        id = o.text("id"), petId = o.petId(), kind = o.text("kind"), detail = o.text("detail"),
        occurredAt = o.timestamp("occurredAt"),
    )

    private fun PetBondEntity.toJson() = JSONObject()
        .put("petId", petId).put("bondPoints", bondPoints).put("careStreakDays", careStreakDays)
        .put("softCurrency", 0).put("memoriesUnlocked", memoriesUnlocked)
        .put("firstSeenAt", firstSeenAt).put("lastCheckInDay", lastCheckInDay)
        .put("lastDailyCompletionDay", lastDailyCompletionDay)
        .put("lastTreasureInteractionMilestone", lastTreasureInteractionMilestone)
        .put("lastTreasureActiveMilestone", lastTreasureActiveMilestone)
        .put("activeMinutes", activeMinutes).put("illnessRecoveries", illnessRecoveries)
        .put("lastTreasureGiftDay", lastTreasureGiftDay).put("treasuresGifted", treasuresGifted)
        .put("favoriteTreasuresGifted", favoriteTreasuresGifted)

    private fun bondFrom(o: JSONObject, allowWallet: Boolean): PetBondEntity {
        // Currency never travels: coins stay in the on-device wallet.
        o.nonNegative("softCurrency")
        return PetBondEntity(
            petId = o.petId(allowWallet = allowWallet),
            bondPoints = o.nonNegative("bondPoints"),
            careStreakDays = o.nonNegative("careStreakDays"),
            softCurrency = 0,
            memoriesUnlocked = o.nonNegative("memoriesUnlocked"),
            firstSeenAt = o.timestamp("firstSeenAt"),
            lastCheckInDay = o.text("lastCheckInDay"),
            lastDailyCompletionDay = o.text("lastDailyCompletionDay"),
            lastTreasureInteractionMilestone = o.nonNegative("lastTreasureInteractionMilestone"),
            lastTreasureActiveMilestone = o.nonNegative("lastTreasureActiveMilestone"),
            activeMinutes = o.nonNegative("activeMinutes"),
            illnessRecoveries = o.nonNegative("illnessRecoveries"),
            lastTreasureGiftDay = o.text("lastTreasureGiftDay"),
            treasuresGifted = o.nonNegative("treasuresGifted"),
            favoriteTreasuresGifted = o.nonNegative("favoriteTreasuresGifted"),
        )
    }

    private fun PetStatusEntity.toJson() = JSONObject()
        .put("petId", petId).put("health", health).put("energy", energy).put("satiety", satiety)
        .put("hygiene", hygiene).put("mood", mood).put("lastUpdatedAt", lastUpdatedAt)
        .put("lastInteractionAt", lastInteractionAt).put("condition", condition)
        .put("conditionStartedAt", conditionStartedAt).put("criticalNeedsStartedAt", criticalNeedsStartedAt)
        .put("recoveryProgress", recoveryProgress).put("lastCareAt", lastCareAt)
        .put("lastMedicineAt", lastMedicineAt)

    private fun statusFrom(o: JSONObject): PetStatusEntity {
        fun stat(key: String) = o.getInt(key).also { require(it in 0..100) { key } }
        return PetStatusEntity(
            petId = o.petId(), health = stat("health"), energy = stat("energy"),
            satiety = stat("satiety"), hygiene = stat("hygiene"), mood = o.text("mood"),
            lastUpdatedAt = o.timestamp("lastUpdatedAt"),
            lastInteractionAt = o.timestamp("lastInteractionAt"),
            condition = o.text("condition"),
            conditionStartedAt = o.timestamp("conditionStartedAt"),
            criticalNeedsStartedAt = o.timestamp("criticalNeedsStartedAt"),
            recoveryProgress = o.nonNegative("recoveryProgress"),
            lastCareAt = o.timestamp("lastCareAt"),
            lastMedicineAt = o.timestamp("lastMedicineAt"),
        )
    }

    private fun DailyTaskStateEntity.toJson() = JSONObject()
        .put("id", id).put("petId", petId).put("taskId", taskId).put("dayKey", dayKey)
        .put("completedAt", completedAt).put("rewardCoins", rewardCoins)

    private fun dailyFrom(o: JSONObject) = DailyTaskStateEntity(
        o.text("id"), o.petId(), o.text("taskId"), o.text("dayKey"),
        o.timestamp("completedAt"), o.nonNegative("rewardCoins"),
    )

    private fun TreasureItem.toJson() = JSONObject()
        .put("emoji", emoji).put("count", count).put("firstFoundAt", firstFoundAt)
        .put("lastFoundAt", lastFoundAt).put("totalFound", totalFound)

    private fun treasureFrom(o: JSONObject): TreasureItem {
        val emoji: String = o.text("emoji")
        require(TreasureCatalog.getByEmoji(emoji) != null) { "treasure" }
        val count = o.nonNegative("count")
        val totalFound = o.nonNegative("totalFound")
        require(count <= totalFound) { "treasure" }
        return TreasureItem(
            emoji,
            count,
            o.timestamp("firstFoundAt"),
            o.timestamp("lastFoundAt"),
            totalFound,
        )
    }

    private fun TreasureCollectionStateEntity.toJson() = JSONObject()
        .put("id", id).put("lastRewardedMilestone", lastRewardedMilestone)
        .put("completedAt", completedAt).put("finalCollectorPetId", finalCollectorPetId)

    private fun treasureStateFrom(o: JSONObject): TreasureCollectionStateEntity {
        val collector: String = o.text("finalCollectorPetId")
        require(collector.isEmpty() || PetType.entries.any { it.name.lowercase() == collector }) {
            "finalCollectorPetId"
        }
        return TreasureCollectionStateEntity(
            id = o.getInt("id").also { require(it == TreasureCollectionStateEntity.SINGLETON_ID) },
            lastRewardedMilestone = o.nonNegative("lastRewardedMilestone"),
            completedAt = o.timestamp("completedAt"),
            finalCollectorPetId = collector,
        )
    }

    private fun PetProgressBackup.toJson() = JSONObject()
        .put("happinessPoints", happinessPoints)
        .put("totalActiveMinutes", totalActiveMinutes)
        .put("totalInteractions", totalInteractions)
        .put("rareEventsWitnessed", rareEventsWitnessed)

    private fun petProgressFrom(o: JSONObject) = PetProgressBackup(
        happinessPoints = o.nonNegative("happinessPoints"),
        totalActiveMinutes = o.nonNegative("totalActiveMinutes"),
        totalInteractions = o.nonNegative("totalInteractions"),
        rareEventsWitnessed = o.nonNegative("rareEventsWitnessed"),
    )

    private fun EquippedCosmeticBackup.toJson() = JSONObject()
        .put("petId", petId).put("cosmeticId", cosmeticId)

    private fun equippedFrom(o: JSONObject): EquippedCosmeticBackup {
        val cosmeticId = o.text("cosmeticId")
        require(cosmeticId.isNotBlank()) { "cosmeticId" }
        return EquippedCosmeticBackup(petId = o.petId(), cosmeticId = cosmeticId)
    }
}
