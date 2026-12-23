package com.pixelpals.app.feature.home

import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.database.HomeDecorationEntity
import kotlin.math.abs

/** A real grid object and a clear spot beside it. The actor turns before inspecting it. */
internal data class RoomDiscovery(
    val item: HomeDecorationEntity,
    val standX: Float,
    val floorY: Float,
    val facesLeft: Boolean,
) {
    val fraction: Float get() = (standX - 140f) / 720f

    companion object {
        fun accepts(pet: PetType, placement: HomeDecorationEntity): Boolean =
            CompanionBond.supports(pet) && placement.petId == pet.name.lowercase() &&
                HomeGrid.isValid(placement.column, placement.row) &&
                DecorationCatalog.find(placement.decorationId)?.explorable == true

        /** Avoid standing inside another object on the same row, then prefer the shorter walk. */
        fun beside(item: HomeDecorationEntity, placements: List<HomeDecorationEntity>,
                   startX: Float, stage: PetStage): RoomDiscovery {
            val center: Float = HomeGrid.centerX(item.column)
            val gap: Float = if (stage == PetStage.BABY) 164f else 185f
            val left: Float = center - gap
            val right: Float = center + gap
            fun cost(x: Float): Float {
                if (x !in 140f..860f) return Float.POSITIVE_INFINITY
                val occupied: Boolean = placements.any {
                    it.petId == item.petId && it.row == item.row && abs(HomeGrid.centerX(it.column) - x) < 133f
                }
                return abs(startX - x) + if (occupied) 800f else 0f
            }
            val stand: Float = if (cost(left) <= cost(right)) left else right
            val crowded: Boolean = cost(stand) >= 800f
            val floor: Float = HomeGrid.centerY(item.row) + if (crowded) 82f else 53f
            return RoomDiscovery(item, stand, floor.coerceIn(430f, 680f), stand > center)
        }

        /** Each visit gets a fresh target. A previously visited item cannot monopolize the room. */
        fun choose(pet: PetType, items: List<HomeDecorationEntity>, previous: String?,
                   favorite: String?, night: Boolean, roll: Float): HomeDecorationEntity? {
            val valid: List<HomeDecorationEntity> = items.filter { accepts(pet, it) }
            val choices: List<HomeDecorationEntity> = if (valid.size < 2) valid else valid.filter { it.decorationId != previous }
            if (choices.isEmpty()) return null
            fun weight(item: HomeDecorationEntity): Int {
                val kind: DecorationKind = requireNotNull(DecorationCatalog.find(item.decorationId)).kind
                val interest: Boolean = when (pet) {
                    PetType.CORGI -> kind == DecorationKind.BOWL || kind == DecorationKind.PLANT
                    PetType.GINGER -> kind == DecorationKind.TOY || kind == DecorationKind.PLANT
                    PetType.LUMI -> kind == DecorationKind.LAMP || item.decorationId == "star_toy"
                    else -> false
                }
                return 1 + (if (interest) 3 else 0) + (if (item.decorationId == favorite) 2 else 0) +
                    (if (night && kind == DecorationKind.LAMP) 3 else 0)
            }
            var ticket: Float = roll.coerceIn(0f, 1f) * choices.sumOf { weight(it) }
            return choices.firstOrNull { ticket -= weight(it); ticket < 0f } ?: choices.last()
        }
    }
}
