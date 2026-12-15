package com.pixelpals.app.feature.home

/**
 * Geometry and pacing for the companion-only rest preview used by the onboarding
 * carousel. The scene itself stays in its 1000x760 home space; this maps the
 * resting actor into a square page box with the same soft shadow and ground line
 * as the layout.
 */
internal object CompanionRestPreview {
    const val FILL: Float = 0.80f
    const val GROUND_FRACTION: Float = 0.92f
    const val HOME_ACTOR_SIZE: Float = 290f

    // The official Home rest is a short entry (0.2-2 s) followed by a held pose and
    // dream bubble. The carousel plays the same official frames and clocks slightly
    // slower than Home so the entry reads clearly without becoming slow motion.
    // Home itself is not affected.
    const val TEMPO: Float = 0.8f

    data class Transform(val scale: Float, val groundY: Float)

    /**
     * Centres the resting actor horizontally and anchors its feet at [GROUND_FRACTION]
     * of the box height so the carousel shadow sits naturally underneath. Returns null
     * until the view has a real size or while the actor has no species scale.
     */
    fun transform(widthPx: Int, heightPx: Int, speciesSize: Float): Transform? {
        if (widthPx <= 0 || heightPx <= 0 || speciesSize <= 0f) return null
        val actorSize: Float = HOME_ACTOR_SIZE * speciesSize
        val available: Float = minOf(widthPx, heightPx).toFloat()
        return Transform(
            scale = available * FILL / actorSize,
            groundY = heightPx * GROUND_FRACTION,
        )
    }

    /** Converts real preview time into the slowed rest clock used by the carousel. */
    fun previewDeltaMs(deltaMs: Long): Long = (deltaMs.coerceAtLeast(0L) * TEMPO).toLong()
}
