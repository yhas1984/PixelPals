package com.pixelpals.app.feature.home

import android.content.Context
import android.text.format.DateFormat
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import com.pixelpals.app.R
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.domain.PetType
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** An inline explanation, never a modal or a reward target. */
internal class PersonalityView(context: Context) : LinearLayout(context) {
    private var owner: PetType? = null
    private var title = ""
    private val details = HomeUi.text(context, "", 14f)
    private val routineTitle = HomeUi.text(context, context.getString(R.string.habit_title), 16f)
    private val routines = HomeUi.text(context, "", 14f)
    private val toggle = HomeUi.button(context, "", action = { expand(details.visibility != VISIBLE) })
    private val mark = HomeUi.text(context, "+", 20f)

    init {
        orientation = VERTICAL
        visibility = GONE
        val pad = HomeUi.dp(context, 12)
        background = HomeUi.surface(ContextCompat.getColor(context, R.color.surface_subtle), pad.toFloat())
        val header = android.widget.FrameLayout(context)
        toggle.gravity = Gravity.START or Gravity.CENTER_VERTICAL
        toggle.setPaddingRelative(pad, pad / 2, pad * 4, pad / 2)
        toggle.background = null
        header.addView(toggle, android.widget.FrameLayout.LayoutParams(-1, -2))
        mark.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        header.addView(mark, android.widget.FrameLayout.LayoutParams(-2, -2, Gravity.END or Gravity.CENTER_VERTICAL)
            .apply { marginEnd = pad })
        addView(header)
        details.setPadding(pad, 0, pad, pad)
        details.setLineSpacing(0f, 1.12f)
        addView(details)
        routineTitle.setPadding(pad, 0, pad, pad / 2)
        addView(routineTitle)
        routines.setPadding(pad, 0, pad, pad)
        routines.setLineSpacing(0f, 1.12f)
        addView(routines)
        expand(false)
    }

    fun render(pet: PetType, personality: LearnedPersonality) {
        if (owner != pet) expand(false)
        owner = pet
        visibility = if (CompanionBond.supports(pet)) VISIBLE else GONE
        if (visibility != VISIBLE) return
        val type = personality.temperament
        val label = when (type) {
            Temperament.DEVELOPING -> R.string.nature_forming
            Temperament.PLAYFUL -> R.string.nature_play
            Temperament.AFFECTIONATE -> R.string.nature_pet
            Temperament.CALM -> R.string.nature_calm
            Temperament.VERSATILE -> R.string.nature_varied
        }
        title = context.getString(R.string.nature_heading, context.getString(label))
        toggle.text = title
        details.text = if (!personality.established) {
            context.getString(R.string.nature_learning, personality.days, LearnedPersonality.MIN_DAYS)
        } else {
            val reason = context.getString(reason(type, pet))
            context.getString(R.string.nature_explanation, reason, personality.days, LearnedPersonality.WINDOW)
        }
        expand(details.visibility == VISIBLE)
    }

    private fun expand(show: Boolean) {
        details.visibility = if (show) VISIBLE else GONE
        routineTitle.visibility = details.visibility
        routines.visibility = details.visibility
        if (show) owner?.let { routines.text = describeHabits(it) }
        mark.text = if (show) "−" else "+"
        toggle.contentDescription = context.getString(if (show) R.string.nature_hide else R.string.nature_show, title)
    }

    private fun describeHabits(pet: PetType): String {
        val habits: List<SharedHabit> = CompanionPreferences(context).habits(pet).highlights(System.currentTimeMillis())
        if (habits.isEmpty()) return context.getString(R.string.habit_learning, HabitSchedule.MIN_DAYS)
        val pattern: String = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"
        val formatter: DateTimeFormatter = DateTimeFormatter.ofPattern(pattern, resources.configuration.locales[0])
        val entries: String = habits.joinToString("\n") { habit ->
            val time: LocalTime = LocalTime.MIDNIGHT.plusMinutes((habit.slot * HabitSample.MINUTES).toLong())
            val label: Int = when (habit.action) {
                CareSceneAction.PET -> R.string.habit_pet
                CareSceneAction.FEED -> R.string.habit_meal
                CareSceneAction.REST -> R.string.habit_rest
                else -> when (pet) {
                    PetType.CORGI -> R.string.habit_ball
                    PetType.GINGER -> R.string.habit_yarn
                    else -> R.string.habit_star
                }
            }
            context.getString(R.string.habit_entry, formatter.format(time), context.getString(label), habit.days)
        }
        return entries + "\n\n" + context.getString(R.string.habit_summary)
    }

    private fun reason(type: Temperament, pet: PetType): Int = when (type) {
        Temperament.PLAYFUL -> when (pet) {
            PetType.CORGI -> R.string.nature_corgi_play
            PetType.GINGER -> R.string.nature_ginger_play
            else -> R.string.nature_lumi_play
        }
        Temperament.AFFECTIONATE -> when (pet) {
            PetType.CORGI -> R.string.nature_corgi_pet
            PetType.GINGER -> R.string.nature_ginger_pet
            else -> R.string.nature_lumi_pet
        }
        Temperament.CALM -> when (pet) {
            PetType.CORGI -> R.string.nature_corgi_calm
            PetType.GINGER -> R.string.nature_ginger_calm
            else -> R.string.nature_lumi_calm
        }
        else -> R.string.nature_varied_reason
    }
}
