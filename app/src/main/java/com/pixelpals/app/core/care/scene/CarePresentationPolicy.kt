package com.pixelpals.app.core.care.scene

/** How care is presented when the optional animated care poses may be absent. */
enum class CarePresentation { SCENE, FALLBACK }

/**
 * The animated care packs only ship in debug and explicit release-candidate
 * builds. Home care must still work in an ordinary release, so missing or
 * unloadable poses fall back to functional automatic care instead of an
 * assets error with disabled actions. Desktop/overlay care scenes remain
 * gated separately by `CARE_SCENES_ENABLED`.
 */
object CarePresentationPolicy {
    fun decide(assetsAvailable: Boolean, loadFailed: Boolean): CarePresentation =
        if (assetsAvailable && !loadFailed) CarePresentation.SCENE else CarePresentation.FALLBACK
}
