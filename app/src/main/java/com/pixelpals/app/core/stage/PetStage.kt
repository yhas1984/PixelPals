package com.pixelpals.app.core.stage

/** Visible growth stage of a pet. Gameplay must never branch on this value. */
enum class PetStage(val id: String) {
    BABY("baby"),
    ADULT("adult");

    companion object {
        fun fromId(id: String?): PetStage = entries.firstOrNull { it.id == id } ?: ADULT
    }
}
