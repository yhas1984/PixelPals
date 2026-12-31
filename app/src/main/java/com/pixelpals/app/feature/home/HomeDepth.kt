package com.pixelpals.app.feature.home

/** Equal support planes draw furniture first, so a resting pet stays on top. */
internal object HomeDepth {
    // A parked ball can hide a puppy entirely as it crosses the same floor row.
    // The moving ball has a separate pass and always crosses in front during fetch.
    fun parkedBallBehindCorgi(objectGround: Float, petGround: Float): Boolean =
        objectGround <= petGround + (HomeGrid.centerY(1) - HomeGrid.centerY(0)) * .5f

    // The starter row is at y=651 while the initial standing ground is y=650.
    // Bowls and upright decorations share that plane. Keep the existing contact
    // order for beds and toys, and draw genuinely closer rows in front.
    fun isBehindPet(objectGround: Float, petGround: Float, kind: DecorationKind? = null): Boolean {
        val tolerance = when (kind) {
            DecorationKind.BOWL, DecorationKind.PLANT, DecorationKind.DISPLAY, DecorationKind.LAMP -> 1f
            DecorationKind.BED, DecorationKind.TOY, null -> .5f
        }
        return objectGround <= petGround + tolerance
    }
}
