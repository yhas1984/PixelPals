package com.pixelpals.app.data.prefs

import android.content.Context
import android.content.SharedPreferences
import com.pixelpals.app.data.catalog.CosmeticCatalog
import com.pixelpals.app.data.catalog.CosmeticEffect
import com.pixelpals.app.data.catalog.CosmeticEquipment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal class CosmeticPreferences(private val context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("pixelpals_cosmetics", Context.MODE_PRIVATE)

    /** Old installations stored either effect under petId. Migrate by type on the next edit. */
    fun read(petId: String): CosmeticEquipment {
        // Atomic in-memory snapshot. Rendering never waits for a writer's disk flush.
        val entries = prefs.all
        fun item(key: String) = (entries[key] as? String)?.let { CosmeticCatalog.findById(context, it) }
        val primary = item(petId)
        val tint = item("$petId.tint")
        var result = CosmeticEquipment()
        if (primary != null && primary.effect !is CosmeticEffect.TouchEffect &&
            primary.effect !is CosmeticEffect.TrailEffect) result = result.equip(primary)
        val touch = item("$petId.touch")
        val trail = item("$petId.trail")
        if (touch?.effect is CosmeticEffect.TouchEffect) result = result.equip(touch)
        if (trail?.effect is CosmeticEffect.TrailEffect) result = result.equip(trail)
        if (tint?.effect is CosmeticEffect.TintEffect) result = result.equip(tint)
        return result
    }

    suspend fun update(petId: String, change: (CosmeticEquipment) -> CosmeticEquipment) = save {
        putEquipment(petId, change(read(petId)))
    }

    suspend fun restore(entries: Map<String, CosmeticEquipment>) = save {
        clear()
        entries.forEach { (petId, equipment) -> putEquipment(petId, equipment) }
    }

    // Both the store and backup manager can edit the same file. Finish the write before
    // announcing success, even if the caller closes the screen immediately afterwards.
    private suspend fun save(change: SharedPreferences.Editor.() -> Unit) =
        withContext(Dispatchers.IO + NonCancellable) {
            writer.withLock {
                check(prefs.edit().apply(change).commit()) { "Could not persist cosmetic selection" }
            }
        }

    private companion object {
        val writer = Mutex()
    }

    private fun SharedPreferences.Editor.putEquipment(petId: String, value: CosmeticEquipment): SharedPreferences.Editor =
        putString(petId, value.animated?.id).putString("$petId.tint", value.tint?.id)
            .putString("$petId.touch", value.touch?.id).putString("$petId.trail", value.trail?.id)
}
