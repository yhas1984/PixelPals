package com.pixelpals.app.core.visuals

import com.pixelpals.app.core.domain.PetType

/** A legacy on/off flag always refers to the same garment, regardless of catalogue order. */
internal class WardrobeIndex<T : Any>(
    all: Collection<T>,
    legacy: Collection<T>,
    val species: (T) -> PetType,
    val product: (T) -> String,
) {
    private val byProduct = all.associateBy(product)
    private val bySpecies = all.groupBy(species)
    private val defaults = legacy.associateBy(species)

    init {
        require(byProduct.size == all.size && byProduct.keys.none { it.isBlank() || it == ORIGINAL })
        require(legacy.size == defaults.size && legacy.all { byProduct[product(it)] == it })
        require(bySpecies.keys == defaults.keys)
    }

    fun allFor(pet: PetType): List<T> = bySpecies[pet].orEmpty()
    fun legacyFor(pet: PetType?): T? = pet?.let(defaults::get)
    fun find(id: String?): T? = id?.let(byProduct::get)
    fun resolve(pet: PetType, id: String?): T? = find(id)?.takeIf { species(it) == pet }

    /** Absent data (old backups) and unknown IDs leave the local wardrobe untouched. */
    fun restore(pet: PetType, id: String?, local: T?, owned: (T) -> Boolean): T? {
        if (id == ORIGINAL) return null
        return resolve(pet, id)?.takeIf(owned) ?: local
    }

    companion object {
        const val ORIGINAL = "original"
    }
}
