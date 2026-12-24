package com.pixelpals.app.feature.home

/** Equal support planes draw furniture first, so a resting pet stays on top. */
internal object HomeDepth {
    // The starter row is at y=651 while the initial standing ground is y=650.
    // Keep a bowl on that plane behind the pet without moving a saved placement.
    fun isBehindPet(objectGround: Float, petGround: Float, bowl: Boolean = false): Boolean =
        objectGround <= petGround + (if (bowl) 1f else .5f)
}
