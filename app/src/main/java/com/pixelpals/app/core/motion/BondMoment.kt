package com.pixelpals.app.core.motion

import com.pixelpals.app.core.care.scene.CareSceneAction

/** Visual reactions only. The care coordinator remains the sole owner of rewards. */
enum class BondMoment {
    RETURN, CARE, PET, PLAY, FEED;

    internal fun corgiPose(temperament: CorgiTemperament): CorgiExpression = when (this) {
        RETURN -> temperament.greet()
        PLAY -> CorgiExpression.INVITE
        FEED -> CorgiExpression.SNIFF
        PET -> CorgiExpression.LOOK
        CARE -> CorgiExpression.BLINK
    }

    internal val gingerClip: String get() = when (this) {
        PET -> "blink"
        PLAY -> "tail"
        else -> "groom"
    }

    internal val lumiClip: String get() = when (this) {
        PLAY, RETURN -> "magic"
        FEED -> "meal_glow"
        else -> "front_social"
    }

    companion object {
        fun afterCare(action: CareSceneAction): BondMoment? = when (action) {
            CareSceneAction.PET -> PET
            CareSceneAction.PLAY -> PLAY
            CareSceneAction.FEED -> FEED
            CareSceneAction.CLEAN, CareSceneAction.MEDICINE -> CARE
            CareSceneAction.REST -> null
        }
    }
}
