package com.pixelpals.app.data.backup

import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.database.CompanionJournalEntity
import com.pixelpals.app.database.DailyTaskStateEntity
import com.pixelpals.app.database.PetBondEntity
import com.pixelpals.app.database.PetStatusEntity
import com.pixelpals.app.database.TreasureCollectionStateEntity
import com.pixelpals.app.database.TreasureItem
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.security.MessageDigest

/**
 * L20: el decoder rechaza valores fuera de rango y duplicados, normaliza referencias
 * y enums defensivos, y acepta los límites exactos. No toca BD ni prefs.
 */
class ProgressBackupValidationTest {
    private fun sample() = ProgressBackup(
        exportedAt = 1_700_000_000_000L,
        selectedPet = "MOKI",
        homes = listOf(
            CompanionHomeEntity(
                petId = "moki",
                nickname = "Moki",
                environment = "GARDEN",
                adoptedAt = 123L,
                feedCount = 2,
                playCount = 3,
                touchCount = 4,
                lastLearnedAt = 200L,
                favoriteObject = "ball",
                desktopObject = "moon_bed",
                selectedTreasureId = "travelling_coin",
            ),
        ),
        journal = listOf(CompanionJournalEntity("adopt:moki", "moki", "adoption", "meadow", 60L)),
        bonds = listOf(
            PetBondEntity(
                petId = "moki",
                bondPoints = 42,
                careStreakDays = 3,
                memoriesUnlocked = 1,
                firstSeenAt = 50L,
                lastCheckInDay = "2026-12-14",
                lastDailyCompletionDay = "2026-12-14",
                lastTreasureInteractionMilestone = 1,
                lastTreasureActiveMilestone = 2,
                activeMinutes = 9,
                illnessRecoveries = 1,
                lastTreasureGiftDay = "2026-12-15",
                treasuresGifted = 4,
                favoriteTreasuresGifted = 2,
            ),
        ),
        statuses = listOf(
            PetStatusEntity(
                petId = "moki",
                health = 80,
                energy = 70,
                satiety = 60,
                hygiene = 50,
                mood = "HAPPY",
                lastUpdatedAt = 10L,
                lastInteractionAt = 11L,
                condition = "HEALTHY",
                conditionStartedAt = 8L,
                criticalNeedsStartedAt = 9L,
                recoveryProgress = 20,
                lastCareAt = 12L,
                lastMedicineAt = 13L,
            ),
        ),
        dailyTasks = listOf(
            DailyTaskStateEntity("moki:2026-12-15:feed", "moki", "feed", "2026-12-15", 100L, 14),
        ),
        treasures = listOf(TreasureItem("🪙", 1, 100L, 200L, 2)),
        treasureCollection = TreasureCollectionStateEntity(lastRewardedMilestone = 5),
        petProgress = PetProgressBackup(120, 30, 7, 1),
        userName = "Youssef",
        equippedCosmetics = listOf(EquippedCosmeticBackup("moki", "aura_stars")),
    )

    private fun payloadOf(encoded: String): JSONObject = JSONObject(encoded).getJSONObject("payload")

    private fun rewrap(payload: JSONObject): String {
        // org.json de JVM usa HashMap: se reserializa para que el checksum coincida con
        // lo que ve el decoder (en Android se conserva el orden de inserción).
        val normalized = JSONObject(payload.toString())
        val checksum = MessageDigest.getInstance("SHA-256")
            .digest(normalized.toString().toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return JSONObject().put("checksum", checksum).put("payload", normalized).toString()
    }

    private fun decodeAfter(mutate: (JSONObject) -> Unit): ProgressBackup? {
        val payload = payloadOf(ProgressBackupCodec.encode(sample()))
        mutate(payload)
        return ProgressBackupCodec.decode(rewrap(payload))
    }

    private fun JSONObject.firstOf(key: String): JSONObject = getJSONArray(key).getJSONObject(0)

    @Test
    fun `valid backup round trips unchanged`() {
        val decoded = ProgressBackupCodec.decode(ProgressBackupCodec.encode(sample()))
        assertNotNull(decoded)
        assertEquals(sample(), decoded)
    }

    @Test
    fun `accepts exact boundary values`() {
        val max = ProgressBackupLimits.MAX_TIMESTAMP_MS
        val decoded = decodeAfter { payload ->
            payload.put("exportedAt", max)
            payload.firstOf("homes").apply {
                put("nickname", "n".repeat(ProgressBackupLimits.MAX_NICKNAME))
                put("environment", "NIGHT")
                put("adoptedAt", max)
                put("feedCount", ProgressBackupLimits.MAX_HOME_ACTION_COUNT)
                put("playCount", ProgressBackupLimits.MAX_HOME_ACTION_COUNT)
                put("touchCount", ProgressBackupLimits.MAX_HOME_ACTION_COUNT)
                put("lastLearnedAt", max)
            }
            payload.firstOf("journal").put("occurredAt", max)
            payload.firstOf("bonds").apply {
                put("bondPoints", ProgressBackupLimits.MAX_BOND_POINTS)
                put("careStreakDays", ProgressBackupLimits.MAX_CARE_STREAK_DAYS)
                put("memoriesUnlocked", ProgressBackupLimits.MAX_MEMORIES)
                put("firstSeenAt", max)
                put("lastTreasureInteractionMilestone", ProgressBackupLimits.MAX_TREASURE_INTERACTION_MILESTONE)
                put("lastTreasureActiveMilestone", ProgressBackupLimits.MAX_TREASURE_ACTIVE_MILESTONE)
                put("activeMinutes", ProgressBackupLimits.MAX_ACTIVE_MINUTES)
                put("illnessRecoveries", ProgressBackupLimits.MAX_ILLNESS_RECOVERIES)
                put("treasuresGifted", ProgressBackupLimits.MAX_TREASURES_GIFTED)
                put("favoriteTreasuresGifted", ProgressBackupLimits.MAX_TREASURES_GIFTED)
            }
            payload.firstOf("statuses").apply {
                put("health", 100)
                put("energy", 0)
                put("recoveryProgress", 100)
                put("lastUpdatedAt", max)
                put("lastInteractionAt", max)
                put("conditionStartedAt", max)
                put("criticalNeedsStartedAt", max)
                put("lastCareAt", max)
                put("lastMedicineAt", max)
            }
            payload.firstOf("dailyTasks").apply {
                put("completedAt", max)
                put("rewardCoins", ProgressBackupLimits.MAX_DAILY_TASK_REWARD_COINS)
            }
            payload.firstOf("treasures").apply {
                put("count", ProgressBackupLimits.MAX_TREASURES_TOTAL_FOUND)
                put("totalFound", ProgressBackupLimits.MAX_TREASURES_TOTAL_FOUND)
                put("firstFoundAt", max)
                put("lastFoundAt", max)
            }
            payload.getJSONObject("treasureCollection").apply {
                put("lastRewardedMilestone", ProgressBackupLimits.MAX_TREASURE_MILESTONE)
                put("completedAt", max)
                put("finalCollectorPetId", "moki")
            }
            payload.getJSONObject("petProgress").apply {
                put("happinessPoints", ProgressBackupLimits.MAX_HAPPINESS_POINTS)
                put("totalActiveMinutes", ProgressBackupLimits.MAX_ACTIVE_MINUTES)
                put("totalInteractions", ProgressBackupLimits.MAX_TOTAL_INTERACTIONS)
                put("rareEventsWitnessed", ProgressBackupLimits.MAX_RARE_EVENTS)
            }
            payload.put("userName", "u".repeat(ProgressBackupLimits.MAX_NICKNAME))
        }
        assertNotNull("Los límites exactos deben aceptarse", decoded)
        val backup = requireNotNull(decoded)
        assertEquals(max, backup.exportedAt)
        val home = backup.homes.single()
        assertEquals(ProgressBackupLimits.MAX_NICKNAME, home.nickname.length)
        assertEquals("NIGHT", home.environment)
        assertEquals(ProgressBackupLimits.MAX_HOME_ACTION_COUNT, home.feedCount)
        assertEquals(max, home.adoptedAt)
        val bond = backup.bonds.single()
        assertEquals(ProgressBackupLimits.MAX_BOND_POINTS, bond.bondPoints)
        assertEquals(ProgressBackupLimits.MAX_CARE_STREAK_DAYS, bond.careStreakDays)
        assertEquals(ProgressBackupLimits.MAX_MEMORIES, bond.memoriesUnlocked)
        assertEquals(ProgressBackupLimits.MAX_TREASURE_INTERACTION_MILESTONE, bond.lastTreasureInteractionMilestone)
        assertEquals(ProgressBackupLimits.MAX_TREASURE_ACTIVE_MILESTONE, bond.lastTreasureActiveMilestone)
        assertEquals(ProgressBackupLimits.MAX_ACTIVE_MINUTES, bond.activeMinutes)
        assertEquals(ProgressBackupLimits.MAX_ILLNESS_RECOVERIES, bond.illnessRecoveries)
        assertEquals(ProgressBackupLimits.MAX_TREASURES_GIFTED, bond.treasuresGifted)
        assertEquals(ProgressBackupLimits.MAX_TREASURES_GIFTED, bond.favoriteTreasuresGifted)
        assertEquals(max, bond.firstSeenAt)
        assertEquals(100, backup.statuses.single().recoveryProgress)
        assertEquals(ProgressBackupLimits.MAX_DAILY_TASK_REWARD_COINS, backup.dailyTasks.single().rewardCoins)
        assertEquals(ProgressBackupLimits.MAX_TREASURES_TOTAL_FOUND, backup.treasures.single().totalFound)
        assertEquals(ProgressBackupLimits.MAX_TREASURES_TOTAL_FOUND, backup.treasures.single().count)
        // Colección incompleta (1 tesoro): se conserva el hito pero se limpian campos de finalización.
        assertEquals(ProgressBackupLimits.MAX_TREASURE_MILESTONE, backup.treasureCollection.lastRewardedMilestone)
        assertEquals(0L, backup.treasureCollection.completedAt)
        assertEquals("", backup.treasureCollection.finalCollectorPetId)
        assertEquals(
            PetProgressBackup(
                ProgressBackupLimits.MAX_HAPPINESS_POINTS,
                ProgressBackupLimits.MAX_ACTIVE_MINUTES,
                ProgressBackupLimits.MAX_TOTAL_INTERACTIONS,
                ProgressBackupLimits.MAX_RARE_EVENTS,
            ),
            backup.petProgress,
        )
        assertEquals(ProgressBackupLimits.MAX_NICKNAME, backup.userName?.length)
    }

    @Test
    fun `rejects out of range bonus counters and counters that would overflow`() {
        val mutations: List<Pair<String, (JSONObject) -> Unit>> = listOf(
            "bondPoints 101" to { p -> p.firstOf("bonds").put("bondPoints", 101) },
            "bondPoints Int.MAX" to { p -> p.firstOf("bonds").put("bondPoints", Int.MAX_VALUE) },
            "bondPoints 2^32+42 (no debe truncarse a 42)" to { p ->
                p.firstOf("bonds").put("bondPoints", 4_294_967_338L)
            },
            "bondPoints negativo" to { p -> p.firstOf("bonds").put("bondPoints", -1) },
            "memoriesUnlocked 4" to { p -> p.firstOf("bonds").put("memoriesUnlocked", 4) },
            "careStreakDays por encima del máximo" to { p ->
                p.firstOf("bonds").put("careStreakDays", ProgressBackupLimits.MAX_CARE_STREAK_DAYS + 1)
            },
            "careStreakDays Int.MAX" to { p -> p.firstOf("bonds").put("careStreakDays", Int.MAX_VALUE) },
            "activeMinutes por encima del máximo" to { p ->
                p.firstOf("bonds").put("activeMinutes", ProgressBackupLimits.MAX_ACTIVE_MINUTES + 1)
            },
            "illnessRecoveries por encima del máximo" to { p ->
                p.firstOf("bonds").put("illnessRecoveries", ProgressBackupLimits.MAX_ILLNESS_RECOVERIES + 1)
            },
            "treasuresGifted por encima del máximo" to { p ->
                p.firstOf("bonds").put("treasuresGifted", ProgressBackupLimits.MAX_TREASURES_GIFTED + 1)
            },
            "favoriteTreasuresGifted > treasuresGifted" to { p ->
                p.firstOf("bonds").put("favoriteTreasuresGifted", 5)
            },
            "lastTreasureInteractionMilestone por encima del máximo" to { p ->
                p.firstOf("bonds").put(
                    "lastTreasureInteractionMilestone",
                    ProgressBackupLimits.MAX_TREASURE_INTERACTION_MILESTONE + 1,
                )
            },
            "lastTreasureActiveMilestone por encima del máximo" to { p ->
                p.firstOf("bonds").put(
                    "lastTreasureActiveMilestone",
                    ProgressBackupLimits.MAX_TREASURE_ACTIVE_MILESTONE + 1,
                )
            },
            "home feedCount por encima del máximo" to { p ->
                p.firstOf("homes").put("feedCount", ProgressBackupLimits.MAX_HOME_ACTION_COUNT + 1)
            },
            "home playCount negativo" to { p -> p.firstOf("homes").put("playCount", -1) },
            "home touchCount Int.MAX" to { p -> p.firstOf("homes").put("touchCount", Int.MAX_VALUE) },
            "status recoveryProgress 101" to { p -> p.firstOf("statuses").put("recoveryProgress", 101) },
            "status health 101" to { p -> p.firstOf("statuses").put("health", 101) },
            "daily rewardCoins > 58" to { p ->
                p.firstOf("dailyTasks").put("rewardCoins", ProgressBackupLimits.MAX_DAILY_TASK_REWARD_COINS + 1)
            },
            "daily rewardCoins negativo" to { p -> p.firstOf("dailyTasks").put("rewardCoins", -1) },
            "treasure totalFound por encima del máximo" to { p ->
                p.firstOf("treasures").put("totalFound", ProgressBackupLimits.MAX_TREASURES_TOTAL_FOUND + 1)
            },
            "treasure count > totalFound" to { p ->
                p.firstOf("treasures").put("count", 3)
            },
            "treasureCollection lastRewardedMilestone 20" to { p ->
                p.getJSONObject("treasureCollection").put("lastRewardedMilestone", 20)
            },
            "treasureCollection lastRewardedMilestone Int.MAX" to { p ->
                p.getJSONObject("treasureCollection").put("lastRewardedMilestone", Int.MAX_VALUE)
            },
            "petProgress happinessPoints Int.MAX" to { p ->
                p.getJSONObject("petProgress").put("happinessPoints", Int.MAX_VALUE)
            },
            "petProgress totalActiveMinutes Int.MAX" to { p ->
                p.getJSONObject("petProgress").put("totalActiveMinutes", Int.MAX_VALUE)
            },
            "petProgress totalInteractions Int.MAX" to { p ->
                p.getJSONObject("petProgress").put("totalInteractions", Int.MAX_VALUE)
            },
            "petProgress rareEventsWitnessed Int.MAX" to { p ->
                p.getJSONObject("petProgress").put("rareEventsWitnessed", Int.MAX_VALUE)
            },
            "petProgress happinessPoints por encima del máximo" to { p ->
                p.getJSONObject("petProgress").put(
                    "happinessPoints",
                    ProgressBackupLimits.MAX_HAPPINESS_POINTS + 1,
                )
            },
        )
        for ((name, mutate) in mutations) {
            assertNull("Debe rechazar: $name", decodeAfter(mutate))
        }
    }

    @Test
    fun `rejects out of range timestamps`() {
        val mutations: List<Pair<String, (JSONObject) -> Unit>> = listOf(
            "exportedAt Long.MAX" to { p -> p.put("exportedAt", Long.MAX_VALUE) },
            "exportedAt 0" to { p -> p.put("exportedAt", 0L) },
            "home adoptedAt Long.MAX" to { p -> p.firstOf("homes").put("adoptedAt", Long.MAX_VALUE) },
            "home lastLearnedAt Long.MAX" to { p -> p.firstOf("homes").put("lastLearnedAt", Long.MAX_VALUE) },
            "journal occurredAt Long.MAX" to { p -> p.firstOf("journal").put("occurredAt", Long.MAX_VALUE) },
            "bond firstSeenAt Long.MAX" to { p -> p.firstOf("bonds").put("firstSeenAt", Long.MAX_VALUE) },
            "status lastUpdatedAt Long.MAX" to { p -> p.firstOf("statuses").put("lastUpdatedAt", Long.MAX_VALUE) },
            "status lastMedicineAt Long.MAX" to { p -> p.firstOf("statuses").put("lastMedicineAt", Long.MAX_VALUE) },
            "daily completedAt Long.MAX" to { p -> p.firstOf("dailyTasks").put("completedAt", Long.MAX_VALUE) },
            "treasure firstFoundAt Long.MAX" to { p -> p.firstOf("treasures").put("firstFoundAt", Long.MAX_VALUE) },
            "treasure lastFoundAt Long.MAX" to { p -> p.firstOf("treasures").put("lastFoundAt", Long.MAX_VALUE) },
            "collection completedAt Long.MAX" to { p ->
                p.getJSONObject("treasureCollection").put("completedAt", Long.MAX_VALUE)
            },
        )
        for ((name, mutate) in mutations) {
            assertNull("Debe rechazar: $name", decodeAfter(mutate))
        }
    }

    @Test
    fun `rejects duplicate primary keys and incoherent daily rows`() {
        fun duplicate(key: String): (JSONObject) -> Unit = { p ->
            val array: JSONArray = p.getJSONArray(key)
            array.put(JSONObject(array.getJSONObject(0).toString()))
        }
        val mutations: List<Pair<String, (JSONObject) -> Unit>> = listOf(
            "homes petId duplicado" to duplicate("homes"),
            "journal id duplicado" to duplicate("journal"),
            "bonds petId duplicado" to duplicate("bonds"),
            "statuses petId duplicado" to duplicate("statuses"),
            "treasures emoji duplicado" to duplicate("treasures"),
            "equippedCosmetics petId duplicado" to duplicate("equippedCosmetics"),
            "dailyTasks id duplicado" to { p ->
                val array: JSONArray = p.getJSONArray("dailyTasks")
                val copy = JSONObject(array.getJSONObject(0).toString()).put("dayKey", "2026-12-14")
                array.put(copy)
            },
            "dailyTasks misma mascota/día/tarea con otro id" to { p ->
                val array: JSONArray = p.getJSONArray("dailyTasks")
                val copy = JSONObject(array.getJSONObject(0).toString()).put("id", "otro-id")
                array.put(copy)
            },
        )
        for ((name, mutate) in mutations) {
            assertNull("Debe rechazar: $name", decodeAfter(mutate))
        }
    }

    @Test
    fun `rejects malformed day keys, task ids and identifiers`() {
        val mutations: List<Pair<String, (JSONObject) -> Unit>> = listOf(
            "taskId desconocido" to { p -> p.firstOf("dailyTasks").put("taskId", "sleep") },
            "dayKey de tarea inválido" to { p -> p.firstOf("dailyTasks").put("dayKey", "2026-02-30") },
            "dayKey de tarea vacío" to { p -> p.firstOf("dailyTasks").put("dayKey", "") },
            "dailyTasks id vacío" to { p -> p.firstOf("dailyTasks").put("id", "") },
            "bond lastCheckInDay no ISO" to { p -> p.firstOf("bonds").put("lastCheckInDay", "ayer") },
            "bond lastDailyCompletionDay no ISO" to { p ->
                p.firstOf("bonds").put("lastDailyCompletionDay", "2026-13-01")
            },
            "bond lastTreasureGiftDay no ISO" to { p -> p.firstOf("bonds").put("lastTreasureGiftDay", "15/12/2026") },
            "journal id vacío" to { p -> p.firstOf("journal").put("id", " ") },
            "journal kind vacío" to { p -> p.firstOf("journal").put("kind", "") },
            "finalCollectorPetId desconocido" to { p ->
                p.getJSONObject("treasureCollection").put("finalCollectorPetId", "fantasma")
            },
            "selectedPet con minúsculas" to { p -> p.put("selectedPet", "moki") },
            "home petId con mayúsculas" to { p -> p.firstOf("homes").put("petId", "MOKI") },
        )
        for ((name, mutate) in mutations) {
            assertNull("Debe rechazar: $name", decodeAfter(mutate))
        }
    }

    @Test
    fun `normalizes defensive enums, long names and stale references`() {
        val decoded = decodeAfter { payload ->
            payload.put("userName", "u".repeat(40))
            payload.firstOf("homes").apply {
                put("nickname", "n".repeat(40))
                put("environment", "SPACE")
                put("favoriteObject", "no_such_object")
                put("desktopObject", "no_such_object")
                put("selectedTreasureId", "no_such_treasure")
            }
            payload.firstOf("statuses").apply {
                put("mood", "ANGRY")
                put("condition", "DEAD")
            }
        }
        val backup = requireNotNull(decoded)
        val home = backup.homes.single()
        assertEquals(ProgressBackupLimits.MAX_NICKNAME, home.nickname.length)
        assertEquals("COZY", home.environment)
        assertEquals("", home.favoriteObject)
        assertEquals("", home.desktopObject)
        assertNull(home.selectedTreasureId)
        assertEquals(ProgressBackupLimits.MAX_NICKNAME, backup.userName?.length)
        assertEquals("HAPPY", backup.statuses.single().mood)
        assertEquals("HEALTHY", backup.statuses.single().condition)

        val knownButNotDiscovered = decodeAfter { payload ->
            payload.firstOf("homes").put("selectedTreasureId", "lucky_bone")
        }
        assertNotNull(knownButNotDiscovered)
        assertNull(knownButNotDiscovered?.homes?.single()?.selectedTreasureId)

        val hidden = decodeAfter { payload ->
            payload.firstOf("homes").put("selectedTreasureId", "")
        }
        assertNotNull(hidden)
        assertEquals("", hidden?.homes?.single()?.selectedTreasureId)

        val discovered = decodeAfter { payload ->
            payload.firstOf("homes").put("selectedTreasureId", "travelling_coin")
        }
        assertEquals("travelling_coin", discovered?.homes?.single()?.selectedTreasureId)
    }

    @Test
    fun `normalizes collection state and drops stale completion fields`() {
        val incomplete = decodeAfter { payload ->
            payload.getJSONObject("treasureCollection").apply {
                put("lastRewardedMilestone", 0)
                put("completedAt", 1_234L)
                put("finalCollectorPetId", "moki")
            }
        }
        assertNotNull(incomplete)
        assertEquals(0, incomplete?.treasureCollection?.lastRewardedMilestone)
        assertEquals(0L, incomplete?.treasureCollection?.completedAt)
        assertEquals("", incomplete?.treasureCollection?.finalCollectorPetId)

        // 19 tesoros descubiertos en la copia: el hito se eleva a 19 y se conserva la finalización.
        val catalogEmojis = com.pixelpals.app.feature.treasure.TreasureCatalog.all.map { it.emoji }
        val complete = decodeAfter { payload ->
            payload.put(
                "treasures",
                JSONArray(catalogEmojis.map { emoji ->
                    JSONObject()
                        .put("emoji", emoji).put("count", 1).put("totalFound", 1)
                        .put("firstFoundAt", 10L).put("lastFoundAt", 20L)
                }),
            )
            payload.getJSONObject("treasureCollection").apply {
                put("lastRewardedMilestone", 15)
                put("completedAt", 1_234L)
                put("finalCollectorPetId", "moki")
            }
        }
        assertNotNull(complete)
        assertEquals(19, complete?.treasureCollection?.lastRewardedMilestone)
        assertEquals(1_234L, complete?.treasureCollection?.completedAt)
        assertEquals("moki", complete?.treasureCollection?.finalCollectorPetId)
    }

    @Test
    fun `rejects more than MAX_ROWS rows`() {
        val payload = payloadOf(ProgressBackupCodec.encode(sample()))
        val journal = JSONArray()
        repeat(ProgressBackupLimits.MAX_ROWS + 1) { index ->
            journal.put(
                JSONObject()
                    .put("id", "journal:$index").put("petId", "moki")
                    .put("kind", "care").put("detail", "feed").put("occurredAt", index.toLong()),
            )
        }
        payload.put("journal", journal)
        assertNull(ProgressBackupCodec.decode(rewrap(payload)))
    }
}
