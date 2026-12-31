package com.pixelpals.app.feature.home

import android.content.SharedPreferences
import android.graphics.Canvas
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.data.backup.RoomThemeBackup
import com.pixelpals.app.data.repository.CoinInventory
import com.pixelpals.app.data.repository.CoinQuote
import com.pixelpals.app.data.repository.CoinSpendResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Only the back wall and floor. Home retains the furniture, lighting, hit targets and characters. */
internal fun interface RoomWall {
    fun draw(canvas: Canvas, hour: Int, seconds: Float)
}

internal class RoomTheme(
    val product: String,
    val price: Int,
    @param:androidx.annotation.StringRes val title: Int = 0,
    /** Prepare all required assets before spending or changing the visible room. Null means unavailable. */
    private val prepare: suspend () -> RoomWall?,
) {
    suspend fun open(): RoomWall? = try {
        prepare()
    } catch (_: java.io.IOException) {
        null
    } catch (_: android.content.res.Resources.NotFoundException) {
        null
    }
}

/** Shared ownership, independent choice per home. Themes never occupy a placement slot. */
internal class RoomThemes(
    private val saved: SharedPreferences,
    private val inventory: CoinInventory,
    entries: List<RoomTheme>,
    private val migrateWallet: suspend () -> Unit,
) {
    private val offers = entries.associateBy { it.product }

    init {
        require(offers.size == entries.size && entries.all {
            it.price > 0 && it.product.startsWith("room_") && it.product.length > 5
        })
    }

    private fun key(pet: PetType) = pet.name.lowercase()
    private fun selected(pet: PetType) = saved.getString(key(pet), null)

    suspend fun purchase(product: String, quote: CoinQuote): CoinSpendResult {
        val offer = offers[product] ?: return CoinSpendResult.Failure("theme")
        inventory.existing(product, TYPE)?.let { return it }
        if (offer.open() == null) return CoinSpendResult.Failure("artwork")
        migrateWallet()
        return inventory.purchase(product, TYPE, offer.price, quote, requireMatchingType = true)
    }

    suspend fun owned(): Set<String> =
        offers.keys.filterTo(linkedSetOf()) { inventory.owns(it, TYPE) }

    suspend fun current(pet: PetType): RoomTheme? {
        val offer = offers[selected(pet)] ?: return null
        return offer.takeIf { inventory.owns(it.product, TYPE) }
    }

    suspend fun load(pet: PetType): RoomWall? {
        val offer = current(pet) ?: return null
        val wall = offer.open() ?: return null
        // Asset preparation may suspend across another selection or an inventory refresh.
        return wall.takeIf { inventory.owns(offer.product, TYPE) && selected(pet) == offer.product }
    }

    /** Reject a late completion after the user chose another wall. Null restores the free environment. */
    suspend fun select(pet: PetType, expected: String?, product: String?): Boolean {
        val previous = selected(pet)
        // The shelf shows the free room if the saved ID is no longer available or owned.
        // Let an explicit choice replace that orphan, but never silently clear it during recovery.
        if (previous != expected && (expected != null || product == null || previous == null ||
                (previous in offers && inventory.owns(previous, TYPE)))) return false
        if (product != null) {
            val offer = offers[product] ?: return false
            if (!inventory.owns(product, TYPE) || offer.open() == null || !inventory.owns(product, TYPE)) return false
        }
        return withContext(Dispatchers.IO) {
            synchronized(saved) {
                if (selected(pet) != previous) return@synchronized false
                if (previous == product) return@synchronized true
                if (saved.edit().putString(key(pet), product).commit()) return@synchronized true
                // SharedPreferences can publish an in-memory value even if the disk write fails.
                saved.edit().putString(key(pet), previous).apply()
                false
            }
        }
    }

    suspend fun snapshot(): List<RoomThemeBackup>? {
        if (offers.keys.none { inventory.owns(it, TYPE) }) return null
        return PetType.entries.mapNotNull { pet ->
            val id = selected(pet)
            when {
                id == null -> RoomThemeBackup(key(pet), ORIGINAL)
                id in offers && inventory.owns(id, TYPE) -> RoomThemeBackup(key(pet), id)
                else -> null
            }
        }
    }

    suspend fun restore(rows: List<RoomThemeBackup>?) {
        if (rows.isNullOrEmpty() || offers.isEmpty()) return
        for (row in rows) {
            val pet = PetType.entries.firstOrNull { key(it) == row.petId } ?: continue
            val product = row.productId.takeUnless { it == ORIGINAL }
            val local = selected(pet)
            if (product == local || (product == null && current(pet) == null)) continue
            select(pet, local, product)
        }
    }

    companion object {
        private const val TYPE = "room_theme"
        private const val ORIGINAL = "original"
        // Only approved artwork belongs here. The H01 study is supplied by the instrumentation APK.
        val catalogue: List<RoomTheme> = emptyList()
        fun find(product: String) = catalogue.firstOrNull { it.product == product }
    }
}
