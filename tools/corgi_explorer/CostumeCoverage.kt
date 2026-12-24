package com.pixelpals.qa.explorerphase2

import com.pixelpals.app.core.stage.PetStage

// Interior of the silhouette only. Keep the source contacts and the dirt around the paws.
internal fun costumeCoverage(key: String, x: Int, y: Int, stage: PetStage): Float {
    val baby: Boolean = stage == PetStage.BABY
    val left: Int = when (key) {
        "M4","M5","M8","M9" -> 28
        "M6","M7" -> if (baby) 71 else 59
        "M1","M14","C7","C20","C21","C22","C23" -> 65
        "C0","C1","C4","C5","C6" -> if (baby) 57 else 66
        else -> 60
    }
    val top: Int = when (key) {
        "M1","M14" -> 85
        "M4" -> if (baby) 107 else 93
        "M8" -> if (baby) 74 else 78
        "M9" -> 121
        "C0","C4" -> 95
        "C1","C5" -> 83
        "C21","C22" -> 32
        else -> 51
    }
    val bottom: Int = when (key) {
        "M4" -> 205
        "M5" -> if (baby && x < 128) 228 else if (baby) 210 else 203
        "M8" -> if (baby) 233 else 219
        "C0","C1","C4" -> if (x > 128) 230 else 214
        "C6" -> 208
        else -> 222
    }
    fun fade(distance: Int): Float = (distance / 9f).coerceIn(0f,1f)
    return fade(x-left) * fade(y-top) * fade(bottom-y)
}
