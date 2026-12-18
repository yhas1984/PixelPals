package com.pixelpals.app.core.motion

/** Fixed camera constants for Ginger's optional posture supplement. */
object GingerArtworkScale {
    const val GROUND: Float = 368f / 384f
    const val CELL: Float = .875f
    const val CARE_SEATED: Float = .65f
    /**
     * The new baby care artwork uses one consistent camera for every action,
     * including rest; no per-frame scale-up is required.
     */
    fun careRest(frame: Int): Float = CARE_SEATED

    /**
     * The new Ginger baby atlas was generated with one consistent camera for
     * every pose. The uniform factor keeps her on-screen footprint close to
     * the retired adult atlas while preserving the new relative pose sizes.
     */
    fun frame(index: Int): Float = .80f
}
