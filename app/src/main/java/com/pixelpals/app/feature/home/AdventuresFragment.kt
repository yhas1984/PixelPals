package com.pixelpals.app.feature.home

import android.content.Intent
import android.os.Bundle
import android.view.*
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.core.view.doOnLayout
import androidx.lifecycle.*
import com.pixelpals.app.R
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.feature.treasure.TreasureAlbumActivity
import com.pixelpals.app.database.CompanionJournalEntity
import com.pixelpals.app.core.review.PendingReviewMomentStore
import com.pixelpals.app.core.review.ReviewPromptInput
import kotlinx.coroutines.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

class AdventuresFragment : Fragment() {
    private lateinit var model: CompanionViewModel
    private var body: LinearLayout? = null
    private var travelCard: LinearLayout? = null
    private var journalCard: LinearLayout? = null
    private var travelRenderKey: TravelRenderKey? = null
    private var currentExpedition: com.pixelpals.app.database.CompanionExpeditionEntity? = null
    private var travelRemainingText: TextView? = null
    private var revealDeparture: Boolean = false
    private var rewardDialog: AlertDialog? = null
    private var rewardDialogShowing: Boolean = false
    private var viewDestroyed: Boolean = false
    internal val readyForReview: Boolean
        get() = isResumed && !viewDestroyed && !rewardDialogShowing && !model.busy.value && !model.error.value
    private val scenes: MutableList<HomeSceneView> = mutableListOf()

    private data class TravelRenderKey(
        val requestId: String,
        val destination: String,
        val petId: String,
        val known: Boolean,
        val ready: Boolean,
    )

    override fun onCreate(savedInstanceState: Bundle?): Unit { super.onCreate(savedInstanceState); model = ViewModelProvider(this)[CompanionViewModel::class.java] }
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val column = HomeUi.column(requireContext())
        body = column
        column.addView(HomeUi.text(requireContext(), getString(R.string.adventures_title), 30f))
        column.addView(HomeUi.text(requireContext(), getString(R.string.adventures_subtitle)))
        travelCard = HomeUi.card(requireContext()).also(column::addView)
        ExpeditionDestination.entries.forEach { destination ->
            val card = HomeUi.card(requireContext())
            card.addView(MemoryIllustration(requireContext(), "expedition", destination.id),
                LinearLayout.LayoutParams(-1, HomeUi.dp(requireContext(), 130)))
            card.addView(HomeUi.text(requireContext(), getString(destination.title), 22f))
            card.addView(HomeUi.text(requireContext(), getString(destination.story), 14f))
            card.addView(HomeUi.text(requireContext(), getString(R.string.adventure_reward), 13f))
            card.addView(HomeUi.button(requireContext(), getString(R.string.adventure_depart, destination.durationMs / 60_000), true) {
                if (model.busy.value || model.world.value.expedition != null || AppServices.careScenes(requireContext()).session.value != null)
                    Toast.makeText(requireContext(), R.string.adventure_busy, Toast.LENGTH_LONG).show()
                else {
                    revealDeparture = true
                    model.depart(destination)
                }
            })
            column.addView(card)
        }
        column.addView(HomeUi.button(requireContext(), getString(R.string.journal_album)) { startActivity(Intent(requireContext(), TreasureAlbumActivity::class.java)) })
        column.addView(HomeUi.text(requireContext(), getString(R.string.journal_title), 26f))
        journalCard = HomeUi.card(requireContext()).also(column::addView)
        return ScrollView(requireContext()).apply { addView(column) }
    }
    override fun onViewCreated(view: View, savedInstanceState: Bundle?): Unit {
        viewDestroyed = false
        rewardDialog = null
        rewardDialogShowing = false
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                launch { model.world.collect { renderTravel(it) } }
                launch { model.journal.collect { renderJournal(it) } }
                launch { model.memories.collect { renderJournal(model.journal.value) } }
                launch { model.error.collect { if (it) { revealDeparture = false; Toast.makeText(requireContext(), R.string.home_error, Toast.LENGTH_LONG).show(); model.error.value = false } } }
                launch { model.pendingExpeditionEvents.collect { processPendingEvents() } }
                launch { while (isActive) { model.refresh(); delay(10_000) } }
            }
        }
    }

    /**
     * Reparte los eventos pendientes de la vuelta de expedición una sola vez:
     * primero el botín (se consume al mostrarlo para no duplicarlo al recrear)
     * y, cuando ya no queda botín en pantalla, el momento de review.
     */
    private fun processPendingEvents(): Unit {
        if (viewDestroyed || !isAdded) return
        if (!viewLifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
        while (!rewardDialogShowing) {
            val reward: ExpeditionReward = model.consumePendingExpeditionReward() ?: break
            showExpeditionReward(reward)
        }
        if (rewardDialogShowing) return
        while (!viewDestroyed && isAdded) {
            val moment: ReviewPromptInput = model.consumePendingReviewMoment() ?: break
            PendingReviewMomentStore(requireContext()).record(moment.moment, moment.petId, moment.eventAt)
        }
    }

    private fun showExpeditionReward(reward: ExpeditionReward) {
        val lines = mutableListOf<String>()
        lines += getString(
            if (reward.isNewTreasure) R.string.adventure_loot_treasure_new
            else R.string.adventure_loot_treasure,
            reward.treasureEmoji,
        )
        if (reward.coinsGained > 0) lines += getString(R.string.adventure_loot_coins, reward.coinsGained)
        if (reward.bondGained > 0) lines += getString(R.string.adventure_loot_bond, reward.bondGained)
        if (reward.decorationIds.isNotEmpty()) {
            lines += getString(R.string.adventure_loot_decoration, reward.decorationIds.size)
        }
        val dialog: AlertDialog = AlertDialog.Builder(requireContext())
            .setTitle(R.string.adventure_loot_title)
            .setMessage(lines.joinToString("\n"))
            .setPositiveButton(android.R.string.ok, null)
            .create()
        dialog.setOnDismissListener {
            if (rewardDialog === dialog) {
                rewardDialog = null
                rewardDialogShowing = false
            }
            processPendingEvents()
        }
        rewardDialog = dialog
        rewardDialogShowing = true
        dialog.show()
    }

    private fun renderTravel(world: CompanionWorld): Unit {
        val card: LinearLayout = travelCard ?: return
        val expedition = world.expedition
        currentExpedition = expedition
        card.visibility = if (expedition == null) View.GONE else View.VISIBLE
        if (expedition == null) {
            travelRenderKey = null
            travelRemainingText = null
            return
        }
        val destination: ExpeditionDestination? = ExpeditionDestination.find(expedition.destination)
        val pet = com.pixelpals.app.core.domain.PetType.entries.firstOrNull { it.name.lowercase() == expedition.petId }
        val known: Boolean = destination != null && pet != null
        val remaining: Long = if (known) (destination!!.durationMs - expedition.elapsedMs).coerceAtLeast(0) else 0L
        val key = TravelRenderKey(expedition.requestId, expedition.destination, expedition.petId, known, known && remaining == 0L)
        if (travelRenderKey != key) {
            card.removeAllViews()
            travelRemainingText = null
            if (!known) {
                card.addView(HomeUi.text(requireContext(), getString(R.string.adventure_unknown)))
            } else {
                card.addView(HomeUi.text(requireContext(), getString(if (key.ready) R.string.adventure_ready else R.string.adventure_travel, getString(pet!!.displayNameResId), getString(destination!!.title))))
                travelRemainingText = HomeUi.text(requireContext(), "", 14f).also(card::addView)
                if (key.ready) card.addView(HomeUi.button(requireContext(), getString(R.string.adventure_return), true) {
                    currentExpedition?.let { model.returnHome(it) }
                })
            }
            card.addView(HomeUi.button(requireContext(), getString(R.string.adventure_cancel)) {
                currentExpedition?.let { model.returnHome(it, cancel = true) }
            })
            travelRenderKey = key
        }
        if (known) {
            val remainingLabel: String = if (key.ready) getString(R.string.adventure_ready_hint)
                else getString(R.string.adventure_remaining, (remaining + 59_999) / 60_000)
            travelRemainingText?.let { if (it.text.toString() != remainingLabel) it.text = remainingLabel }
        }
        if (revealDeparture) {
            revealDeparture = false
            card.doOnLayout {
                val scroll = view as? ScrollView ?: return@doOnLayout
                if (card.parent !== body || card.visibility != View.VISIBLE) return@doOnLayout
                if (CompanionPreferences(requireContext()).reducedMotion) scroll.scrollTo(0, card.top)
                else scroll.smoothScrollTo(0, card.top)
            }
        }
    }
    private fun renderJournal(events: List<CompanionJournalEntity>): Unit {
        val card: LinearLayout = journalCard ?: return
        card.removeAllViews()
        if (events.isEmpty() && model.memories.value.isEmpty()) card.addView(HomeUi.text(requireContext(), getString(R.string.journal_empty)))
        events.forEach { event ->
            val title: String = when (event.kind) {
                "adopt" -> getString(R.string.journal_adopt)
                "object" -> JournalPresentation.objectTitle(requireContext(), event)
                "expedition" -> getString(R.string.journal_expedition, getString(ExpeditionDestination.find(event.detail)?.title ?: R.string.adventures_title))
                "care" -> getString(R.string.journal_care, getString(com.pixelpals.app.feature.care.CareScenePanel.label(
                    com.pixelpals.app.core.care.scene.CareSceneAction.entries.firstOrNull { it.name == event.detail } ?: com.pixelpals.app.core.care.scene.CareSceneAction.PET)))
                else -> return@forEach
            }
            card.addView(MemoryIllustration(requireContext(), event.kind, event.detail, JournalPresentation.pet(event)), LinearLayout.LayoutParams(-1, HomeUi.dp(requireContext(), 90)))
            card.addView(HomeUi.text(requireContext(), title, 18f))
            card.addView(HomeUi.text(requireContext(), DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
                .withLocale(resources.configuration.locales[0])
                .format(Instant.ofEpochMilli(event.occurredAt).atZone(ZoneId.systemDefault())), 12f))
            if (event.kind == "expedition") ExpeditionDestination.find(event.detail)?.let { destination ->
                card.addView(HomeUi.text(requireContext(), getString(destination.story), 14f))
            }
        }
        model.memories.value.forEach { memory ->
            card.addView(MemoryIllustration(requireContext(), "bond", ""), LinearLayout.LayoutParams(-1, HomeUi.dp(requireContext(), 90)))
            card.addView(HomeUi.text(requireContext(), memory.title, 18f))
            card.addView(HomeUi.text(requireContext(), memory.subtitle, 14f))
        }
    }
    override fun onResume(): Unit { super.onResume(); model.refresh(); scenes.forEach { it.resume() } }
    override fun onPause(): Unit { scenes.forEach { it.pause() }; super.onPause() }
    override fun onDestroyView(): Unit {
        viewDestroyed = true
        rewardDialog?.setOnDismissListener(null)
        runCatching { rewardDialog?.dismiss() }
        rewardDialog = null
        rewardDialogShowing = false
        scenes.forEach { it.pause() }
        scenes.clear()
        body = null
        travelCard = null
        journalCard = null
        travelRenderKey = null
        currentExpedition = null
        travelRemainingText = null
        revealDeparture = false
        super.onDestroyView()
    }
}
