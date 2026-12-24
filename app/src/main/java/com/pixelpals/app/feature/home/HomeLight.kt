package com.pixelpals.app.feature.home

/** Local wall time controls colour. Visible animation time only drives small details. */
internal data class HomeLight(
    val darkness: Float,
    val dawn: Float,
    val sunset: Float,
    val lamps: Float,
) {
    companion object {
        val moonlit = HomeLight(1f, 0f, 0f, 1f)

        fun at(hour: Int, minute: Int): HomeLight {
            val time: Float = hour + minute / 60f
            if (time <= 6f || time >= 20f) return moonlit
            val shadow = 1f - rise(time, 6f, 7f) + rise(time, 19f, 20f)
            val morning = rise(time, 6f, 7.5f) * (1f - rise(time, 7.5f, 11f))
            val evening = rise(time, 16f, 18.75f) * (1f - rise(time, 18.75f, 20f))
            val lamps = 1f - rise(time, 6f, 8f) + rise(time, 17.5f, 20f)
            return HomeLight(shadow, morning, evening, lamps)
        }

        private fun rise(time: Float, start: Float, end: Float): Float {
            val t = ((time - start) / (end - start)).coerceIn(0f, 1f)
            return t * t * (3f - 2f * t)
        }
    }
}
