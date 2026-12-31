package com.pixelpals.app.data.backup

import com.pixelpals.app.core.stage.PetGrowthState
import com.pixelpals.app.core.care.scene.CareSceneOrigin
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.feature.home.CompanionEmotion
import com.pixelpals.app.feature.home.EmotionalState
import com.pixelpals.app.core.stage.ChildhoodActivity
import com.pixelpals.app.core.stage.PetStage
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest

class ProgressBackupCodecTest {
    @Test fun roomThemesExportOnlyTheChoiceAndAreOptionalForLegacyHomes() {
        val themes = listOf(RoomThemeBackup("ginger", "room_conservatory"), RoomThemeBackup("lumi", "original"))
        val text = ProgressBackupCodec.encode(sample().copy(roomThemes = themes))
        assertEquals(themes, requireNotNull(ProgressBackupCodec.decode(text)).roomThemes)
        val payload = payloadOf(text)
        val row = payload.getJSONArray("roomThemes").getJSONObject(0)
        assertEquals(setOf("petId", "productId"), row.keys().asSequence().toSet())
        payload.put("version", 2)
        assertNull(requireNotNull(ProgressBackupCodec.decode(rewrap(payload))).roomThemes)
        assertFalse(payloadOf(ProgressBackupCodec.encode(sample())).has("roomThemes"))
    }

    @Test fun duplicateThemeChoicesInvalidSpeciesAndEmptyIdsAreRejected() {
        val choice = RoomThemeBackup("ginger", "room_conservatory")
        for (invalid in listOf(choice.copy(productId = "original"), choice.copy(petId = "wallet"),
            choice.copy(petId = "lumi", productId = " "))) {
            val text = ProgressBackupCodec.encode(sample().copy(roomThemes = listOf(choice, invalid)))
            assertNull(ProgressBackupCodec.decode(text))
        }
    }

    @Test fun optionalWardrobeRowsKeepOnlyTheSelectionAndRespectOlderBackups() {
        val looks = listOf(EquippedLookBackup("corgi", "look_corgi_explorer"),
            EquippedLookBackup("patito", "original"))
        val text = ProgressBackupCodec.encode(sample().copy(equippedLooks = looks))
        assertEquals(looks, requireNotNull(ProgressBackupCodec.decode(text)).equippedLooks)
        val payload = payloadOf(text)
        val row = payload.getJSONArray("equippedLooks").getJSONObject(0)
        assertEquals(setOf("petId", "productId"), row.keys().asSequence().toSet())
        payload.put("version", 2)
        assertNull(requireNotNull(ProgressBackupCodec.decode(rewrap(payload))).equippedLooks)
        assertNull(requireNotNull(ProgressBackupCodec.decode(ProgressBackupCodec.encode(sample()))).equippedLooks)
    }

    @Test fun duplicateWardrobeRowsInvalidSpeciesAndEmptyProductsRejectTheFile() {
        val row = EquippedLookBackup("corgi", "look_corgi_explorer")
        for (items in listOf(listOf(row, row.copy(productId = "original")), listOf(row.copy(petId = "wallet")),
            listOf(row.copy(productId = " ")), listOf(row.copy(productId = "a".repeat(501))))) {
            assertNull(ProgressBackupCodec.decode(ProgressBackupCodec.encode(sample().copy(equippedLooks = items))))
        }
    }

    @Test fun motionOnlyAndMixedCosmeticsRoundTripWithoutDuplicatingThePrimaryItem() {
        val rows = listOf(
            EquippedCosmeticBackup("lumi", "touch_ripple", trailId = "trail_honey"),
            EquippedCosmeticBackup("ginger", "aura_prism", "tint_golden", "touch_bloom", "trail_comet"),
            EquippedCosmeticBackup("corgi", "trail_honey"),
        )
        val encoded = ProgressBackupCodec.encode(sample().copy(equippedCosmetics = rows))
        assertEquals(rows, requireNotNull(ProgressBackupCodec.decode(encoded)).equippedCosmetics)
    }

    @Test fun onlyLiveEmotionsSurviveAndOlderFormatsStartNeutral() {
        val now = sample().exportedAt
        val recent = EmotionalState(PetType.CORGI, CompanionEmotion.EXCITED,
            CareSceneOrigin.ROOM, .8f, now - 240_000L, "play-1")
        val snapshot = sample().copy(emotions = listOf(recent,
            recent.copy(pet = PetType.GINGER, startedAt = now - 3_600_000L),
            recent.copy(pet = PetType.LUMI, startedAt = now + 1)))
        val encoded = ProgressBackupCodec.encode(snapshot)
        assertEquals(listOf(recent), requireNotNull(ProgressBackupCodec.decode(encoded)).emotions)
        val payload = payloadOf(encoded)
        assertEquals(1, payload.getJSONArray("emotions").length())
        payload.put("version", 2)
        assertTrue(requireNotNull(ProgressBackupCodec.decode(rewrap(payload))).emotions.isEmpty())
        val legacy = ProgressBackupCodec.encode(sample())
        assertTrue(requireNotNull(ProgressBackupCodec.decode(legacy)).emotions.isEmpty())
    }

    @Test fun onePendingEmotionPerPetRoundTripsAcrossFourGroups() {
        val backup = sample()
        val states = PetType.entries.filter(CompanionEmotion::supports).map {
            EmotionalState(it, CompanionEmotion.CURIOUS, CareSceneOrigin.OVERLAY, .85f,
                backup.exportedAt - 60_000L, "explore-$it")
        }
        assertEquals(12, states.size)
        assertEquals(states, requireNotNull(ProgressBackupCodec.decode(
            ProgressBackupCodec.encode(backup.copy(emotions = states)))).emotions)
    }

    @Test fun duplicateEmotionsCannotBeAssignedToOneCompanion() {
        val recent = EmotionalState(PetType.GINGER, CompanionEmotion.CLOSE, CareSceneOrigin.OVERLAY,
            1f, sample().exportedAt, "pet-1")
        val encoded = ProgressBackupCodec.encode(sample().copy(emotions = listOf(recent, recent)))
        assertNull(ProgressBackupCodec.decode(encoded))
    }

    private fun sample() = ProgressBackup(
        exportedAt = 1_700_000_000_000,
        selectedPet = "MOKI",
        homes = listOf(CompanionHomeEntity("moki", nickname = "Moki \"el valiente\"", adoptedAt = 123)),
        journal = listOf(CompanionJournalEntity("adopt:moki", "moki", "adoption", "meadow", 60)),
        bonds = listOf(
            PetBondEntity("wallet", softCurrency = 380),
            PetBondEntity("moki", bondPoints = 42, softCurrency = 99),
        ),
        statuses = listOf(
            PetStatusEntity(
                petId = "moki", health = 80, energy = 70, satiety = 60, hygiene = 50,
                mood = "HAPPY", lastUpdatedAt = 10, lastInteractionAt = 11,
            ),
        ),
        dailyTasks = listOf(
            DailyTaskStateEntity("daily:2026-12-15:feed", "moki", "feed", "2026-12-15", 100, 5),
        ),
        treasures = listOf(TreasureItem("🪙", 1, 100, 200, 2)),
        treasureCollection = TreasureCollectionStateEntity(lastRewardedMilestone = 5),
        petProgress = PetProgressBackup(120, 30, 7, 1),
        userName = "Youssef",
        equippedCosmetics = listOf(EquippedCosmeticBackup("moki", "aura_stars")),
        growth = listOf(
            PetGrowthState("corgi", PetStage.BABY, careMask = 7, startedAt = 100, evolvedAt = 0),
            PetGrowthState("moki", PetStage.ADULT, careMask = 31, startedAt = 50, evolvedAt = 200),
        ),
    )

    @Test fun childhoodActivitySurvivesExportAndOldBackupsHaveNoInventedMemories() {
        val original = sample().copy(growth = listOf(PetGrowthState("ginger", PetStage.ADULT,
            31, 100, 1_000_000_000, ChildhoodActivity.PLAY)))
        val decoded = requireNotNull(ProgressBackupCodec.decode(ProgressBackupCodec.encode(original)))
        assertEquals(original.growth, decoded.growth)
        val legacy = requireNotNull(ProgressBackupCodec.decode(ProgressBackupCodec.encode(sample())))
        assertTrue(requireNotNull(legacy.growth).all { it.childhood == null })
    }

    @Test fun pairedEffectsRoundTripAlongsideOldSingleSelections() {
        val selected = listOf(
            EquippedCosmeticBackup("moki", "aura_stars", "tint_aqua"),
            EquippedCosmeticBackup("ginger", "tint_rose"),
            EquippedCosmeticBackup("lumi", "float_crown", "tint_mystic"),
        )
        val encoded = ProgressBackupCodec.encode(sample().copy(equippedCosmetics = selected))
        assertEquals(selected, requireNotNull(ProgressBackupCodec.decode(encoded)).equippedCosmetics)
        val payload = payloadOf(encoded)
        payload.getJSONArray("equippedCosmetics").getJSONObject(0).put("tintId", "aura_stars")
        assertNull(ProgressBackupCodec.decode(rewrap(payload)))
    }

    private fun payloadOf(encoded: String): JSONObject = JSONObject(encoded).getJSONObject("payload")

    private fun rewrap(payload: JSONObject): String {
        // The JVM org.json uses HashMap, so parse/reserialize before hashing to
        // mirror what the decoder sees. Android org.json preserves insertion order.
        val normalized = JSONObject(payload.toString())
        val checksum = MessageDigest.getInstance("SHA-256")
            .digest(normalized.toString().toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return JSONObject().put("checksum", checksum).put("payload", normalized).toString()
    }

    @Test
    fun `retired collectors lose only their attribution in completed v2 and v3 collections`() {
        val treasures = TreasureCatalog.all.map { TreasureItem(it.emoji, 1, 10, 20, 1) }
        for (collector in listOf("jelly", "nube_michi", "piru")) {
            val collection = TreasureCollectionStateEntity(
                lastRewardedMilestone = treasures.size,
                completedAt = 1234L,
                finalCollectorPetId = collector,
            )
            val backup = sample().copy(treasures = treasures, treasureCollection = collection)
            for (version in 2..3) {
                val payload = payloadOf(ProgressBackupCodec.encode(backup)).put("version", version)
                if (version == 2) payload.remove("growth")
                val decoded = requireNotNull(ProgressBackupCodec.decode(rewrap(payload))) { "$collector v$version" }
                assertEquals(collection.copy(finalCollectorPetId = ""), decoded.treasureCollection)
                assertEquals(treasures, decoded.treasures)
                assertEquals(backup.homes, decoded.homes)
            }
        }
    }

    @Test
    fun `journal export keeps the latest expedition per pet and destination within the cap`() {
        val expeditions = listOf(
            CompanionJournalEntity("old", "corgi", "expedition", "night", 1),
            CompanionJournalEntity("night", "corgi", "expedition", "night", 2),
            CompanionJournalEntity("forest", "corgi", "expedition", "forest", 3),
            CompanionJournalEntity("ginger", "ginger", "expedition", "night", 4),
            CompanionJournalEntity("unknown", "lumi", "expedition", "unknown", 5),
        )
        val visits = List(2_000) { CompanionJournalEntity("care:$it", "lumi", "care", "feed", 10L + it) }
        val recent = CompanionJournalEntity("recent", "lumi", "expedition", "meadow", 3000)
        val exported = (expeditions + visits + recent).forBackupExport()
        assertEquals(2_000, exported.size)
        assertEquals("recent", exported.first().id)
        assertEquals("care:4", exported[1_996].id)
        assertEquals(listOf("ginger", "forest", "night"), exported.takeLast(3).map { it.id })
        assertTrue(exported.zipWithNext().all { (first, second) -> first.occurredAt > second.occurredAt })
        val encoded = ProgressBackupCodec.encode(sample().copy(journal = exported))
        assertEquals(exported, ProgressBackupCodec.decode(encoded)?.journal)
    }

    @Test
    fun `round trip preserves earned progress and strips money`() {
        val encoded = ProgressBackupCodec.encode(sample())
        val decoded = requireNotNull(ProgressBackupCodec.decode(encoded))
        assertEquals(1, decoded.adoptedPets)
        assertEquals(sample().homes, decoded.homes)
        assertEquals(sample().journal, decoded.journal)
        assertEquals(sample().statuses, decoded.statuses)
        assertEquals(sample().dailyTasks, decoded.dailyTasks)
        assertEquals(sample().treasures, decoded.treasures)
        assertEquals(sample().treasureCollection, decoded.treasureCollection)
        assertEquals(sample().petProgress, decoded.petProgress)
        assertEquals("Youssef", decoded.userName)
        assertEquals(sample().equippedCosmetics, decoded.equippedCosmetics)
        assertEquals(sample().growth, decoded.growth)

        // Currency and the wallet row never travel.
        assertTrue(decoded.bonds.none { it.petId == ProgressBackup.WALLET_ID })
        assertEquals(listOf(PetBondEntity("moki", bondPoints = 42)), decoded.bonds)
        val payload = payloadOf(encoded)
        assertEquals(ProgressBackupCodec.VERSION, payload.getInt("version"))
        assertFalse(payload.has("coinOwnedProducts"))
        assertFalse(payload.has("placements"))
        assertFalse(payload.has("inventory"))
        assertEquals(1, payload.getJSONArray("bonds").length())
        assertEquals(0, payload.getJSONArray("bonds").getJSONObject(0).getInt("softCurrency"))
    }

    @Test
    fun `tampered or foreign files are rejected`() {
        val encoded = ProgressBackupCodec.encode(sample())
        assertNull(ProgressBackupCodec.decode(encoded.replace("Youssef", "Yousseg")))
        assertNull(ProgressBackupCodec.decode("{}"))
        assertNull(ProgressBackupCodec.decode("not json"))
    }

    @Test
    fun `legacy v1 files keep safe earned progress and drop money fields`() {
        val payload = payloadOf(ProgressBackupCodec.encode(sample()))
        payload.put("version", 1)
        payload.remove("treasureCollection")
        payload.remove("petProgress")
        payload.remove("userName")
        payload.remove("equippedCosmetics")
        val bonds: JSONArray = payload.getJSONArray("bonds")
        val perPetBond: JSONObject = bonds.getJSONObject(0)
        bonds.put(JSONObject(perPetBond.toString()).put("petId", "wallet").put("softCurrency", 777))
        perPetBond.put("softCurrency", 55)
        payload.put(
            "coinOwnedProducts",
            JSONArray().put(
                JSONObject()
                    .put("productId", "pet_lumi_premium").put("productType", "pet")
                    .put("source", "soft_currency").put("purchasedAt", 1)
            ),
        )
        val decoded = requireNotNull(ProgressBackupCodec.decode(rewrap(payload)))
        assertEquals(listOf(PetBondEntity("moki", bondPoints = 42)), decoded.bonds)
        assertEquals(sample().homes, decoded.homes)
        assertEquals(sample().treasures, decoded.treasures)
        assertEquals(TreasureCollectionStateEntity(), decoded.treasureCollection)
        assertNull(decoded.petProgress)
        assertNull(decoded.userName)
        assertNull(decoded.equippedCosmetics)
        assertNull(decoded.growth)
    }

    @Test
    fun `legacy v2 files do not invent a growth stage`() {
        val payload = payloadOf(ProgressBackupCodec.encode(sample()))
        payload.put("version", 2)
        payload.remove("growth")
        val decoded = requireNotNull(ProgressBackupCodec.decode(rewrap(payload)))
        assertNull(decoded.growth)
        assertEquals(sample().equippedCosmetics, decoded.equippedCosmetics)
    }

    @Test
    fun `current version ignores injected coin entitlements`() {
        val payload = payloadOf(ProgressBackupCodec.encode(sample()))
        payload.put(
            "coinOwnedProducts",
            JSONArray().put(
                JSONObject()
                    .put("productId", "pet_lumi_premium").put("productType", "pet")
                    .put("source", "soft_currency").put("purchasedAt", 1)
            ),
        )
        val decoded = requireNotNull(ProgressBackupCodec.decode(rewrap(payload)))
        assertEquals(sample().homes, decoded.homes)
        assertEquals(listOf(PetBondEntity("moki", bondPoints = 42)), decoded.bonds)
    }

    @Test
    fun `invalid or unsupported payloads are rejected`() {
        val base = payloadOf(ProgressBackupCodec.encode(sample()))
        fun rejects(mutate: (JSONObject) -> Unit) {
            val payload = JSONObject(base.toString())
            mutate(payload)
            assertNull(ProgressBackupCodec.decode(rewrap(payload)))
        }
        rejects { payload ->
            val treasures = payload.getJSONArray("treasures")
            treasures.put(JSONObject(treasures.getJSONObject(0).toString()).put("emoji", "💩"))
        }
        rejects { payload ->
            val treasures = payload.getJSONArray("treasures")
            treasures.put(JSONObject(treasures.getJSONObject(0).toString()))
        }
        rejects { payload ->
            val bonds = payload.getJSONArray("bonds")
            bonds.put(JSONObject(bonds.getJSONObject(0).toString()).put("petId", "wallet"))
        }
        rejects { payload -> payload.getJSONArray("treasures").getJSONObject(0).put("count", -1) }
        rejects { payload -> payload.put("version", 4) }
        rejects { payload -> payload.remove("treasureCollection") }
    }

    @Test
    fun `decoded backup is not authenticated by the checksum alone`() {
        val payload = payloadOf(ProgressBackupCodec.encode(sample()))
        payload.put("selectedPet", "CORGI")
        val decoded = ProgressBackupCodec.decode(rewrap(payload))
        assertNotNull(decoded)
        assertEquals("CORGI", decoded?.selectedPet)
    }

    @Test
    fun `older backups drop retired pets and fall back to the default selection`() {
        val payload = payloadOf(ProgressBackupCodec.encode(sample()))
        payload.put("selectedPet", "JELLY")
        val homes = payload.getJSONArray("homes")
        homes.put(JSONObject(homes.getJSONObject(0).toString()).put("petId", "jelly"))
        val bonds = payload.getJSONArray("bonds")
        bonds.put(JSONObject(bonds.getJSONObject(0).toString()).put("petId", "piru"))
        val statuses = payload.getJSONArray("statuses")
        statuses.put(JSONObject(statuses.getJSONObject(0).toString()).put("petId", "jelly"))
        val journal = payload.getJSONArray("journal")
        journal.put(JSONObject(journal.getJSONObject(0).toString()).put("id", "adopt:jelly").put("petId", "jelly"))
        val dailyTasks = payload.getJSONArray("dailyTasks")
        dailyTasks.put(JSONObject(dailyTasks.getJSONObject(0).toString())
            .put("id", "daily:2026-12-15:feed:jelly").put("petId", "jelly"))
        val cosmetics = payload.getJSONArray("equippedCosmetics")
        cosmetics.put(JSONObject(cosmetics.getJSONObject(0).toString()).put("petId", "jelly"))

        val decoded = requireNotNull(ProgressBackupCodec.decode(rewrap(payload)))
        assertEquals("CORGI", decoded.selectedPet)
        assertEquals(listOf("moki"), decoded.homes.map { it.petId })
        assertEquals(listOf("moki"), decoded.bonds.map { it.petId })
        assertEquals(listOf("moki"), decoded.statuses.map { it.petId })
        assertEquals(listOf("moki"), decoded.journal.map { it.petId })
        assertEquals(listOf("moki"), decoded.dailyTasks.map { it.petId })
        assertEquals(listOf("moki"), decoded.equippedCosmetics?.map { it.petId })
        assertTrue(decoded.homes.none { it.petId in RETIRED_PET_IDS })
    }

    @Test
    fun `unknown pets remain invalid in backups`() {
        val payload = payloadOf(ProgressBackupCodec.encode(sample()))
        val homes = payload.getJSONArray("homes")
        homes.getJSONObject(0).put("petId", "dragon")
        assertNull(ProgressBackupCodec.decode(rewrap(payload)))
    }
}
