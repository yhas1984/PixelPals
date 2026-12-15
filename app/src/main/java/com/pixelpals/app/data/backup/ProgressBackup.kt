package com.pixelpals.app.data.backup

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.database.CompanionJournalEntity
import com.pixelpals.app.database.DailyTaskStateEntity
import com.pixelpals.app.database.DecorationInventoryEntity
import com.pixelpals.app.database.HomeDecorationEntity
import com.pixelpals.app.database.OwnedProductEntity
import com.pixelpals.app.database.PetBondEntity
import com.pixelpals.app.database.PetStatusEntity
import com.pixelpals.app.database.TreasureItem
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/**
 * Versioned local progress backup (JSON chosen by the user via the system
 * file picker; the app uploads nothing). Purchase tokens and Play
 * entitlements are never included: coin-bought unlocks travel, Play
 * purchases come back through "Restore purchases".
 */
data class ProgressBackup(
    val exportedAt: Long,
    val selectedPet: String,
    val homes: List<CompanionHomeEntity>,
    val placements: List<HomeDecorationEntity>,
    val inventory: List<DecorationInventoryEntity>,
    val journal: List<CompanionJournalEntity>,
    val bonds: List<PetBondEntity>,
    val statuses: List<PetStatusEntity>,
    val dailyTasks: List<DailyTaskStateEntity>,
    val treasures: List<TreasureItem>,
    val coinOwnedProducts: List<OwnedProductEntity>,
) {
    val coins: Int get() = bonds.firstOrNull { it.petId == WALLET_ID }?.softCurrency ?: 0
    val adoptedPets: Int get() = homes.count { it.adoptedAt > 0 }

    /**
     * Bonds safe to restore: coins live only in the global wallet row.
     * Legacy per-pet balances carried in a backup must not come back, or
     * the one-time wallet migration (whose flag lives in preferences and
     * is gone after clearing data) sums them into the wallet again.
     */
    fun normalizedBonds(): List<PetBondEntity> = bonds.map { bond ->
        if (bond.petId == WALLET_ID) bond else bond.copy(softCurrency = 0)
    }

    companion object { const val WALLET_ID: String = "wallet" }
}

object ProgressBackupCodec {
    const val FORMAT: String = "pixelpals-progress"
    const val VERSION: Int = 1
    private const val MAX_ROWS: Int = 5_000
    private const val MAX_TEXT: Int = 500

    fun encode(backup: ProgressBackup): String {
        val payload = JSONObject()
            .put("format", FORMAT)
            .put("version", VERSION)
            .put("exportedAt", backup.exportedAt)
            .put("selectedPet", backup.selectedPet)
            .put("homes", JSONArray(backup.homes.map { it.toJson() }))
            .put("placements", JSONArray(backup.placements.map { it.toJson() }))
            .put("inventory", JSONArray(backup.inventory.map { it.toJson() }))
            .put("journal", JSONArray(backup.journal.map { it.toJson() }))
            .put("bonds", JSONArray(backup.bonds.map { it.toJson() }))
            .put("statuses", JSONArray(backup.statuses.map { it.toJson() }))
            .put("dailyTasks", JSONArray(backup.dailyTasks.map { it.toJson() }))
            .put("treasures", JSONArray(backup.treasures.map { it.toJson() }))
            .put("coinOwnedProducts", JSONArray(backup.coinOwnedProducts.map { it.toJson() }))
        val body = payload.toString()
        return JSONObject().put("checksum", sha256(body)).put("payload", payload).toString()
    }

    /** Returns null for anything that is not a valid, intact backup. */
    fun decode(text: String): ProgressBackup? = runCatching {
        val root = JSONObject(text)
        val payload = root.getJSONObject("payload")
        require(root.getString("checksum") == sha256(payload.toString())) { "checksum" }
        require(payload.getString("format") == FORMAT) { "format" }
        require(payload.getInt("version") == VERSION) { "version" }
        val selectedPet = payload.getString("selectedPet")
        require(PetType.entries.any { it.name == selectedPet }) { "selectedPet" }
        ProgressBackup(
            exportedAt = payload.getLong("exportedAt").also { require(it > 0) },
            selectedPet = selectedPet,
            homes = payload.rows("homes") { homeFrom(it) },
            placements = payload.rows("placements") { placementFrom(it) },
            inventory = payload.rows("inventory") { inventoryFrom(it) },
            journal = payload.rows("journal") { journalFrom(it) },
            bonds = payload.rows("bonds") { bondFrom(it) },
            statuses = payload.rows("statuses") { statusFrom(it) },
            dailyTasks = payload.rows("dailyTasks") { dailyFrom(it) },
            treasures = payload.rows("treasures") { treasureFrom(it) },
            coinOwnedProducts = payload.rows("coinOwnedProducts") { ownedFrom(it) },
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

    private fun JSONObject.petId(key: String = "petId"): String =
        text(key).also { id ->
            require(id == ProgressBackup.WALLET_ID || PetType.entries.any { it.name.lowercase() == id }) { key }
        }

    private fun JSONObject.nonNegative(key: String): Int =
        getInt(key).also { require(it >= 0) { key } }

    private fun CompanionHomeEntity.toJson() = JSONObject()
        .put("petId", petId).put("nickname", nickname).put("environment", environment)
        .put("adoptedAt", adoptedAt).put("feedCount", feedCount).put("playCount", playCount)
        .put("touchCount", touchCount).put("lastLearnedAt", lastLearnedAt)
        .put("favoriteObject", favoriteObject).put("desktopObject", desktopObject)
        .put("selectedTreasureId", selectedTreasureId ?: JSONObject.NULL)

    private fun homeFrom(o: JSONObject) = CompanionHomeEntity(
        petId = o.petId(), nickname = o.text("nickname"), environment = o.text("environment"),
        adoptedAt = o.getLong("adoptedAt"), feedCount = o.nonNegative("feedCount"),
        playCount = o.nonNegative("playCount"), touchCount = o.nonNegative("touchCount"),
        lastLearnedAt = o.getLong("lastLearnedAt"), favoriteObject = o.text("favoriteObject"),
        desktopObject = o.text("desktopObject"),
        selectedTreasureId = if (o.isNull("selectedTreasureId")) null else o.text("selectedTreasureId"),
    )

    private fun HomeDecorationEntity.toJson() = JSONObject()
        .put("petId", petId).put("decorationId", decorationId).put("column", column).put("row", row)

    private fun placementFrom(o: JSONObject) = HomeDecorationEntity(
        o.petId(), o.text("decorationId"),
        o.getInt("column").also { require(it in 0..20) },
        o.getInt("row").also { require(it in 0..20) },
    )

    private fun DecorationInventoryEntity.toJson() = JSONObject()
        .put("decorationId", decorationId).put("acquiredAt", acquiredAt)

    private fun inventoryFrom(o: JSONObject) =
        DecorationInventoryEntity(o.text("decorationId"), o.getLong("acquiredAt"))

    private fun CompanionJournalEntity.toJson() = JSONObject()
        .put("id", id).put("petId", petId).put("kind", kind).put("detail", detail)
        .put("occurredAt", occurredAt)

    private fun journalFrom(o: JSONObject) = CompanionJournalEntity(
        o.text("id"), o.petId(), o.text("kind"), o.text("detail"), o.getLong("occurredAt"),
    )

    private fun PetBondEntity.toJson() = JSONObject()
        .put("petId", petId).put("bondPoints", bondPoints).put("careStreakDays", careStreakDays)
        .put("softCurrency", softCurrency).put("memoriesUnlocked", memoriesUnlocked)
        .put("firstSeenAt", firstSeenAt).put("lastCheckInDay", lastCheckInDay)
        .put("lastDailyCompletionDay", lastDailyCompletionDay)
        .put("lastTreasureInteractionMilestone", lastTreasureInteractionMilestone)
        .put("lastTreasureActiveMilestone", lastTreasureActiveMilestone)
        .put("activeMinutes", activeMinutes).put("illnessRecoveries", illnessRecoveries)
        .put("lastTreasureGiftDay", lastTreasureGiftDay).put("treasuresGifted", treasuresGifted)
        .put("favoriteTreasuresGifted", favoriteTreasuresGifted)

    private fun bondFrom(o: JSONObject) = PetBondEntity(
        petId = o.petId(), bondPoints = o.nonNegative("bondPoints"),
        careStreakDays = o.nonNegative("careStreakDays"), softCurrency = o.nonNegative("softCurrency"),
        memoriesUnlocked = o.nonNegative("memoriesUnlocked"), firstSeenAt = o.getLong("firstSeenAt"),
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
            lastUpdatedAt = o.getLong("lastUpdatedAt"), lastInteractionAt = o.getLong("lastInteractionAt"),
            condition = o.text("condition"), conditionStartedAt = o.getLong("conditionStartedAt"),
            criticalNeedsStartedAt = o.getLong("criticalNeedsStartedAt"),
            recoveryProgress = o.nonNegative("recoveryProgress"), lastCareAt = o.getLong("lastCareAt"),
            lastMedicineAt = o.getLong("lastMedicineAt"),
        )
    }

    private fun DailyTaskStateEntity.toJson() = JSONObject()
        .put("id", id).put("petId", petId).put("taskId", taskId).put("dayKey", dayKey)
        .put("completedAt", completedAt).put("rewardCoins", rewardCoins)

    private fun dailyFrom(o: JSONObject) = DailyTaskStateEntity(
        o.text("id"), o.petId(), o.text("taskId"), o.text("dayKey"),
        o.getLong("completedAt"), o.nonNegative("rewardCoins"),
    )

    private fun TreasureItem.toJson() = JSONObject()
        .put("emoji", emoji).put("count", count).put("firstFoundAt", firstFoundAt)
        .put("lastFoundAt", lastFoundAt).put("totalFound", totalFound)

    private fun treasureFrom(o: JSONObject) = TreasureItem(
        o.text("emoji"), o.nonNegative("count"), o.getLong("firstFoundAt"),
        o.getLong("lastFoundAt"), o.nonNegative("totalFound"),
    )

    private fun OwnedProductEntity.toJson() = JSONObject()
        .put("productId", productId).put("productType", productType)
        .put("source", source).put("purchasedAt", purchasedAt)

    private fun ownedFrom(o: JSONObject): OwnedProductEntity {
        // Only coin-bought unlocks may travel in a backup; Play entitlements
        // are restored from Play, never from a file someone could edit.
        require(o.text("source") == "soft_currency") { "source" }
        return OwnedProductEntity(
            productId = o.text("productId"), productType = o.text("productType"),
            source = "soft_currency", purchasedAt = o.getLong("purchasedAt"),
        )
    }
}
