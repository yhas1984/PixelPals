package com.pixelpals.app.feature.growth

import android.content.Context
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.pixelpals.app.R
import com.pixelpals.app.core.care.scene.CareSceneAction
import com.pixelpals.app.core.stage.GrowthProgress
import com.pixelpals.app.status.BondJourney

/**
 * Shared growth card for Home.
 *
 * The card is purely informative and optional: it never gates care, play, or any
 * other activity. It renders three states from [GrowthProgress] (baby not ready,
 * baby ready, adult compact) and hides itself for unsupported pets or when the
 * host asks to hide the adult state. "Keep as Baby" only collapses the CTA in
 * this view instance; nothing is persisted and the stage never changes here.
 * Readiness includes the week-long time gate (days together) in addition to
 * Inseparable bond and the five basic care actions.
 *
 * All copy comes from resources (values = English, values-es = Spanish). The pet
 * name is always passed in by the host; no species name is hardcoded.
 */
class GrowthCardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : LinearLayout(context, attrs) {

    private val root: View
    private val stageChip: TextView
    private val title: TextView
    private val summary: TextView
    private val progressGroup: View
    private val daysText: TextView
    private val daysBar: ProgressBar
    private val bondText: TextView
    private val bondBar: ProgressBar
    private val careProgress: TextView
    private val checklist: LinearLayout
    private val hint: TextView
    private val notice: TextView
    private val actions: View
    private val evolveButton: Button
    private val keepButton: Button

    private var lastProgress: GrowthProgress? = null
    private var lastName: String = ""
    private var ctaDismissed: Boolean = false

    /** Invoked when the user taps Evolve. The host owns the confirmation dialog and cutscene launch. */
    var onEvolve: (() -> Unit)? = null

    /** Optional hook for hosts that want to observe "Keep as Baby" (analytics, etc.). */
    var onKeepPlaying: (() -> Unit)? = null

    init {
        orientation = VERTICAL
        LayoutInflater.from(context).inflate(R.layout.view_growth_card, this, true)
        root = findViewById(R.id.growthCardRoot)
        stageChip = findViewById(R.id.txtGrowthStage)
        title = findViewById(R.id.txtGrowthTitle)
        summary = findViewById(R.id.txtGrowthSummary)
        progressGroup = findViewById(R.id.growthProgressGroup)
        daysText = findViewById(R.id.txtGrowthDays)
        daysBar = findViewById(R.id.progressGrowthDays)
        bondText = findViewById(R.id.txtGrowthBond)
        bondBar = findViewById(R.id.progressGrowthBond)
        careProgress = findViewById(R.id.txtGrowthCareProgress)
        checklist = findViewById(R.id.growthCareChecklist)
        hint = findViewById(R.id.txtGrowthHint)
        notice = findViewById(R.id.txtGrowthNotice)
        actions = findViewById(R.id.growthActions)
        evolveButton = findViewById(R.id.btnGrowthEvolve)
        keepButton = findViewById(R.id.btnGrowthKeepBaby)
        visibility = View.GONE
        evolveButton.setOnClickListener { onEvolve?.invoke() }
        keepButton.setOnClickListener {
            onKeepPlaying?.invoke()
            dismissCta()
        }
    }

    /**
     * Renders [progress] for the given display [petName].
     *
     * @param showAdult when false the adult compact state is hidden (used by Home
     * to keep the room screen short); Dashboard keeps it visible.
     */
    fun render(progress: GrowthProgress, petName: String, showAdult: Boolean = true) {
        lastProgress = progress
        if (!progress.supported || (!showAdult && progress.isAdult)) {
            visibility = View.GONE
            ctaDismissed = false
            hint.visibility = View.GONE
            return
        }
        val trimmedName: String = petName.trim()
        val name: String = if (trimmedName.isBlank()) context.getString(progress.pet.displayNameResId) else trimmedName
        lastName = name
        visibility = View.VISIBLE
        when {
            progress.isAdult -> {
                ctaDismissed = false
                renderAdult(name)
            }
            progress.ready -> renderReady(progress, name)
            else -> {
                ctaDismissed = false
                renderBaby(progress, name)
            }
        }
    }

    /**
     * Brings the Evolve CTA back after "Keep as Baby" collapsed it. Hosts call this
     * when the screen is reopened; the dismissal is never persisted.
     */
    fun resetCtaDismissal() {
        if (!ctaDismissed) return
        ctaDismissed = false
        val progress: GrowthProgress = lastProgress ?: return
        if (visibility == View.VISIBLE && progress.supported && !progress.isAdult && progress.ready) {
            renderReady(progress, lastName)
        }
    }

    private fun renderBaby(progress: GrowthProgress, name: String) {
        root.setBackgroundResource(R.drawable.bg_card)
        stageChip.setText(R.string.growth_stage_baby)
        title.text = context.getString(R.string.growth_title_baby_format, name)
        summary.text = context.getString(R.string.growth_baby_summary)
        summary.setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
        setProgressVisible(true)
        bindProgress(progress)
        setActionsVisible(false)
        notice.visibility = View.GONE
        if (progress.onlyTimeMissing) {
            hint.text = resources.getQuantityString(
                R.plurals.growth_time_only_remaining,
                progress.daysRemaining,
                progress.daysRemaining,
            )
            hint.visibility = View.VISIBLE
        } else {
            hint.visibility = View.GONE
        }
    }

    private fun renderReady(progress: GrowthProgress, name: String) {
        root.setBackgroundResource(R.drawable.bg_status_success)
        stageChip.setText(R.string.growth_stage_baby)
        title.text = context.getString(R.string.growth_ready_title_format, name)
        summary.text = context.getString(R.string.growth_ready_summary)
        summary.setTextColor(ContextCompat.getColor(context, R.color.text_primary))
        setProgressVisible(true)
        bindProgress(progress)
        hint.visibility = View.GONE
        if (ctaDismissed) {
            setActionsVisible(false)
            notice.text = context.getString(R.string.growth_action_keep_notice)
            notice.visibility = View.VISIBLE
        } else {
            setActionsVisible(true)
            notice.visibility = View.GONE
        }
    }

    private fun renderAdult(name: String) {
        root.setBackgroundResource(R.drawable.bg_card)
        stageChip.setText(R.string.growth_stage_adult)
        title.text = context.getString(R.string.growth_adult_title_format, name)
        summary.text = context.getString(R.string.growth_adult_summary)
        summary.setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
        setProgressVisible(false)
        setActionsVisible(false)
        notice.visibility = View.GONE
        hint.visibility = View.GONE
    }

    private fun bindProgress(progress: GrowthProgress) {
        val requiredDays: Int = progress.requiredDays
        if (requiredDays > 0) {
            val shownDays: Int = progress.daysTogether.coerceIn(0, requiredDays)
            daysText.text = context.getString(R.string.growth_days_progress_format, shownDays, requiredDays)
            daysText.visibility = View.VISIBLE
            daysBar.max = requiredDays
            daysBar.progress = shownDays
            daysBar.visibility = View.VISIBLE
        } else {
            daysText.visibility = View.GONE
            daysBar.visibility = View.GONE
        }
        val target: Int = progress.requiredBond.coerceAtLeast(1)
        val shownBond: Int = progress.bond.coerceIn(0, progress.requiredBond.coerceAtLeast(0))
        // Use the capped bond so a ready pet always reads "Inseparable(s)" (the
        // growth requirement), even if the bond has climbed above 35 or 70.
        val bondStage: String = context.getString(BondJourney.stageResource(shownBond))
        bondText.text = context.getString(
            R.string.growth_bond_progress_format,
            shownBond,
            progress.requiredBond,
            bondStage,
        )
        bondBar.max = target
        bondBar.progress = shownBond
        careProgress.text = context.getString(
            R.string.growth_care_progress_format,
            progress.careCompletedCount,
            progress.careRequiredCount,
        )
        checklist.removeAllViews()
        val completed: Set<CareSceneAction> = progress.completedCare.toSet()
        progress.requiredCare.forEach { action ->
            val done: Boolean = action in completed
            val label: String = context.getString(careLabel(action))
            val item: TextView = TextView(context).apply {
                text = context.getString(
                    if (done) R.string.growth_care_done_format else R.string.growth_care_pending_format,
                    label,
                )
                contentDescription = context.getString(
                    if (done) R.string.growth_care_done_description else R.string.growth_care_pending_description,
                    label,
                )
                textSize = 13f
                setTextColor(ContextCompat.getColor(context, if (done) R.color.status_success_fg else R.color.text_secondary))
                setPadding(0, dp(2), 0, dp(2))
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            }
            checklist.addView(
                item,
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT),
            )
        }
    }

    private fun dismissCta() {
        ctaDismissed = true
        setActionsVisible(false)
        notice.text = context.getString(R.string.growth_action_keep_notice)
        notice.visibility = View.VISIBLE
    }

    private fun setActionsVisible(visible: Boolean) {
        val state: Int = if (visible) View.VISIBLE else View.GONE
        actions.visibility = state
        evolveButton.visibility = state
        keepButton.visibility = state
    }

    private fun setProgressVisible(visible: Boolean) {
        val state: Int = if (visible) View.VISIBLE else View.GONE
        progressGroup.visibility = state
        daysText.visibility = state
        daysBar.visibility = state
        bondText.visibility = state
        bondBar.visibility = state
        careProgress.visibility = state
        checklist.visibility = state
        if (!visible) hint.visibility = View.GONE
    }

    private fun careLabel(action: CareSceneAction): Int = when (action) {
        CareSceneAction.FEED -> R.string.action_feed
        CareSceneAction.PLAY -> R.string.action_play
        CareSceneAction.PET -> R.string.care_scene_pet
        CareSceneAction.CLEAN -> R.string.action_clean
        CareSceneAction.REST -> R.string.action_rest
        CareSceneAction.MEDICINE -> R.string.action_medicine
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
