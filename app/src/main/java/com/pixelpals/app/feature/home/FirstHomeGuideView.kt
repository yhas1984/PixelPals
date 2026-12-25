package com.pixelpals.app.feature.home

import android.content.Context
import android.graphics.Rect
import android.view.View
import android.widget.LinearLayout
import androidx.core.view.doOnPreDraw
import com.pixelpals.app.R
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.database.CompanionHomeEntity

/** The desktop is available immediately. A first stroke remains a separate optional action. */
internal class FirstHomeGuideView(
    context: Context,
    onCare: () -> Unit,
    onDesktop: () -> Unit,
    private val onSkipped: () -> Unit = {},
) : LinearLayout(context) {
    private var revealedPet: String? = null
    private val preferences = CompanionPreferences(context)
    private val message = HomeUi.text(context, "", 15f)
    private val care = HomeUi.button(context, context.getString(R.string.home_guide_pet), action = onCare)
    private val desktop = HomeUi.button(context, context.getString(R.string.home_desktop), true, onDesktop)

    init {
        id = R.id.firstHomeGuide
        orientation = VERTICAL
        val inset = HomeUi.dp(context, 8)
        setPadding(inset, HomeUi.dp(context, 8), inset, HomeUi.dp(context, 10))
        background = HomeUi.surface(context.getColor(R.color.surface_elevated), HomeUi.dp(context, 22).toFloat())
        visibility = GONE
        message.setTextColor(context.getColor(R.color.text_primary))
        val margin = HomeUi.dp(context, 6)
        message.setPadding(margin, 0, margin, 0)
        addView(message)
        desktop.id = R.id.firstHomeDesktop
        addView(desktop)
        care.id = R.id.firstHomeAction
        val skip = HomeUi.button(context, context.getString(R.string.home_guide_skip)) {
            preferences.finishFirstHome()
            visibility = GONE
            onSkipped()
        }.apply { id = R.id.firstHomeSkip }
        addView(HomeUi.row(context, care, skip))
    }

    fun render(home: CompanionHomeEntity?, travelling: Boolean) {
        if (home == null || home.petId != preferences.firstHomePet || travelling) {
            visibility = View.GONE
            return
        }
        val petName = home.nickname.ifBlank {
            context.getString((PetType.entries.firstOrNull { it.name.equals(home.petId, true) } ?: PetType.CORGI).displayNameResId)
        }
        val cared = preferences.hasCompletedFirstHomeCare
        message.text = context.getString(if (cared) R.string.home_guide_desktop else R.string.home_guide_care, petName)
        care.visibility = if (cared) GONE else VISIBLE
        visibility = VISIBLE
        // Scroll only as far as necessary on a short screen, never on a routine refresh.
        if (revealedPet != home.petId) {
            revealedPet = home.petId
            doOnPreDraw {
                if (isShown) requestRectangleOnScreen(Rect(0, 0, width, height), true)
            }
        }
    }
}
