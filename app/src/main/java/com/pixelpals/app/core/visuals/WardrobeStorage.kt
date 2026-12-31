package com.pixelpals.app.core.visuals

import android.content.Context
import android.content.SharedPreferences
import com.pixelpals.app.core.domain.PetType

/** One permanent product per pet. Both ages and all animation families share this selection. */
internal class WardrobeStorage<T : Any>(private val index: WardrobeIndex<T>) {
    private val slots = PetType.entries.associateWith { "product/${it.name}" }
    private val oldKeys = PetType.entries.mapNotNull { pet ->
        index.legacyFor(pet)?.let { pet to index.product(it).removePrefix("look_") }
    }.toMap()

    fun read(prefs: SharedPreferences, pet: PetType): T? {
        val id = prefs.getString(slots.getValue(pet), null)
        if (id != null) return index.resolve(pet, id)
        val old = oldKeys[pet] ?: return null
        return index.legacyFor(pet)?.takeIf { prefs.getBoolean(old, false) }
    }

    /** Only materialize an existing legacy selection after checking this device's inventory. */
    @Synchronized
    fun migrate(prefs: SharedPreferences, owned: Set<String>) {
        var changes: SharedPreferences.Editor? = null
        for ((pet, old) in oldKeys) {
            val slot = slots.getValue(pet)
            if (prefs.contains(slot) || !prefs.getBoolean(old, false)) continue
            val product = index.product(checkNotNull(index.legacyFor(pet)))
            if (product in owned) {
                changes = (changes ?: prefs.edit()).putString(slot, product)
            }
        }
        // A failed migration can retry on a subsequent load. The old flag remains intact.
        changes?.apply()
    }

    /** Called after validating ownership and artwork. A late removal of A cannot remove B. */
    @Synchronized
    fun save(prefs: SharedPreferences, item: T, enabled: Boolean) {
        val pet = index.species(item)
        val product = index.product(item)
        require(index.resolve(pet, product) == item)
        val slot = slots.getValue(pet)
        val old = oldKeys.getValue(pet)
        val previousId = prefs.getString(slot, null)
        val previousFlag = prefs.getBoolean(old, false)
        if (!enabled && read(prefs, pet) != item) return
        val id = if (enabled) product else WardrobeIndex.ORIGINAL
        val legacyEnabled = enabled && item == index.legacyFor(pet)
        // Keep the flag available to earlier builds, in the same commit as the exact product.
        if (!prefs.edit().putString(slot, id).putBoolean(old, legacyEnabled).commit()) {
            prefs.edit().putString(slot, previousId).putBoolean(old, previousFlag).apply()
            error("wardrobe")
        }
    }

    companion object {
        fun preferences(context: Context): SharedPreferences =
            context.getSharedPreferences("pixelpals_wardrobe", Context.MODE_PRIVATE)
    }
}
