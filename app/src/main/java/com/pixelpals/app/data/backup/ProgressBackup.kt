package com.pixelpals.app.data.backup

import com.pixelpals.app.core.care.PetCondition
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.GrowthRules
import com.pixelpals.app.core.stage.PetGrowthState
import com.pixelpals.app.core.stage.ChildhoodActivity
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.database.CompanionJournalEntity
import com.pixelpals.app.database.DailyTaskStateEntity
import com.pixelpals.app.database.PetBondEntity
import com.pixelpals.app.database.PetStatusEntity
import com.pixelpals.app.database.TreasureCollectionStateEntity
import com.pixelpals.app.database.TreasureItem
import com.pixelpals.app.feature.home.DecorationCatalog
import com.pixelpals.app.feature.home.EmotionalState
import com.pixelpals.app.feature.home.HomeEnvironment
import com.pixelpals.app.feature.treasure.TreasureBadge
import com.pixelpals.app.feature.treasure.TreasureCatalog
import com.pixelpals.app.status.PetMood
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.time.LocalDate

/**
 * Límites de dominio de una copia de progreso (L20).
 *
 * El formato v2 solo transporta progreso ganado, pero una copia puede venir editada
 * o corrupta: el decoder rechaza valores fuera de rango y duplicados, y el manager
 * vuelve a acotar al restaurar (defensa en profundidad). Los límites superiores son
 * holgados para datos reales (p. ej. 10 años de racha o 10 M de minutos activos)
 * pero evitan desbordes de Int/Long y estados imposibles.
 */
object ProgressBackupLimits {
    /** Filas máximas por lista; el export aplica topes equivalentes. */
    const val MAX_ROWS: Int = 5_000
    /** Longitud máxima genérica de textos libres (diario, cosmeticId...). */
    const val MAX_TEXT: Int = 500
    /** Nombre de mascota y nombre de usuario (UserNamesRules.MAX_LENGTH / adopt take(24)). */
    const val MAX_NICKNAME: Int = 24
    const val MAX_BOND_POINTS: Int = 100
    const val MAX_MEMORIES: Int = 3
    const val MAX_CARE_STREAK_DAYS: Int = 3_650
    const val MAX_ACTIVE_MINUTES: Int = 10_000_000
    const val MAX_TOTAL_INTERACTIONS: Int = 10_000_000
    const val MAX_HAPPINESS_POINTS: Int = 50_000_000
    const val MAX_RARE_EVENTS: Int = 1_000_000
    const val MAX_HOME_ACTION_COUNT: Int = 10_000_000
    const val MAX_DAILY_TASK_REWARD_COINS: Int = 58
    const val MAX_TREASURES_TOTAL_FOUND: Int = 1_000_000
    const val MAX_TREASURES_GIFTED: Int = 100_000
    const val MAX_ILLNESS_RECOVERIES: Int = 100_000
    /** Hito de interacción: con bondPoints ≤ 100 el máximo real alcanzable es 2. */
    const val MAX_TREASURE_INTERACTION_MILESTONE: Int = 1_000
    /** Hito por minutos activos coherente con MAX_ACTIVE_MINUTES / 4 (cadencia de 4 min). */
    const val MAX_TREASURE_ACTIVE_MILESTONE: Int = 2_500_000
    /** 9999-12-31T23:59:59Z: evita desbordes de Long en sumas de duración. */
    const val MAX_TIMESTAMP_MS: Long = 253_402_300_799_000L
    val MAX_TREASURE_MILESTONE: Int = TreasureBadge.entries.maxOf { it.milestone }
    val DAILY_TASK_IDS: Set<String> = setOf("check_in", "feed", "play", "clean", "rest")
}

/** Recorta por puntos de código para no partir pares sustitutos (emojis). */
internal fun String.truncateToCodePoints(maxLength: Int): String {
    if (codePointCount(0, length) <= maxLength) return this
    return substring(0, offsetByCodePoints(0, maxLength))
}

/** Totals persisted by PetProgress; restored alongside the data, not the wallet. */
data class PetProgressBackup(
    val happinessPoints: Int,
    val totalActiveMinutes: Int,
    val totalInteractions: Int,
    val rareEventsWitnessed: Int,
)

/** A selection hint only. The device must already own the corresponding look. */
data class EquippedLookBackup(val petId: String, val productId: String)
data class RoomThemeBackup(val petId: String, val productId: String)

data class EquippedCosmeticBackup(
    val petId: String,
    val cosmeticId: String,
    val tintId: String? = null,
    val touchId: String? = null,
    val trailId: String? = null,
)

/** Pets retired from the roster; old backups may still contain their rows. */
internal val RETIRED_PET_IDS: Set<String> = setOf("nube_michi", "jelly", "piru")

internal fun isRetiredPetId(id: String): Boolean = id.lowercase() in RETIRED_PET_IDS

/**
 * Versioned local progress snapshot (format v3).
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
    val growth: List<PetGrowthState>? = null,
    val emotions: List<EmotionalState> = emptyList(),
    val equippedLooks: List<EquippedLookBackup>? = null,
    val roomThemes: List<RoomThemeBackup>? = null,
) {
    val adoptedPets: Int get() = homes.count { it.adoptedAt > 0 }

    companion object {
        const val WALLET_ID: String = "wallet"
    }
}

object ProgressBackupCodec {
    const val FORMAT: String = "pixelpals-progress"
    const val VERSION: Int = 3
    private const val LEGACY_VERSION: Int = 1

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
        backup.equippedLooks?.let { looks ->
            payload.put("equippedLooks", JSONArray(looks.map {
                JSONObject().put("petId", it.petId).put("productId", it.productId)
            }))
        }
        backup.roomThemes?.let { themes ->
            payload.put("roomThemes", JSONArray(themes.map {
                JSONObject().put("petId", it.petId).put("productId", it.productId)
            }))
        }
        if (backup.growth != null) {
            payload.put("growth", JSONArray(backup.growth.map { it.toJson() }))
        }
        val pending = backup.emotions.filter { it.effect(backup.exportedAt) != null }
        if (pending.isNotEmpty()) payload.put("emotions", JSONArray(pending.map { it.toJson() }))
        val body = payload.toString()
        return JSONObject().put("checksum", sha256(body)).put("payload", payload).toString()
    }

    /** Returns null for anything that is not a valid, intact, supported backup. */
    fun decode(text: String): ProgressBackup? = runCatching {
        val root = JSONObject(text)
        val payload = root.getJSONObject("payload")
        require(root.getString("checksum") == sha256(payload.toString())) { "checksum" }
        require(payload.getString("format") == FORMAT) { "format" }
        val version: Long = payload.getLong("version")
        require(version in LEGACY_VERSION.toLong()..VERSION.toLong()) { "version" }
        val legacy = version == LEGACY_VERSION.toLong()
        val rawSelectedPet = payload.getString("selectedPet")
        require(PetType.entries.any { it.name == rawSelectedPet } || isRetiredPetId(rawSelectedPet)) { "selectedPet" }
        val selectedPet = if (isRetiredPetId(rawSelectedPet)) PetType.CORGI.name else rawSelectedPet
        val treasures = payload.rows("treasures") { treasureFrom(it) }.requireUnique("treasures") { it.emoji }
        val discoveredEmojis: Set<String> = treasures
            .filter { it.totalFound > 0 }
            .map { it.emoji }
            .toSet()
        // v1 backups could contain the wallet bond and per-pet legacy currency.
        // The currency is discarded and the wallet row is never part of v2.
        val bonds = (if (legacy) {
            payload.rows("bonds") { bondFrom(it, allowWallet = true) }
                .filter { it.petId != ProgressBackup.WALLET_ID }
                .requireUnique("bonds") { it.petId }
        } else {
            payload.rows("bonds") { bondFrom(it, allowWallet = false) }
                .requireUnique("bonds") { it.petId }
        }).filter { !isRetiredPetId(it.petId) }
        val homes = payload.rows("homes") { homeFrom(it, discoveredEmojis) }
            .requireUnique("homes") { it.petId }
            .filter { !isRetiredPetId(it.petId) }
        val journal = payload.rows("journal") { journalFrom(it) }
            .requireUnique("journal") { it.id }
            .filter { !isRetiredPetId(it.petId) }
        val statuses = payload.rows("statuses") { statusFrom(it) }
            .requireUnique("statuses") { it.petId }
            .filter { !isRetiredPetId(it.petId) }
        val dailyTasks = payload.rows("dailyTasks") { dailyFrom(it) }
            .requireUnique("dailyTasks") { it.id }
            // Una tarea por mascota/día/tipo: ids distintos con la misma clave serían incoherentes.
            .requireUnique("dailyTasks") { Triple(it.petId, it.dayKey, it.taskId) }
            .filter { !isRetiredPetId(it.petId) }
        val equippedCosmetics = if (legacy) {
            null
        } else {
            payload.rows("equippedCosmetics") { equippedFrom(it) }
                .requireUnique("equippedCosmetics") { it.petId }
                .filter { !isRetiredPetId(it.petId) }
        }
        val equippedLooks = if (version >= 3L && payload.has("equippedLooks")) {
            payload.rows("equippedLooks") { EquippedLookBackup(it.petId(), it.requiredText("productId")) }
                .requireUnique("equippedLooks") { it.petId }
                .filterNot { isRetiredPetId(it.petId) }
        } else null
        val roomThemes = if (version >= 3L && payload.has("roomThemes")) {
            payload.rows("roomThemes") { RoomThemeBackup(it.petId(), it.requiredText("productId")) }
                .requireUnique("roomThemes") { it.petId }
                .filterNot { isRetiredPetId(it.petId) }
        } else null
        val growth = if (version >= 3L && payload.has("growth")) {
            payload.rows("growth") { growthFrom(it) }
                .requireUnique("growth") { it.petId }
                .filter { !isRetiredPetId(it.petId) }
        } else {
            null
        }
        val treasureCollection = if (legacy) {
            TreasureCollectionStateEntity()
        } else {
            TreasureCollectionRestore.normalize(
                treasureStateFrom(payload.getJSONObject("treasureCollection")),
                treasures,
            )
        }
        val exportedAt: Long = payload.getLong("exportedAt")
            .also { require(it in 1L..ProgressBackupLimits.MAX_TIMESTAMP_MS) { "exportedAt" } }
        val emotions = if (version >= 3L && payload.has("emotions")) {
            payload.rows("emotions") { EmotionalState.fromJson(it) }
                .requireUnique("emotions") { it.pet.name }
                .filter { it.effect(exportedAt) != null }
        } else emptyList()
        ProgressBackup(
            exportedAt = exportedAt,
            selectedPet = selectedPet,
            homes = homes,
            journal = journal,
            bonds = bonds,
            statuses = statuses,
            dailyTasks = dailyTasks,
            treasures = treasures,
            treasureCollection = treasureCollection,
            petProgress = if (legacy) null
            else petProgressFrom(payload.getJSONObject("petProgress")),
            userName = if (legacy) {
                null
            } else {
                payload.text("userName").truncateToCodePoints(ProgressBackupLimits.MAX_NICKNAME)
            },
            equippedCosmetics = equippedCosmetics,
            equippedLooks = equippedLooks,
            roomThemes = roomThemes,
            growth = growth,
            emotions = emotions,
        )
    }.getOrNull()

    private fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun <T> JSONObject.rows(key: String, map: (JSONObject) -> T): List<T> {
        val array = getJSONArray(key)
        require(array.length() <= ProgressBackupLimits.MAX_ROWS) { key }
        return List(array.length()) { map(array.getJSONObject(it)) }
    }

    private fun <T, K> List<T>.requireUnique(key: String, selector: (T) -> K): List<T> {
        require(map(selector).toSet().size == size) { key }
        return this
    }

    private fun JSONObject.text(key: String): String =
        getString(key).also { require(it.length <= ProgressBackupLimits.MAX_TEXT) { key } }

    private fun JSONObject.requiredText(key: String): String =
        text(key).also { require(it.isNotBlank()) { key } }

    private fun JSONObject.petId(key: String = "petId", allowWallet: Boolean = false): String =
        text(key).also { id ->
            require(
                (allowWallet && id == ProgressBackup.WALLET_ID) ||
                    isRetiredPetId(id) ||
                    PetType.entries.any { it.name.lowercase() == id }
            ) { key }
        }

    private fun JSONObject.intIn(key: String, range: IntRange): Int {
        // Se lee como Long para que un valor > Int.MAX no se trunque a un entero "válido".
        val value: Long = getLong(key)
        require(value in range.first.toLong()..range.last.toLong()) { key }
        return value.toInt()
    }

    private fun JSONObject.nonNegative(key: String): Int =
        intIn(key, 0..Int.MAX_VALUE)

    private fun JSONObject.timestamp(key: String): Long =
        getLong(key).also { require(it in 0L..ProgressBackupLimits.MAX_TIMESTAMP_MS) { key } }

    private fun JSONObject.dayKey(key: String): String =
        text(key).also { require(it.isEmpty() || isIsoLocalDate(it)) { key } }

    private fun isIsoLocalDate(value: String): Boolean =
        runCatching { LocalDate.parse(value) }.isSuccess

    private fun JSONObject.homeEnvironment(): String {
        val raw: String = text("environment")
        return HomeEnvironment.entries.firstOrNull { it.name == raw }?.name ?: HomeEnvironment.COZY.name
    }

    private fun JSONObject.mood(): String {
        val raw: String = text("mood")
        return PetMood.entries.firstOrNull { it.name == raw }?.name ?: PetMood.HAPPY.name
    }

    private fun JSONObject.condition(): String {
        val raw: String = text("condition")
        return PetCondition.entries.firstOrNull { it.name == raw }?.name ?: PetCondition.HEALTHY.name
    }

    private fun CompanionHomeEntity.toJson() = JSONObject()
        .put("petId", petId).put("nickname", nickname).put("environment", environment)
        .put("adoptedAt", adoptedAt).put("feedCount", feedCount).put("playCount", playCount)
        .put("touchCount", touchCount).put("lastLearnedAt", lastLearnedAt)
        .put("favoriteObject", favoriteObject).put("desktopObject", desktopObject)
        .put("selectedTreasureId", selectedTreasureId ?: JSONObject.NULL)

    private fun homeFrom(o: JSONObject, discoveredEmojis: Set<String>): CompanionHomeEntity {
        // Referencias a decoración/tesoros: se normalizan a vacío/null si no existen en
        // el catálogo o (para el tesoro exhibido) si no está descubierto en esta copia.
        // La restauración vuelve a sanear contra el inventario/tesoros fusionados.
        val favoriteRaw: String = o.text("favoriteObject")
        val desktopRaw: String = o.text("desktopObject")
        val selectedTreasureRaw: String? = if (o.isNull("selectedTreasureId")) null else o.text("selectedTreasureId")
        val selectedTreasure: String? = selectedTreasureRaw?.let { raw: String ->
            when {
                raw.isEmpty() -> ""
                else -> {
                    val emoji: String? = TreasureCatalog.getById(raw)?.emoji
                    raw.takeIf { emoji != null && emoji in discoveredEmojis }
                }
            }
        }
        return CompanionHomeEntity(
            petId = o.petId(),
            nickname = o.text("nickname").truncateToCodePoints(ProgressBackupLimits.MAX_NICKNAME),
            environment = o.homeEnvironment(),
            adoptedAt = o.timestamp("adoptedAt"),
            feedCount = o.intIn("feedCount", 0..ProgressBackupLimits.MAX_HOME_ACTION_COUNT),
            playCount = o.intIn("playCount", 0..ProgressBackupLimits.MAX_HOME_ACTION_COUNT),
            touchCount = o.intIn("touchCount", 0..ProgressBackupLimits.MAX_HOME_ACTION_COUNT),
            lastLearnedAt = o.timestamp("lastLearnedAt"),
            favoriteObject = favoriteRaw.takeIf { DecorationCatalog.find(it)?.action != null }.orEmpty(),
            desktopObject = desktopRaw.takeIf { DecorationCatalog.desktop(it) != null }.orEmpty(),
            selectedTreasureId = selectedTreasure,
        )
    }

    private fun CompanionJournalEntity.toJson() = JSONObject()
        .put("id", id).put("petId", petId).put("kind", kind).put("detail", detail)
        .put("occurredAt", occurredAt)

    private fun journalFrom(o: JSONObject) = CompanionJournalEntity(
        id = o.requiredText("id"),
        petId = o.petId(),
        kind = o.requiredText("kind"),
        detail = o.text("detail"),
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
        val treasuresGifted: Int = o.intIn(
            "treasuresGifted",
            0..ProgressBackupLimits.MAX_TREASURES_GIFTED,
        )
        return PetBondEntity(
            petId = o.petId(allowWallet = allowWallet),
            bondPoints = o.intIn("bondPoints", 0..ProgressBackupLimits.MAX_BOND_POINTS),
            careStreakDays = o.intIn("careStreakDays", 0..ProgressBackupLimits.MAX_CARE_STREAK_DAYS),
            softCurrency = 0,
            memoriesUnlocked = o.intIn("memoriesUnlocked", 0..ProgressBackupLimits.MAX_MEMORIES),
            firstSeenAt = o.timestamp("firstSeenAt"),
            lastCheckInDay = o.dayKey("lastCheckInDay"),
            lastDailyCompletionDay = o.dayKey("lastDailyCompletionDay"),
            lastTreasureInteractionMilestone = o.intIn(
                "lastTreasureInteractionMilestone",
                0..ProgressBackupLimits.MAX_TREASURE_INTERACTION_MILESTONE,
            ),
            lastTreasureActiveMilestone = o.intIn(
                "lastTreasureActiveMilestone",
                0..ProgressBackupLimits.MAX_TREASURE_ACTIVE_MILESTONE,
            ),
            activeMinutes = o.intIn("activeMinutes", 0..ProgressBackupLimits.MAX_ACTIVE_MINUTES),
            illnessRecoveries = o.intIn("illnessRecoveries", 0..ProgressBackupLimits.MAX_ILLNESS_RECOVERIES),
            lastTreasureGiftDay = o.dayKey("lastTreasureGiftDay"),
            treasuresGifted = treasuresGifted,
            favoriteTreasuresGifted = o.intIn("favoriteTreasuresGifted", 0..treasuresGifted),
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
        fun stat(key: String): Int = o.intIn(key, 0..100)
        return PetStatusEntity(
            petId = o.petId(), health = stat("health"), energy = stat("energy"),
            satiety = stat("satiety"), hygiene = stat("hygiene"), mood = o.mood(),
            lastUpdatedAt = o.timestamp("lastUpdatedAt"),
            lastInteractionAt = o.timestamp("lastInteractionAt"),
            condition = o.condition(),
            conditionStartedAt = o.timestamp("conditionStartedAt"),
            criticalNeedsStartedAt = o.timestamp("criticalNeedsStartedAt"),
            recoveryProgress = o.intIn("recoveryProgress", 0..100),
            lastCareAt = o.timestamp("lastCareAt"),
            lastMedicineAt = o.timestamp("lastMedicineAt"),
        )
    }

    private fun DailyTaskStateEntity.toJson() = JSONObject()
        .put("id", id).put("petId", petId).put("taskId", taskId).put("dayKey", dayKey)
        .put("completedAt", completedAt).put("rewardCoins", rewardCoins)

    private fun dailyFrom(o: JSONObject): DailyTaskStateEntity {
        val taskId: String = o.text("taskId")
        require(taskId in ProgressBackupLimits.DAILY_TASK_IDS) { "taskId" }
        val dayKey: String = o.text("dayKey")
        require(isIsoLocalDate(dayKey)) { "dayKey" }
        return DailyTaskStateEntity(
            id = o.requiredText("id"),
            petId = o.petId(),
            taskId = taskId,
            dayKey = dayKey,
            completedAt = o.timestamp("completedAt"),
            rewardCoins = o.intIn("rewardCoins", 0..ProgressBackupLimits.MAX_DAILY_TASK_REWARD_COINS),
        )
    }

    private fun TreasureItem.toJson() = JSONObject()
        .put("emoji", emoji).put("count", count).put("firstFoundAt", firstFoundAt)
        .put("lastFoundAt", lastFoundAt).put("totalFound", totalFound)

    private fun treasureFrom(o: JSONObject): TreasureItem {
        val emoji: String = o.text("emoji")
        require(TreasureCatalog.getByEmoji(emoji) != null) { "treasure" }
        val totalFound: Int = o.intIn("totalFound", 0..ProgressBackupLimits.MAX_TREASURES_TOTAL_FOUND)
        val count: Int = o.intIn("count", 0..totalFound)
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
        val collector: String = o.text("finalCollectorPetId").takeUnless(::isRetiredPetId).orEmpty()
        require(collector.isEmpty() || PetType.entries.any { it.name.lowercase() == collector }) {
            "finalCollectorPetId"
        }
        return TreasureCollectionStateEntity(
            id = o.getLong("id")
                .also { require(it == TreasureCollectionStateEntity.SINGLETON_ID.toLong()) { "id" } }
                .toInt(),
            lastRewardedMilestone = o.intIn(
                "lastRewardedMilestone",
                0..ProgressBackupLimits.MAX_TREASURE_MILESTONE,
            ),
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
        happinessPoints = o.intIn("happinessPoints", 0..ProgressBackupLimits.MAX_HAPPINESS_POINTS),
        totalActiveMinutes = o.intIn("totalActiveMinutes", 0..ProgressBackupLimits.MAX_ACTIVE_MINUTES),
        totalInteractions = o.intIn("totalInteractions", 0..ProgressBackupLimits.MAX_TOTAL_INTERACTIONS),
        rareEventsWitnessed = o.intIn("rareEventsWitnessed", 0..ProgressBackupLimits.MAX_RARE_EVENTS),
    )

    private fun EquippedCosmeticBackup.toJson() = JSONObject()
        .put("petId", petId).put("cosmeticId", cosmeticId).put("tintId", tintId)
        .put("touchId", touchId).put("trailId", trailId)

    private fun equippedFrom(o: JSONObject): EquippedCosmeticBackup {
        val cosmeticId = o.text("cosmeticId")
        require(cosmeticId.isNotBlank()) { "cosmeticId" }
        val tintId = if (o.has("tintId")) o.text("tintId") else null
        val touchId = if (o.has("touchId")) o.text("touchId") else null
        val trailId = if (o.has("trailId")) o.text("trailId") else null
        val ids = listOfNotNull(cosmeticId, tintId, touchId, trailId)
        require(ids.all { it.isNotBlank() } && ids.distinct().size == ids.size) { "Duplicate or empty equipment" }
        return EquippedCosmeticBackup(o.petId(), cosmeticId, tintId, touchId, trailId)
    }

    private fun PetGrowthState.toJson() = JSONObject()
        .put("petId", petId)
        .put("stage", stage.id)
        .put("careMask", careMask)
        .put("startedAt", startedAt)
        .put("evolvedAt", evolvedAt)
        .apply { childhood?.let { put("childhood", it.name) } }

    private fun growthFrom(o: JSONObject): PetGrowthState {
        val stageId: String = o.text("stage")
        require(PetStage.entries.any { it.id == stageId }) { "stage" }
        val mask: Int = o.intIn("careMask", 0..GrowthRules.MAX_CARE_MASK)
        return PetGrowthState(
            petId = o.petId(),
            stage = PetStage.fromId(stageId),
            careMask = mask,
            startedAt = o.timestamp("startedAt"),
            evolvedAt = o.timestamp("evolvedAt"),
            childhood = ChildhoodActivity.fromName(o.optString("childhood")),
        )
    }
}
