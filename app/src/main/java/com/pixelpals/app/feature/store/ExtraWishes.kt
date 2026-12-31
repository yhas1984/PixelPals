package com.pixelpals.app.feature.store

import android.content.Context
import android.os.Bundle
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.data.catalog.Cosmetic
import com.pixelpals.app.navigation.StoreSection

/** Restore by row identity. Prices and the number of unowned cards can change while away. */
internal data class ExtraPosition(
    val type: ExtraType,
    val collection: ExtraCollection,
    val row: String,
    val topDp: Int,
)

/** Local bookmarks only. No wallet reservation or entitlement is represented by this preference. */
internal class ExtraWishes(context: Context) {
    private val saved = context.getSharedPreferences("store_wishes", Context.MODE_PRIVATE)

    val rotation: Int by lazy {
        saved.getInt("rotation", -1).takeIf { it >= 0 } ?: kotlin.random.Random.nextInt(6).also {
            saved.edit().putInt("rotation", it).apply()
        }
    }

    fun list(state: StoreUiState): List<String> {
        val allowed = state.cosmetics.filter { !it.retired && it.coinPrice != null &&
            it.productId !in state.ownedCosmeticIds }.mapTo(hashSetOf()) { it.id }
        return read(state.selectedPet).filter { it in allowed }
    }

    /** Trial preferences are independent of growth and selection, including across recreation. */
    fun remember(pet: PetType, item: Cosmetic, preview: Bundle) {
        if (preview.getString("id") != item.id || preview.getString("pet") != pet.name) return
        val age = PetStage.entries.find { it.name == preview.getString("age") } ?: return
        val key = "${pet.name}/${item.id}"
        saved.edit().putString("$key/age", age.name).putBoolean("$key/desktop", preview.getBoolean("desktop")).apply()
    }

    fun trial(pet: PetType, item: Cosmetic): Bundle? {
        val key = "${pet.name}/${item.id}"
        val age = PetStage.entries.find { it.name == saved.getString("$key/age", null) } ?: return null
        return Bundle().apply {
            putString("pet", pet.name)
            putString("id", item.id)
            putString("age", age.name)
            putBoolean("desktop", saved.getBoolean("$key/desktop", false))
        }
    }

    fun bought(item: Cosmetic) {
        val edit = saved.edit()
        for (pet in PetType.entries) {
            val existing = read(pet)
            if (saved.getString(returnKey(pet), null) == item.id) clearReturn(pet, edit)
            if (item.id in existing) edit.putString(pet.name, existing.filterNot { it == item.id }.joinToString("|"))
            val key = "${pet.name}/${item.id}"
            edit.remove("$key/age").remove("$key/desktop")
        }
        edit.apply()
    }

    fun toggle(pet: PetType, item: Cosmetic): Boolean {
        val wishes = read(pet).toMutableList()
        val added = !wishes.remove(item.id)
        if (added) wishes.add(0, item.id) else returned(pet, item.id)
        saved.edit().putString(pet.name, wishes.joinToString("|")).apply()
        return added
    }

    private fun returnKey(pet: PetType) = "return/${pet.name}"

    /** This navigation hint survives an interrupted reward. It never grants or reserves an item. */
    fun rememberReturn(pet: PetType, id: String, position: ExtraPosition? = null) {
        val key = returnKey(pet)
        val edit = saved.edit()
        clearReturn(pet, edit)
        edit.putString(key, id).putString("lastReturnPet", pet.name)
        if (position != null) {
            edit.putString("$key/type", position.type.name)
                .putString("$key/collection", position.collection.name)
                .putString("$key/row", position.row)
                .putInt("$key/topDp", position.topDp)
        }
        edit.apply()
    }

    private fun clearReturn(pet: PetType, edit: android.content.SharedPreferences.Editor) {
        val key = returnKey(pet)
        edit.remove(key).remove("$key/type").remove("$key/collection").remove("$key/row").remove("$key/topDp")
        if (saved.getString("lastReturnPet", null) == pet.name) edit.remove("lastReturnPet")
    }

    fun returned(pet: PetType, id: String) {
        if (saved.getString(returnKey(pet), null) != id) return
        val edit = saved.edit()
        clearReturn(pet, edit)
        edit.apply()
    }

    fun position(pet: PetType, id: String): ExtraPosition? {
        val key = returnKey(pet)
        if (saved.getString(key, null) != id) return null
        val type = ExtraType.entries.find { it.name == saved.getString("$key/type", null) } ?: return null
        val collection = ExtraCollection.entries.find { it.name == saved.getString("$key/collection", null) } ?: return null
        val row = saved.getString("$key/row", null) ?: return null
        return ExtraPosition(type, collection, row, saved.getInt("$key/topDp", 0))
    }

    /** Only an explicit trip to Coins may suggest returning to another pet. Never use its wishlist. */
    fun previous(state: StoreUiState): CoinItemGoal? {
        val name = saved.getString("lastReturnPet", null) ?: return null
        val pet = PetType.entries.find { it.name == name } ?: return null
        if (pet == state.selectedPet || state.lockedPremiumPets.any { it.petType == pet }) return null
        val id = pending(state, pet) ?: return null
        return CoinItemGoal(id, StoreSection.COSMETICS, pet)
    }

    private fun pending(state: StoreUiState, pet: PetType): String? =
        saved.getString(returnKey(pet), null)?.takeIf { id ->
            state.cosmetics.any { it.id == id && !it.retired && it.coinPrice != null &&
                it.productId !in state.ownedCosmeticIds }
        }

    fun goal(state: StoreUiState): CoinItemGoal? {
        // An interrupted trip to Coins belongs to one item. If the offer is temporarily
        // unavailable, hide its return action without redirecting the user to another wish.
        val id = if (saved.contains(returnKey(state.selectedPet))) {
            pending(state, state.selectedPet)
        } else {
            list(state).firstOrNull()
        } ?: return null
        return CoinItemGoal(id, StoreSection.COSMETICS, state.selectedPet)
    }

    private fun read(pet: PetType): List<String> =
        saved.getString(pet.name, null)?.split('|')?.filter { it.isNotBlank() }.orEmpty()
}
