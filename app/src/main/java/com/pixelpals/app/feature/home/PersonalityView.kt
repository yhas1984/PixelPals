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
import com.pixelpals.app.core.motion.InstinctClock
import com.pixelpals.app.core.stage.ChildhoodActivity
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.visuals.PetStageVisuals
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** An inline explanation, never a modal or a reward target. */
internal class PersonalityView(context: Context) : LinearLayout(context) {
    private var owner: PetType? = null
    private var title = ""
    private var routinesOnly = false
    private val details = HomeUi.text(context, "", 14f)
    private val routineTitle = HomeUi.text(context, context.getString(R.string.habit_title), 16f)
    private val routines = HomeUi.text(context, "", 14f)
    private val childhood = HomeUi.text(context, "", 14f)
    private val preferences: CompanionPreferences = CompanionPreferences(context)
    private var sharedDays: Int = 0
    private val toggle = HomeUi.button(context, "", action = { expand(routines.visibility != VISIBLE, userAction = true) })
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
        childhood.background = HomeUi.surface(HomeUi.cream, pad.toFloat())
        childhood.setTextColor(HomeUi.ink)
        childhood.gravity = Gravity.CENTER_VERTICAL
        childhood.setPadding(pad, pad, pad, pad)
        childhood.compoundDrawablePadding = pad
        addView(childhood, LayoutParams(-1, -2).apply { setMargins(pad, 0, pad, pad) })
        expand(false)
    }

    fun render(pet: PetType, personality: LearnedPersonality) {
        if (owner != pet) expand(false)
        owner = pet
        sharedDays = personality.days
        routinesOnly = InstinctClock.supportsRituals(pet) && sharedDays == 0 &&
            preferences.emotionalGrowth(pet, System.currentTimeMillis(), sharedDays) == null
        if (routinesOnly) {
            visibility = VISIBLE
            title = context.getString(R.string.habit_title)
            toggle.text = title
            expand(routines.visibility == VISIBLE)
            return
        }
        visibility = VISIBLE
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
        expand(routines.visibility == VISIBLE)
    }

    private fun expand(show: Boolean, userAction: Boolean = false) {
        details.visibility = if (show && !routinesOnly) VISIBLE else GONE
        routineTitle.visibility = details.visibility
        routines.visibility = if (show) VISIBLE else GONE
        childhood.visibility = GONE
        if (show) owner?.let {
            routines.text = describeHabits(it)
            if (!routinesOnly) renderChildhood(it)
        }
        if (userAction && show) {
            UiMotion.enter(details, 4)
            UiMotion.enter(routineTitle, 4)
            UiMotion.enter(routines, 4)
            UiMotion.enter(childhood, 4)
        }
        mark.text = if (show) "−" else "+"
        toggle.contentDescription = if (routinesOnly && !show) context.getString(R.string.habit_show)
            else context.getString(if (show) R.string.nature_hide else R.string.nature_show, title)
    }

    private fun renderChildhood(pet: PetType): Unit {
        val profile: EmotionalGrowth = preferences.emotionalGrowth(pet, System.currentTimeMillis(), sharedDays) ?: return
        val story: Int = when {
            profile.stage == PetStage.BABY && InstinctClock.supportsContinuity(pet) -> R.string.childhood_learning_other
            profile.stage == PetStage.BABY -> R.string.childhood_learning
            profile.childhood == null -> return
            profile.childhood == ChildhoodActivity.PET && InstinctClock.supportsContinuity(pet) -> R.string.childhood_pet_other
            profile.childhood == ChildhoodActivity.PET -> R.string.childhood_pet_detail
            profile.childhood == ChildhoodActivity.FEED -> R.string.childhood_meal_detail
            pet == PetType.CORGI -> R.string.childhood_ball_detail
            pet == PetType.GINGER -> R.string.childhood_yarn_detail
            pet == PetType.LUMI -> R.string.childhood_star_detail
            else -> R.string.childhood_play_other
        }
        val heading: Int = if (profile.stage == PetStage.BABY) PetStageVisuals.stageLabel(pet, profile.stage) else R.string.childhood_title
        childhood.text = context.getString(heading) + "\n" + context.getString(story)
        val side: Int = HomeUi.dp(context, 52)
        val portrait = context.getDrawable(PetStageVisuals.iconRes(pet, PetStage.BABY))
        portrait?.setBounds(0, 0, side, side)
        childhood.setCompoundDrawables(portrait, null, null, null)
        childhood.visibility = VISIBLE
    }

    private fun describeHabits(pet: PetType): String {
        val history = preferences.habits(pet)
        val now = System.currentTimeMillis()
        val habits: List<SharedHabit> = history.highlights(now)
        if (habits.isEmpty()) return context.getString(
            if (InstinctClock.supportsRituals(pet)) R.string.habit_play_learning else R.string.habit_learning, HabitSchedule.MIN_DAYS)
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
                    PetType.LUMI -> R.string.habit_star
                    else -> R.string.habit_play
                }
            }
            resources.getQuantityString(
                R.plurals.habit_entry, habit.days, formatter.format(time), context.getString(label), habit.days,
            )
        }
        val explanation = when (history.description(now, preferences.restSchedule)) {
            CompanionRitual.BALL -> R.string.ritual_detail_ball
            CompanionRitual.CORNER -> R.string.ritual_detail_corner
            CompanionRitual.GOODNIGHT -> R.string.ritual_detail_goodnight
            CompanionRitual.LOOKOUT -> R.string.ritual_detail_lookout
            CompanionRitual.PINWHEEL -> R.string.ritual_detail_pinwheel
            CompanionRitual.ROUND_TRIP -> R.string.ritual_detail_round_trip
            CompanionRitual.HEART_BUBBLE -> R.string.ritual_detail_heart_bubble
            CompanionRitual.STAR_ARCH -> R.string.ritual_detail_star_arch
            CompanionRitual.FIREWORK -> R.string.ritual_detail_firework
            CompanionRitual.SNOW_FRIEND -> R.string.ritual_detail_snow_friend
            CompanionRitual.MINT_BLOOM -> R.string.ritual_detail_mint_bloom
            CompanionRitual.SILK_STAR -> R.string.ritual_detail_silk_star
            null -> R.string.habit_summary
        }
        return entries + "\n\n" + context.getString(explanation)
    }

    private fun reason(type: Temperament, pet: PetType): Int = when (type) {
        Temperament.PLAYFUL -> when (pet) {
            PetType.CORGI -> R.string.nature_corgi_play
            PetType.GINGER -> R.string.nature_ginger_play
            PetType.LUMI -> R.string.nature_lumi_play
            else -> R.string.nature_other_play
        }
        Temperament.AFFECTIONATE -> when (pet) {
            PetType.CORGI -> R.string.nature_corgi_pet
            PetType.GINGER -> R.string.nature_ginger_pet
            PetType.LUMI -> R.string.nature_lumi_pet
            else -> R.string.nature_other_pet
        }
        Temperament.CALM -> when (pet) {
            PetType.CORGI -> R.string.nature_corgi_calm
            PetType.GINGER -> R.string.nature_ginger_calm
            PetType.LUMI -> R.string.nature_lumi_calm
            else -> R.string.nature_other_calm
        }
        else -> R.string.nature_varied_reason
    }
}
