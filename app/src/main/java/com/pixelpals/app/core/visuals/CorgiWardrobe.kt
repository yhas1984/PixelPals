package com.pixelpals.app.core.visuals

import android.content.Context
import com.pixelpals.app.core.domain.PetType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal object CorgiWardrobe : LookSlot(PetType.CORGI)
internal object GingerWardrobe : LookSlot(PetType.GINGER)
internal object LumiWardrobe : LookSlot(PetType.LUMI)
internal object MokiWardrobe : LookSlot(PetType.MOKI)
internal object TaroWardrobe : LookSlot(PetType.TARO)

/** A direct switch between two owned outfits emits a single, exact product. */
internal abstract class LookSlot(private val pet: PetType) {
    private val current = MutableStateFlow<PetLook?>(null)
    val selection = current.asStateFlow()

    @Synchronized fun restore(context: Context) {
        current.value = PetLook.storage.read(WardrobeStorage.preferences(context), pet)
    }

    @Synchronized fun save(context: Context, look: PetLook, enabled: Boolean) {
        require(look.pet == pet)
        PetLook.storage.save(WardrobeStorage.preferences(context), look, enabled)
        // Removing a garment after a switch may have been ignored by storage.
        restore(context)
    }
}
