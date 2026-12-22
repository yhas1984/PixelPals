package com.pixelpals.app.feature.home

import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import com.pixelpals.app.R
import com.pixelpals.app.core.care.scene.CareSceneAction

/** A real button above the room, outside the postcard and toy hit detection. */
internal class InvitationRoom(
    scene: HomeSceneView,
    onAccept: (CareSceneAction) -> Unit,
) : FrameLayout(scene.context) {
    private val button = HomeUi.button(context, "", primary = true) {
        if (scene.visibility != View.VISIBLE) return@button
        val offer = scene.pendingInvitation() ?: return@button
        scene.clearInvitation(acknowledge = true)
        onAccept(offer.action)
    }

    init {
        scene.onSignalAccepted = onAccept
        addView(scene, LayoutParams(-1, -2))
        button.visibility = View.GONE
        button.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        addView(button, LayoutParams(-2, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
            topMargin = HomeUi.dp(context, 8)
        })
        val memory = HomeUi.text(context, "", 14f).apply {
            visibility = View.GONE
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            background = HomeUi.surface(HomeUi.cream, HomeUi.dp(context, 20).toFloat())
            setTextColor(HomeUi.accent)
            val pad = HomeUi.dp(context, 8)
            setPadding(2 * pad, pad, 2 * pad, pad)
        }
        addView(memory, LayoutParams(-2, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
            topMargin = HomeUi.dp(context, 8)
        })
        scene.onMemory = { cue ->
            if (cue != null) memory.text = cue.text(context, scene.pet)
            memory.visibility = if (cue == null) View.GONE else View.VISIBLE
        }
        scene.onInvitation = { offer ->
            if (offer != null) {
                val action = if (offer == Invitation.GAME) R.string.action_play else R.string.care_scene_pet
                button.text = context.getString(R.string.invite_action,
                    context.getString(scene.initiative?.label(offer) ?: offer.label(scene.pet)),
                    context.getString(action))
            }
            button.visibility = if (offer == null) View.GONE else View.VISIBLE
        }
    }
}
