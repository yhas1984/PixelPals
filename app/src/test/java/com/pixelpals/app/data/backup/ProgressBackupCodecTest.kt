package com.pixelpals.app.data.backup

import com.pixelpals.app.database.CompanionHomeEntity
import com.pixelpals.app.database.OwnedProductEntity
import com.pixelpals.app.database.PetBondEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProgressBackupCodecTest {
    private fun sample() = ProgressBackup(
        exportedAt = 1_700_000_000_000,
        selectedPet = "MOKI",
        homes = listOf(CompanionHomeEntity("moki", nickname = "Moki \"el valiente\"", adoptedAt = 123)),
        placements = emptyList(),
        inventory = emptyList(),
        journal = emptyList(),
        bonds = listOf(PetBondEntity("wallet", softCurrency = 380), PetBondEntity("moki", bondPoints = 42)),
        statuses = emptyList(),
        dailyTasks = emptyList(),
        treasures = emptyList(),
        coinOwnedProducts = listOf(OwnedProductEntity("pet_diablillo_premium", "pet", "soft_currency", 99)),
    )

    @Test
    fun `round trip preserves progress`() {
        val decoded = ProgressBackupCodec.decode(ProgressBackupCodec.encode(sample()))
        assertEquals(sample(), decoded)
        assertEquals(380, decoded?.coins)
        assertEquals(1, decoded?.adoptedPets)
    }

    @Test
    fun `tampered or foreign files are rejected`() {
        val encoded = ProgressBackupCodec.encode(sample())
        assertNull(ProgressBackupCodec.decode(encoded.replace("380", "99999")))
        assertNull(ProgressBackupCodec.decode("{}"))
        assertNull(ProgressBackupCodec.decode("not json"))
    }

    @Test
    fun `restoring keeps only the wallet balance`() {
        // Legacy per-pet balances in a backup must not be restored: after
        // clearing data the wallet migration flag is gone and would sum
        // them into the wallet again (628 restored became 928 in store).
        val legacy = sample().copy(
            bonds = listOf(
                PetBondEntity("wallet", softCurrency = 628),
                PetBondEntity("corgi", bondPoints = 59, softCurrency = 300),
            ),
        )
        val normalized = legacy.normalizedBonds()
        assertEquals(628, normalized.first { it.petId == "wallet" }.softCurrency)
        assertEquals(0, normalized.first { it.petId == "corgi" }.softCurrency)
        assertEquals(59, normalized.first { it.petId == "corgi" }.bondPoints)
    }

    @Test
    fun `play entitlements cannot travel in a backup`() {
        val forged = sample().copy(
            coinOwnedProducts = listOf(OwnedProductEntity("pet_lumi_premium", "pet", "billing", 99)),
        )
        assertNull(ProgressBackupCodec.decode(ProgressBackupCodec.encode(forged)))
    }
}
