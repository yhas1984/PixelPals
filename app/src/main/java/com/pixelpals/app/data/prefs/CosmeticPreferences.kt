package com.pixelpals.app.data.prefs

import com.pixelpals.app.data.catalog.CosmeticEffect
import android.content.Context
import android.content.SharedPreferences
import com.pixelpals.app.data.catalog.Cosmetic
import com.pixelpals.app.data.catalog.CosmeticCatalog
import com.pixelpals.app.data.catalog.CosmeticEquipment

internal class CosmeticPreferences(private val context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("pixelpals_cosmetics", Context.MODE_PRIVATE)

    /** Old installations stored either effect under petId. Migrate by type on the next edit. */
    fun read(petId: String): CosmeticEquipment = synchronized(prefs) {
        val primary: Cosmetic? = prefs.getString(petId, null)?.let { CosmeticCatalog.findById(context, it) }
        val tint: Cosmetic? = prefs.getString("$petId.tint", null)?.let { CosmeticCatalog.findById(context, it) }
        var result = CosmeticEquipment()
        if (primary != null) result = result.equip(primary)
        if (tint?.effect is CosmeticEffect.TintEffect) result = result.equip(tint)
        result
    }

    fun update(petId: String, change: (CosmeticEquipment) -> CosmeticEquipment): Unit = synchronized(prefs) {
        val next: CosmeticEquipment = change(read(petId))
        prefs.edit().putEquipment(petId, next).apply()
    }

    fun restore(entries: Map<String, CosmeticEquipment>): Unit = synchronized(prefs) {
        val editor: SharedPreferences.Editor = prefs.edit().clear()
        entries.forEach { (petId, equipment) -> editor.putEquipment(petId, equipment) }
        editor.apply()
    }

    private fun SharedPreferences.Editor.putEquipment(petId: String, value: CosmeticEquipment): SharedPreferences.Editor =
        putString(petId, value.animated?.id).putString("$petId.tint", value.tint?.id)
}
