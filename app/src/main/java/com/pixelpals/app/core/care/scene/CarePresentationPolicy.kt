package com.pixelpals.app.core.care.scene

/** How care is presented when the optional animated care poses may be absent. */
enum class CarePresentation { SCENE, FALLBACK }

/**
 * The animated care packs only ship in debug and explicit release-candidate
 * builds. Home care must still work in an ordinary release, so missing or
 * unloadable poses fall back to functional automatic care instead of an
 * assets error with disabled actions.
 */
object CarePresentationPolicy {
    fun decide(assetsAvailable: Boolean, loadFailed: Boolean): CarePresentation =
        if (assetsAvailable && !loadFailed) CarePresentation.SCENE else CarePresentation.FALLBACK
}

/**
 * The overlay care cloud is core interaction, not part of the optional
 * animated packs: it must always appear when the pet is tapped. Only the
 * presentation changes — animated scene when the build ships the poses,
 * functional fallback (same repository effect, result bubble) otherwise.
 * Gating the cloud itself on `CARE_SCENES_ENABLED` removed the interaction
 * entirely from ordinary releases (2.6.0 regression).
 */
object OverlayCarePolicy {
    fun decide(scenesEnabled: Boolean, assetsAvailable: Boolean): CarePresentation =
        if (scenesEnabled && assetsAvailable) CarePresentation.SCENE else CarePresentation.FALLBACK
}
