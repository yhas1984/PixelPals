package com.pixelpals.app.feature.home


import com.pixelpals.app.feature.rewards.CoinVideo
import com.pixelpals.app.feature.rewards.previewInvite
import com.pixelpals.app.core.visuals.PetLook
import android.content.Intent
import android.app.Activity
import android.os.Bundle
import android.provider.Settings
import android.net.Uri
import android.view.*
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.SwitchCompat
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.core.view.doOnLayout
import androidx.lifecycle.*
import com.google.android.material.snackbar.Snackbar
import com.pixelpals.app.*
import com.pixelpals.app.core.care.scene.*
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.core.stage.PetStage
import com.pixelpals.app.core.stage.PetStageRegistry
import com.pixelpals.app.core.stage.GrowthFeature
import com.pixelpals.app.core.stage.GrowthRules
import com.pixelpals.app.core.stage.BabyPackGuard
import com.pixelpals.app.core.review.PendingReviewMomentStore
import com.pixelpals.app.core.review.ReviewMoment
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.data.prefs.PetGrowthStore
import com.pixelpals.app.data.repository.PetProgress
import com.pixelpals.app.feature.care.*
import com.pixelpals.app.feature.evolution.EvolutionActivity
import com.pixelpals.app.feature.growth.GrowthCardView
import com.pixelpals.app.feature.growth.GrowthDialogs
import com.pixelpals.app.navigation.*
import kotlinx.coroutines.*

open class LivingHomeFragment : Fragment() {
    companion object {
    }
    private lateinit var model: CompanionViewModel
    private var scene: HomeSceneView? = null
    private var panel: CareScenePanel? = null
    private var careModel: CareSceneViewModel? = null
    private var content: LinearLayout? = null
    private var identity: HomeIdentity? = null
    private var needs: HomeNeeds? = null
    private var economyText: TextView? = null
    private var videoEntry: Button? = null
    private var videoAvailable = false
    private var greeting: TextView? = null
    private var personalityView: PersonalityView? = null
    private var growthCard: GrowthCardView? = null
    private var favorite: TextView? = null
    private var travel: Button? = null
    private var signatureButton: Button? = null
    private var visitNotice: Snackbar? = null
    private var furnitureButton: View? = null
    private var webButton: Button? = null
    private var webFeeding: TelaWebFeeding? = null
    private var careButton: Button? = null
    private var decorationControls: View? = null
    private val finishDecorating = object : androidx.activity.OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            scene?.let { room ->
                room.isEditing = false
                revealContent(room)
            }
        }
    }
    private var decorateRow: View? = null
    private var decorationHint: TextView? = null
    private var decorationTray: LinearLayout? = null
    private var decorationTrayScroll: HorizontalScrollView? = null
    private var decorationTrayEmpty: TextView? = null
    private var decorationRemove: Button? = null
    private var desktopObjectButton: Button? = null
    private var editingDecorationId: String? = null
    private var decorationTrayKey: String? = null
    private val fullRoom = FullRoomPlacement()
    private var errorText: Button? = null
    private var currentPet: PetType? = null
    private var loadedStage: PetStage? = null
    private var autoAdoptPet: PetType? = null
    private var loadJob: Job? = null
    private var wallJob: Job? = null
    private var deepLinkJob: Job? = null
    private var pendingReminder: HomeCareReminder? = null
    private var petSceneReleased: Boolean = false
    private var treasureJob: Job? = null
    private var postcardJob: Job? = null
    private var postcardButton: Button? = null
    private var lookJob: Job? = null
    private var loadedAlternative: PetLook? = null
    private var debugStageSwitch: SwitchCompat? = null
    private var loadedLook: Boolean = false
    private var pendingCareObject: String? = null
    private var isCareOpen: Boolean = false
    internal val readyForReview: Boolean
        get() = isResumed && !isCareOpen && errorText?.visibility != View.VISIBLE && scene?.isEditing == false && scene?.isPetLoaded == true &&
            introductionDialog?.isShowing != true && firstHomeGuide?.visibility != View.VISIBLE
    private var desktopPermissionJob: Job? = null
    private val desktopPermissionLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        desktopPermissionJob?.cancel()
        desktopPermissionJob = viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.withResumed { }
            // Some Android versions return before AppOps exposes the new grant.
            repeat(10) {
                if (!isResumed) return@launch
                if (Settings.canDrawOverlays(requireContext())) {
                    requestDesktop()
                    return@launch
                }
                delay(100)
            }
            if (isResumed) notifyUser(R.string.home_permission_denied)
        }
    }
    private val reminderPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val preferences = com.pixelpals.app.notifications.PetCareReminderPreferences(requireContext())
        if (granted) {
            if (preferences.isOptedIn()) {
                com.pixelpals.app.notifications.PetCareNotificationScheduler.schedule(requireContext())
            }
        } else {
            preferences.setEnabled(false)
            com.pixelpals.app.notifications.PetCareNotificationScheduler.cancel(requireContext())
        }
    }
    private val evolutionLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (isAdded && view != null) {
            if (result.resultCode == Activity.RESULT_OK) {
                // The cutscene already persisted ADULT; resync the room/care art for the new stage.
                syncStageIfNeeded()
            }
            // Postponed or cancelled keeps BABY. Either way refresh the card and bring the CTA back.
            growthCard?.resetCtaDismissal()
            model.refresh()
            renderGreeting()
            syncStageIfNeeded()
            renderGrowth()
        }
    }
    private var lastWorld: CompanionWorld = CompanionWorld()
    private var introductionDialog: AlertDialog? = null
    private var offeredIntroduction: Boolean = false
    private var firstHomeGuide: FirstHomeGuideView? = null
    private var loadingRoom: android.widget.TextView? = null

    override fun onCreate(savedInstanceState: Bundle?): Unit {
        super.onCreate(savedInstanceState)
        model = ViewModelProvider(this)[CompanionViewModel::class.java]
        childFragmentManager.setFragmentResultListener(PetNameDialogFragment.RESULT, this) { _, _ ->
            model.refresh(); syncStageIfNeeded(); renderGrowth()
        }
        childFragmentManager.setFragmentResultListener(
            com.pixelpals.app.feature.onboarding.CompanionCarouselDialogFragment.RESULT_KEY, this,
        ) { _, result ->
            val petName = result.getString(
                com.pixelpals.app.feature.onboarding.CompanionCarouselDialogFragment.RESULT_PET,
            )
            val pet = PetType.entries.firstOrNull { it.name == petName }
            if (pet != null && com.pixelpals.app.core.onboarding.OnboardingPolicy.isBasePet(pet)) {
                adoptChosen(pet)
            }
        }
        childFragmentManager.setFragmentResultListener(UserNameDialogFragment.RESULT, this) { _, _ -> renderGreeting() }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val context = requireContext()
        val column: LinearLayout = HomeUi.column(context)
        content = column
        val headerRow: LinearLayout = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        headerRow.addView(HomeUi.text(context, "PixelPals  ·  " + getString(R.string.home_subtitle), 12f).apply {
            setTextColor(ContextCompat.getColor(context, R.color.text_primary))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        headerRow.addView(Button(context).apply {
            id = R.id.homeSettings
            text = getString(R.string.home_settings)
            isAllCaps = false
            textSize = 13f
            setTextColor(ContextCompat.getColor(context, R.color.text_primary))
            background = HomeUi.surface(
                ContextCompat.getColor(context, R.color.surface_subtle),
                HomeUi.dp(context, 14).toFloat(),
            )
            val touch: Int = resources.getDimensionPixelSize(R.dimen.touch_min)
            val padding: Int = resources.getDimensionPixelSize(R.dimen.space_m)
            minHeight = touch
            minWidth = touch
            setPadding(padding, 0, padding, 0)
            setOnClickListener { startActivity(Intent(context, CompanionSettingsActivity::class.java)) }
        })
        column.addView(headerRow)
        identity = HomeIdentity(context).also(column::addView)
        if (BuildConfig.DEBUG) {
            val stageSwitch = SwitchCompat(context).apply {
                textSize = 13f
                setTextColor(ContextCompat.getColor(context, R.color.text_primary))
                minHeight = resources.getDimensionPixelSize(R.dimen.touch_min)
                setPadding(0, HomeUi.dp(context, 6), 0, 0)
                setOnClickListener { toggleDebugStage() }
            }
            debugStageSwitch = stageSwitch
            column.addView(stageSwitch, LinearLayout.LayoutParams(-1, -2))
            renderDebugStage()
        }
        scene = HomeSceneView(context).also { view ->
            if (RoomThemes.catalogue.isNotEmpty()) {
                view.themes = com.pixelpals.app.core.services.AppServices.repository(context).roomThemes()
            }
            view.id = R.id.companionScene
            view.background = HomeUi.surface(HomeUi.cream, HomeUi.dp(context, 24).toFloat())
            view.clipToOutline = true
            view.elevation = HomeUi.dp(context, 3).toFloat()
            val room = InvitationRoom(view) { action ->
                if (view.pet == model.pet.value && !isCareOpen) openCare(action, answersSignal = true)
            }
            loadingRoom = HomeUi.text(context, getString(R.string.home_loading)).apply {
                gravity = android.view.Gravity.CENTER
                room.addView(this, android.widget.FrameLayout.LayoutParams(-1, -2, android.view.Gravity.CENTER))
            }
            column.addView(room, LinearLayout.LayoutParams(-1, -2).apply { topMargin = HomeUi.dp(context, 10) })
            view.beginLoad()
            view.onPet = { openCare(CareSceneAction.PET) }
            view.onVisitBlocked = { reason -> showVisitNotice(view, reason) }
            view.onEditingChanged = { editing ->
                if (!editing) (activity as? com.pixelpals.app.MainActivity)?.scheduleReview()
                syncVideoEntry()
                if (editing) dismissVisitNotice()
                finishDecorating.isEnabled = editing && isResumed
                if (editing) webFeeding?.cancel()
                furnitureButton?.isEnabled = !editing && !view.isTravelling
                signatureButton?.isEnabled = !editing && !view.isTravelling
                webButton?.isEnabled = !editing && !view.isTravelling && webFeeding?.isBusy != true
                val incoming = if (editing) decorationControls else decorateRow
                val outgoing = if (editing) decorateRow else decorationControls
                UiMotion.finish(outgoing)
                outgoing?.visibility = View.GONE
                if (incoming?.visibility == View.GONE) {
                    incoming.visibility = View.VISIBLE
                    if (isResumed) UiMotion.enter(incoming, 8)
                }
                if (editing) {
                    refreshDecorationTray()
                    updateDecorationHint(editingDecorationId)
                } else {
                    editingDecorationId = null
                    decorationTrayKey = null
                    updateDecorationHint(null)
                }
            }
            view.onEditSelectionChanged = { id ->
                editingDecorationId = id
                updateDecorationHint(id)
            }
            view.onToyObstructed = { notifyUser(R.string.home_toy_needs_space) }
            view.onObject = { item ->
                if (!view.isEditing && view.pet == model.pet.value) {
                    if (item.kind == DecorationKind.DISPLAY) {
                        showTreasures()
                    } else if (!item.use.roomPlay || !view.playWithToy(item.id)) {
                        item.action?.let { openCare(it, item.id) }
                    }
                }
            }
            view.onPlace = { id, x, y ->
                val pet: PetType = view.pet
                if (pet == model.pet.value) model.perform {
                    if (model.repository.place(pet, id, x, y)) {
                        PendingReviewMomentStore(context).record(ReviewMoment.HOME_DECORATED, pet.name.lowercase())
                        refreshDecorationTray()
                        updateDecorationHint(null)
                    } else {
                        notifyUser(R.string.home_occupied)
                    }
                }
            }
        }
        val editPanel: LinearLayout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(HomeUi.dp(context, 4), HomeUi.dp(context, 4), HomeUi.dp(context, 4), HomeUi.dp(context, 4))
        }
        decorationHint = HomeUi.text(context, getString(R.string.home_decorate_hint), 13f).also {
            it.setPadding(0, 0, 0, HomeUi.dp(context, 2))
            editPanel.addView(it)
        }
        val tray: LinearLayout = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        decorationTray = tray
        val trayEmpty: TextView = HomeUi.text(context, getString(R.string.home_decorate_tray_empty), 13f).apply {
            visibility = View.GONE
        }
        decorationTrayEmpty = trayEmpty
        editPanel.addView(trayEmpty, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        val trayScroll: HorizontalScrollView = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            visibility = View.GONE
            addView(tray, ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        decorationTrayScroll = trayScroll
        editPanel.addView(trayScroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        val secondaryButtons = listOf(
            HomeUi.button(context, getString(R.string.home_decorate_environment)) { showEnvironments() },
            HomeUi.button(context, getString(R.string.home_decorate_treasure)) { showTreasures() },
            HomeUi.button(context, getString(R.string.home_decorate_shop)) {
                (activity as? RootNavigator)?.navigate(PixelPalsDestination.STORE, StoreSection.DECORATIONS)
            },
        )
        secondaryButtons.forEach { it.textSize = 13f }
        editPanel.addView(HomeUi.row(context, *secondaryButtons.toTypedArray(), fitLabels = true))
        desktopObjectButton = HomeUi.button(context, getString(R.string.home_desktop_object)) {
            chooseDesktopObject()
        }.also { editPanel.addView(it, LinearLayout.LayoutParams(-1, -2)) }
        val removeButton: Button = HomeUi.button(context, getString(R.string.home_decorate_remove)) {
            removeSelectedDecoration()
        }.apply {
            isEnabled = false
            alpha = .45f
        }
        decorationRemove = removeButton
        editPanel.addView(HomeUi.row(context,
            removeButton,
            HomeUi.button(context, getString(R.string.home_done), true) { scene?.isEditing = false },
        ))
        decorationControls = editPanel
        column.addView(editPanel)
        // Home actions stay together in one panel; status, growth and other
        // information follow below the buttons.
        val actionsPanel: LinearLayout = LinearLayout(context).apply {
            id = R.id.homeActionsPanel
            orientation = LinearLayout.VERTICAL
            background = HomeUi.surface(
                ContextCompat.getColor(context, R.color.surface_elevated),
                HomeUi.dp(context, 24).toFloat(),
            )
            val inset = HomeUi.dp(context, 8)
            setPadding(inset, inset, inset, inset)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                topMargin = HomeUi.dp(context, 8)
                bottomMargin = HomeUi.dp(context, 4)
            }
        }
        firstHomeGuide = FirstHomeGuideView(context, { openCare(CareSceneAction.PET) }, ::requestDesktop) {
            syncTravelVisibility()
            renderGrowth()
        }.also {
            column.addView(it, LinearLayout.LayoutParams(-1, -2).apply { topMargin = HomeUi.dp(context, 8) })
        }
        column.addView(actionsPanel)
        careButton = HomeUi.button(context, getString(R.string.home_care), true) { openCare() }.also {
            it.id = R.id.companionCare
        }
        travel = HomeUi.button(context, getString(R.string.home_desktop)) { requestDesktop() }.apply {
            id = R.id.homeDesktopAction
        }
        actionsPanel.addView(HomeUi.row(context, requireNotNull(careButton), requireNotNull(travel)))
        videoEntry = (inflater.inflate(R.layout.coin_video_entry, actionsPanel, false) as Button).apply {
            id = R.id.homeCoinVideo
            CoinVideo.bindEntry(this)
            setOnClickListener {
                (activity as? RootNavigator)?.navigate(PixelPalsDestination.STORE, StoreSection.COINS)
            }
            actionsPanel.addView(this)
        }
        needs = HomeNeeds(context).also(actionsPanel::addView)
        furnitureButton = HomeUi.button(context, getString(R.string.home_explore_furniture)) { showFurniture() }.also {
            it.visibility = View.GONE
            actionsPanel.addView(it)
        }
        signatureButton = HomeUi.button(context, getString(SignatureSpot.action(model.pet.value))) {
            val room = scene ?: return@button
            revealContent(room)
            room.useSignature()
        }.also {
            it.visibility = View.GONE
            actionsPanel.addView(it)
        }
        webButton = HomeUi.button(context, getString(R.string.home_tela_feed)) { webFeeding?.request(-1) }.also {
            it.visibility = View.GONE
            actionsPanel.addView(it)
        }
        decorateRow = HomeUi.row(context,
            HomeUi.button(context, getString(R.string.home_decorate)) { showDecorations() },
            HomeUi.button(context, getString(R.string.home_share)) { sharePostcard() }.also { postcardButton = it },
        ).also { actionsPanel.addView(it) }
        actionsPanel.addView(HomeUi.button(context, getString(R.string.home_rename)) { showAdoption() })
        greeting = HomeUi.text(context, "", 15f).apply {
            setTextColor(ContextCompat.getColor(context, R.color.text_primary))
            setPadding(HomeUi.dp(context, 4), HomeUi.dp(context, 10), HomeUi.dp(context, 4), HomeUi.dp(context, 12))
            setLineSpacing(0f, 1.12f)
        }.also(column::addView)
        personalityView = PersonalityView(context).also(column::addView)
        growthCard = GrowthCardView(context).also { card ->
            card.visibility = View.GONE
            card.onEvolve = { confirmEvolution() }
            column.addView(card, LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = HomeUi.dp(context, 6)
                bottomMargin = HomeUi.dp(context, 4)
            })
        }
        favorite = HomeUi.text(context, "", 13f).also(column::addView)
        economyText = HomeUi.text(context, "", 13f).also(column::addView)
        errorText = HomeUi.button(context, getString(R.string.home_error)) { model.error.value = false; model.refresh(); currentPet = null; bindPet(model.pet.value) }
            .also { it.visibility = View.GONE; column.addView(it) }
        panel = CareScenePanel(context).also {
            it.visibility = View.GONE
            it.onResult = { result, action ->
                if (result is CareSceneResult.Completed) {
                    if (!result.didWake) scene?.onCareCompleted(result.after.petId, action)
                    recordCompletedCare()
                    CompanionPreferences(requireContext()).completeFirstHomeCare((careModel?.pet ?: model.pet.value).name.lowercase())
                    renderFirstHomeGuide(lastWorld.home, scene?.isTravelling == true)
                    offerReminderOptInAfterCare()
                }
                val objectId = pendingCareObject
                pendingCareObject = null
                if (result is CareSceneResult.Completed && objectId != null) {
                    val caredPet = careModel?.pet ?: model.pet.value
                    model.perform { model.repository.recordObjectUse(caredPet, objectId) }
                } else model.refresh()
                // Care masks can change without a new snapshot (PET during bond cooldown).
                renderGrowth()
            }
            it.onClose = { closeCare(); scene?.let(::revealContent) }
            column.addView(it, column.indexOfChild(actionsPanel))
        }
        return ScrollView(context).apply { isFillViewport = true; addView(column) }
    }

    /**
     * Same opt-in offer as the dashboard, wired into Home care too: QA
     * 2.6.0 cared 6 times in Home and the offer never appeared because it
     * only existed in PetDashboardActivity. Returns true when shown.
     */
    private fun offerReminderOptInAfterCare(): Boolean {
        if (!isAdded) return false
        val preferences = com.pixelpals.app.notifications.PetCareReminderPreferences(requireContext())
        val careMoments: Int = preferences.recordCareMoment()
        val shouldOffer: Boolean = com.pixelpals.app.core.care.ReminderOptInPolicy().shouldOffer(
            com.pixelpals.app.core.care.ReminderOptInInput(
                hasUserChoice = preferences.hasUserChoice(),
                permissionGranted = com.pixelpals.app.notifications.PetCareNotificationManager.canNotify(requireContext()),
                careMoments = careMoments,
                promptCount = preferences.promptCount(),
                lastPromptAt = preferences.lastPromptAt(),
                now = System.currentTimeMillis(),
            ),
        )
        if (!shouldOffer) return false
        preferences.recordPrompt(System.currentTimeMillis())
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.care_reminders_opt_in_title)
            .setMessage(
                getString(
                    R.string.care_reminders_opt_in_message,
                    getString(model.pet.value.displayNameResId),
                ),
            )
            .setPositiveButton(R.string.care_reminders_opt_in_accept) { _, _ ->
                preferences.setEnabled(true)
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
                    androidx.core.content.ContextCompat.checkSelfPermission(
                        requireContext(),
                        android.Manifest.permission.POST_NOTIFICATIONS,
                    ) != android.content.pm.PackageManager.PERMISSION_GRANTED
                ) {
                    reminderPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    com.pixelpals.app.notifications.PetCareNotificationScheduler.schedule(requireContext())
                }
            }
            .setNegativeButton(R.string.care_reminders_opt_in_decline) { _, _ ->
                preferences.setEnabled(false)
            }
            .show()
        return true
    }

    private val unlockReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context, intent: Intent): Unit {
            if (intent.action == Intent.ACTION_USER_PRESENT) scene?.onUserPresent()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?): Unit {
        super.onViewCreated(view, savedInstanceState)
        CoinVideo.observe(this, ::setVideoAvailable)
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, finishDecorating)
        ContextCompat.registerReceiver(view.context, unlockReceiver,
            android.content.IntentFilter(Intent.ACTION_USER_PRESENT), ContextCompat.RECEIVER_NOT_EXPORTED)
        webFeeding = TelaWebFeeding(viewLifecycleOwner.lifecycleScope, AppServices.applicationScope,
            AppServices.careScenes(requireContext()),
            beginHunt = { index -> scene?.huntFly(index) == true },
            finishHunt = { success -> scene?.finishWebMeal(success) },
            setBusy = { busy -> webButton?.isEnabled = !busy && scene?.isTravelling != true && scene?.isEditing != true },
            onFed = {
                recordCompletedCare()
                model.refresh(); careModel?.refresh()
                CompanionPreferences(requireContext()).completeFirstHomeCare("tela")
                renderFirstHomeGuide(lastWorld.home, false)
                notifyUser(R.string.home_tela_fed)
            },
            onError = { notifyUser(R.string.home_tela_feed_unavailable) })
        scene?.onWebHuntRequested = { index -> webFeeding?.request(index) }
        scene?.onWebMealReady = { webFeeding?.complete() }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                launch { model.pet.collect { bindPet(it) } }
                launch { model.world.collect { render(it) } }
                launch { model.status.collect { snapshot ->
                    if (snapshot != null && snapshot.petId == model.pet.value.name.lowercase()) {
                        needs?.render(snapshot)
                        scene?.bond = snapshot.bond
                        scene?.energy = snapshot.energy
                        scene?.invitationStatus = snapshot
                        scene?.isUnwell = snapshot.condition == com.pixelpals.app.core.care.PetCondition.SICK ||
                            snapshot.condition == com.pixelpals.app.core.care.PetCondition.RECOVERING ||
                            snapshot.condition == com.pixelpals.app.core.care.PetCondition.HIBERNATING
                        renderGreeting()
                        renderGrowth()
                    }
                } }
                launch {
                    com.pixelpals.app.core.visuals.TrialAppearance.changes.collect {
                        if (!isCareOpen) {
                            syncStageIfNeeded()
                            renderDebugStage()
                        }
                    }
                }
                PetLook.entries.distinctBy { it.selection }.forEach { look ->
                    val selection = look.selection ?: return@forEach
                    launch { selection.collect { if (currentPet == look.pet) refreshLook() } }
                }
                launch { model.error.collect { errorText?.visibility = if (it) View.VISIBLE else View.GONE; if (it) autoAdoptPet = null } }
                launch { while (isActive) { model.refresh(); syncStageIfNeeded(); renderGrowth(); delay(30_000) } }
            }
        }
        maybeOpenDeepLinkCare()
    }

    /** Entry point used by care reminders routed to Home. */
    fun openCareFromDeepLink(petId: String?, actionName: String) {
        deepLinkJob?.cancel()
        pendingReminder = HomeCareReminder.parse(petId, actionName)
        maybeOpenDeepLinkCare()
    }

    private fun maybeOpenDeepLinkCare() {
        val reminder = pendingReminder ?: return
        if (view == null) return
        pendingReminder = null
        deepLinkJob = viewLifecycleOwner.lifecycleScope.launch {
            val requested = reminder.pet
            val unlocked = runCatching {
                AppServices.repository(requireContext()).isPetUnlocked(requested)
            }.getOrDefault(false)
            if (!unlocked || !isActive || !isAdded) return@launch
            if (requested != model.pet.value) {
                SelectedPetStore(requireContext()).save(requested)
                model.refresh()
            }
            repeat(100) {
                if (!isAdded || model.pet.value != requested) return@launch
                if (isResumed && currentPet == requested && careModel?.pet == requested &&
                    lastWorld.home?.petId == requested.name.lowercase() && panel != null) {
                    openCare(reminder.action)
                    return@launch
                }
                delay(100L)
            }
        }
    }

    private fun offerIntroduction(home: com.pixelpals.app.database.CompanionHomeEntity): Unit {
        val preferences = CompanionPreferences(requireContext())
        if (preferences.hasSeenIntroduction || offeredIntroduction) return
        val selection = SelectedPetStore(requireContext())
        // Care counters count too: a legacy user who has fed, played with
        // or touched their pet has progress even without a saved selection
        // or nickname, and must not be asked to adopt again.
        val existing: Boolean = com.pixelpals.app.core.onboarding.OnboardingCarouselPolicy
            .hasExistingProgress(
                hasSavedSelection = selection.hasSavedSelection(),
                hasSelectedAt = selection.getSelectedAt() != null,
                adoptedAt = home.adoptedAt,
                nickname = home.nickname,
                feedCount = home.feedCount,
                playCount = home.playCount,
                touchCount = home.touchCount,
            )
        offeredIntroduction = true
        if (existing) {
            introductionDialog = AlertDialog.Builder(requireContext()).setTitle(R.string.home_title)
                .setMessage(R.string.home_welcome)
                .setPositiveButton(R.string.home_done) { _, _ ->
                    CompanionPreferences(requireContext()).hasSeenIntroduction = true
                }
                .create().also { dialog ->
                    dialog.setOnCancelListener {
                        CompanionPreferences(requireContext()).hasSeenIntroduction = true
                    }
                    dialog.show()
                }
            return
        }
        // Real first-run choice: full-screen carousel, one companion per
        // page playing its official resting animation (Corgi leads). The
        // list dialog from the earlier fix stays as a fallback if the
        // carousel cannot show.
        if (!com.pixelpals.app.core.onboarding.OnboardingCarouselPolicy.shouldShow(
                hasSeenIntroduction = preferences.hasSeenIntroduction,
                hasExistingProgress = existing,
            )
        ) return
        val shown = runCatching {
            if (childFragmentManager.findFragmentByTag(
                    com.pixelpals.app.feature.onboarding.CompanionCarouselDialogFragment.TAG,
                ) == null
            ) {
                com.pixelpals.app.feature.onboarding.CompanionCarouselDialogFragment()
                    .show(
                        childFragmentManager,
                        com.pixelpals.app.feature.onboarding.CompanionCarouselDialogFragment.TAG,
                    )
            }
        }.isSuccess
        if (!shown) showChoiceDialogFallback()
    }

    /** Reserve choice UI (custom-title list) if the carousel fails to show. */
    private fun showChoiceDialogFallback(): Unit {
        val basePets = com.pixelpals.app.core.onboarding.OnboardingCarouselPolicy.pages
        var chosen = 0
        val labels = basePets.map { pet ->
            getString(pet.displayNameResId) + " — " + getString(pet.descriptionResId)
        }.toTypedArray()
        val header = TextView(requireContext()).apply {
            text = getString(R.string.onboarding_choose_title) + "\n" +
                getString(R.string.onboarding_choose_message)
            setPadding(64, 48, 64, 16)
            textSize = 18f
        }
        introductionDialog = AlertDialog.Builder(requireContext())
            .setCustomTitle(header)
            .setSingleChoiceItems(labels, chosen) { _, which -> chosen = which }
            .setPositiveButton(R.string.onboarding_adopt_button) { _, _ -> adoptChosen(basePets[chosen]) }
            .create().also { it.show() }
    }

    private fun adoptChosen(pet: PetType): Unit {
        val preferences = CompanionPreferences(requireContext())
        preferences.hasSeenIntroduction = true
        preferences.beginFirstHome(pet.name.lowercase())
        SelectedPetStore(requireContext()).save(pet)
        val petName = getString(pet.displayNameResId)
        model.perform { model.repository.adopt(pet, petName) }
        model.refresh()
        // Naming comes after the choice and stays optional: leaving the field
        // blank (or "Dejarlo como X") keeps the species name.
        if (isAdded && !childFragmentManager.isStateSaved &&
            childFragmentManager.findFragmentByTag(PetNameDialogFragment.TAG) == null
        ) {
            PetNameDialogFragment.createForNewPet(pet).show(childFragmentManager, PetNameDialogFragment.TAG)
        }
    }

    private fun hasLook(pet: PetType?): Boolean = PetLook.selected(pet)

    private fun bindPet(pet: PetType): Unit {
        val stage: PetStage = PetStageRegistry.stageOf(pet)
        val petChanged: Boolean = currentPet != pet
        val look: Boolean = hasLook(pet)
        if (!petChanged && loadedStage == stage && loadedLook == look && loadedAlternative == PetLook.alternative(pet)) return
        lookJob?.cancel()
        dismissVisitNotice()
        if (petChanged) {
            webFeeding?.cancel()
            closeCare()
            careModel?.setRoomVisible(false)
            currentPet = pet
            personalityView?.render(pet, LearnedPersonality.initial)
            careModel = ViewModelProvider(this, CareSceneViewModel.Factory(requireActivity().application, pet, CareSceneOrigin.ROOM))
                .get("home_care_${pet.name}", CareSceneViewModel::class.java)
            careModel?.let { panel?.bind(it); it.setRoomVisible(true) }
            signatureButton?.setText(SignatureSpot.action(pet))
            webButton?.visibility = if (pet == PetType.TELA) View.VISIBLE else View.GONE
            identity?.title?.text = getString(pet.displayNameResId)
            identity?.description?.text = getString(CompanionProfiles.forPet(pet).description)
            if (model.status.value?.petId != pet.name.lowercase()) needs?.visibility = View.GONE
        } else {
            // Discard any previous stage pack or in-flight load.
            personalityView?.render(pet, scene?.personality ?: LearnedPersonality.initial)
            panel?.pausePresentation()
            if (isCareOpen) panel?.resumePresentation()
        }
        // Same pet + new stage (first adoption or evolution cutscene): reload the room art.
        val changingIdentity = loadedStage != null
        loadedStage = stage
        loadedLook = look
        loadedAlternative = PetLook.alternative(pet)
        val style = CompanionStyle(requireContext(), pet, stage)
        identity?.bind(style)
        if (changingIdentity) UiMotion.enter(identity, 5)
        content?.background = style.page()
        val radius = resources.getDimension(R.dimen.card_radius)
        (careButton?.parent as? View)?.background = style.card(radius)
        growthCard?.findViewById<View>(R.id.growthCardRoot)?.background = style.card(radius)
        loadScene(pet)
        renderGrowth()
        renderDebugStage()
    }

    private fun renderDebugStage(): Unit {
        val stageSwitch: SwitchCompat = debugStageSwitch ?: return
        val pet: PetType = model.pet.value ?: return
        val stage: PetStage = PetStageRegistry.stageOf(pet)
        stageSwitch.isChecked = stage == PetStage.ADULT
        val stageName: String = getString(
            if (stage == PetStage.BABY) R.string.growth_stage_baby else R.string.growth_stage_adult,
        )
        stageSwitch.text = getString(R.string.debug_stage_switch_format, stageName)
        stageSwitch.isEnabled = GrowthFeature.enabled && GrowthRules.supports(pet)
    }

    private fun refreshEquipment(pet: PetType) {
        val room = scene ?: return
        if (room.pet != pet) return
        room.equipment = AppServices.repository(requireContext()).getCosmeticEquipment(pet.name.lowercase())
            .visible(hasLook(pet))
    }

    private fun refreshLook() {
        val look = PetLook.forPet(currentPet)?.takeIf { it.selection != null } ?: return
        val room = scene ?: return
        val stage = loadedStage ?: return
        if (isCareOpen) return
        if (loadedAlternative != PetLook.alternative(look.pet)) {
            bindPet(look.pet)
            return
        }
        if (!room.isPetLoaded) return
        if (loadedAlternative != null) {
            identity?.identityFrame = room.identityFrame
            return
        }
        val enabled = look.equipped()
        fun portrait() = when (look) {
            PetLook.EXPLORER -> room.explorerPortrait
            PetLook.COQUETTE -> room.coquetteArt?.portrait
            PetLook.ASTRAL -> room.astralArt?.portrait
            PetLook.NINJA -> room.ninjaArt?.portrait
            PetLook.GARDENER -> room.gardenerArt?.portrait
            else -> null
        }
        fun bind() = identity?.bind(CompanionStyle(requireContext(), look.pet, stage), portrait())
        lookJob?.cancel()
        if ((portrait() != null) == enabled) {
            bind()
            return
        }
        lookJob = viewLifecycleOwner.lifecycleScope.launch {
            try {
                val current = {
                    scene === room && currentPet == look.pet && loadedStage == stage && !isCareOpen &&
                        enabled == look.equipped()
                }
                val applied = when (look) {
                    PetLook.EXPLORER -> room.switchExplorer(enabled, current)
                    PetLook.COQUETTE -> room.switchCoquette(enabled, current)
                    PetLook.ASTRAL -> room.switchAstral(enabled, current)
                    PetLook.NINJA -> room.switchNinja(enabled, current)
                    PetLook.GARDENER -> room.switchGardener(enabled, current)
                    else -> false
                }
                if (applied) {
                    loadedLook = enabled
                    refreshEquipment(look.pet)
                    panel?.pausePresentation()
                    bind()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                model.error.value = true
            }
        }
    }

    private fun toggleDebugStage(): Unit {
        val pet: PetType = model.pet.value ?: return
        val current: PetStage = PetStageRegistry.stageOf(pet)
        val next: PetStage = if (current == PetStage.ADULT) PetStage.BABY else PetStage.ADULT
        val store: PetGrowthStore = PetGrowthStore(requireContext())
        if (!store.debugSetStage(pet, next)) {
            renderDebugStage()
            Toast.makeText(requireContext(), R.string.debug_stage_unavailable, Toast.LENGTH_SHORT).show()
            return
        }
        renderDebugStage()
        syncStageIfNeeded()
        PetService.requestOverlayReload(requireContext())
        model.refresh()
        renderGrowth()
        val stageName: String = getString(
            if (next == PetStage.BABY) R.string.growth_stage_baby else R.string.growth_stage_adult,
        )
        Toast.makeText(requireContext(), getString(R.string.debug_stage_changed, stageName), Toast.LENGTH_SHORT).show()
    }

    private fun dismissVisitNotice() {
        visitNotice?.dismiss()
        visitNotice = null
    }

    private fun showVisitNotice(room: HomeSceneView, reason: FurnitureBlock) {
        val pet = room.pet
        if (!isResumed || isCareOpen || scene !== room || model.pet.value != pet) return
        dismissVisitNotice()
        val notice = room.createVisitNotice(requireView(), reason) { action ->
            if (isResumed && !isCareOpen && scene === room && model.pet.value == pet && careModel?.pet == pet) {
                openCare(action)
            }
        }
        requireActivity().findViewById<View>(R.id.bottomNavigation)?.let { notice.setAnchorView(it) }
        visitNotice = notice
        notice.show()
    }

    private fun showFurniture(): Unit {
        val room = scene ?: return
        val pet = room.pet
        val context = requireContext()
        val available = room.placements.filter { FurnitureVisit.accepts(it, pet) }
        val preferences = CompanionPreferences(context)
        val now = System.currentTimeMillis()
        val preferred = preferences.preferredFurniture(pet, available.map { it.decorationId }, now)
        val items = available.sortedByDescending { it.decorationId == preferred }
        if (items.isEmpty() || room.isEditing || room.isTravelling) return
        val choices = items.map {
            val item = requireNotNull(DecorationCatalog.find(it.decorationId))
            val action = if (item.kind == DecorationKind.BED) R.string.home_furniture_nap else R.string.home_furniture_peek
            val label = getString(action, DecorationPresentation.title(context, item, pet))
            if (it.decorationId == preferred && preferences.furnitureMemory(pet, preferred, now).favorite)
                getString(R.string.home_furniture_favorite, label) else label
        }
        com.google.android.material.dialog.MaterialAlertDialogBuilder(context)
            .setTitle(R.string.home_explore_furniture)
            .setItems(choices.toTypedArray()) { _, index ->
                if (scene === room && room.pet == pet) room.visitFurniture(items[index])
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun loadScene(pet: PetType): Unit {
        // A stage or outfit change on return may already have scheduled this reload.
        petSceneReleased = false
        wallJob?.cancel()
        loadJob?.cancel()
        // The portrait borrows the current frame. Drop it before loadPet can retire the atlas.
        identity?.identityFrame = null
        scene?.beginLoad()
        loadingRoom?.visibility = View.VISIBLE
        loadJob = viewLifecycleOwner.lifecycleScope.launch {
            try {
                val room: HomeSceneView = scene ?: return@launch
                room.loadPet(pet, PetStageRegistry.stageOf(pet))
                refreshEquipment(pet)
                loadingRoom?.visibility = View.GONE
                identity?.identityFrame = room.identityFrame
                refreshLook()
            } catch (exception: CancellationException) { throw exception
            } catch (_: Exception) {
                loadingRoom?.visibility = View.GONE
                model.error.value = true
            }
        }
    }

    private fun render(world: CompanionWorld): Unit {
        lastWorld = world
        syncStageIfNeeded()
        renderGrowth()
        val home = world.home ?: return
        if (home.petId != model.pet.value.name.lowercase()) return
        offerIntroduction(home)
        ensureHomeAdopted(model.pet.value, home)
        val name: String = home.nickname.ifBlank { getString(model.pet.value.displayNameResId) }
        identity?.title?.text = name
        renderFirstHomeGuide(home, world.expedition?.petId == home.petId)
        scene?.apply {
            this.home = home
            setMemoryHistory(model.pet.value, world.sharedMoments)
            personalityView?.render(model.pet.value, memory?.personality ?: LearnedPersonality.initial)
            placements = world.placements
            environment = HomeEnvironment.entries.firstOrNull { it.name == home.environment } ?: HomeEnvironment.COZY
            isTravelling = world.expedition?.petId == home.petId
            invalidate()
        }
        if (scene?.isEditing == true) {
            refreshDecorationTray()
            updateDecorationHint(editingDecorationId)
        }
        val reduced = CompanionPreferences(requireContext()).reducedMotion
        signatureButton?.visibility = if (reduced) View.GONE else View.VISIBLE
        furnitureButton?.visibility = if (!reduced &&
            world.placements.any { FurnitureVisit.accepts(it, model.pet.value) }) View.VISIBLE else View.GONE
        val available = scene?.isEditing == false && scene?.isTravelling == false
        furnitureButton?.isEnabled = available
        signatureButton?.isEnabled = available
        scene?.environment?.let { panel?.setHomeEnvironment(it) }
        DecorationCatalog.find(home.favoriteObject)?.let {
            val title = DecorationPresentation.title(requireContext(), it, model.pet.value)
            favorite?.text = resources.getQuantityString(
                R.plurals.home_favorite,
                home.playCount,
                title,
                home.playCount,
            )
        }
        val economy = AppServices.repository(requireContext())
        refreshEquipment(model.pet.value)
        treasureJob?.cancel()
        val pet = model.pet.value
        scene?.treasure = null
        treasureJob = viewLifecycleOwner.lifecycleScope.launch {
            try {
                val items = economy.getTreasureCollection(pet).items.filter { it.isDiscovered }
                val chosen = if (home.selectedTreasureId == null) items.firstOrNull()
                    else items.firstOrNull { it.id == home.selectedTreasureId }
                if (model.pet.value == pet && lastWorld.home == home) {
                    scene?.treasure = chosen?.emoji
                    scene?.invalidate()
                }
            } catch (exception: CancellationException) { throw exception
            } catch (_: Exception) { model.error.value = true }
        }
        webButton?.isEnabled = webFeeding?.isBusy != true && scene?.isEditing != true && scene?.isTravelling != true
        careButton?.isEnabled = world.expedition?.petId != home.petId
        if (world.expedition?.petId == home.petId) {
            webFeeding?.cancel()
            webButton?.isEnabled = false
            closeCare()
            travel?.text = getString(R.string.adventures_title)
            travel?.setOnClickListener { (activity as? RootNavigator)?.navigate(PixelPalsDestination.ADVENTURES) }
        } else {
            travel?.text = getString(R.string.home_desktop)
            travel?.setOnClickListener { requestDesktop() }
        }
        renderGreeting()
        renderEconomy()
    }

    private fun renderEconomy(): Unit {
        val pet = model.pet.value
        viewLifecycleOwner.lifecycleScope.launch {
            runCatching {
                val economy = AppServices.repository(requireContext())
                val balance = economy.getCoinBalance(null)
                val locked = economy.getCatalog(pet)
                    .filter { it.state == com.pixelpals.app.data.catalog.CatalogItemState.LOCKED }
                    .mapNotNull { item -> item.coinPrice?.let { item.displayName to it } }
                if (isAdded && model.pet.value == pet) {
                    economyText?.text = com.pixelpals.app.core.economy.economySummaryCompactText(
                        requireContext(), balance, locked,
                    )
                }
            }
        }
    }

    /** Keep a single desktop action visible throughout adoption and ordinary use. */
    private fun renderFirstHomeGuide(home: com.pixelpals.app.database.CompanionHomeEntity?, travelling: Boolean): Unit {
        firstHomeGuide?.render(if (isCareOpen) null else home, travelling)
        syncTravelVisibility()
    }

    internal fun setVideoAvailable(available: Boolean) {
        videoAvailable = available
        syncVideoEntry()
    }

    private fun syncVideoEntry() {
        val show = videoAvailable && !isCareOpen && scene?.isEditing != true &&
            firstHomeGuide?.visibility != View.VISIBLE && lastWorld.home != null
        videoEntry?.visibility = if (show) View.VISIBLE else View.GONE
    }

    private fun syncTravelVisibility(): Unit {
        syncVideoEntry()
        travel?.visibility = if (isCareOpen || firstHomeGuide?.visibility == View.VISIBLE) View.GONE else View.VISIBLE
    }

    private fun renderGreeting(): Unit {
        val pet = model.pet.value
        val home = lastWorld.home?.takeIf { it.petId == pet.name.lowercase() }
        val name: String = home?.nickname?.ifBlank { null } ?: getString(pet.displayNameResId)
        val status = model.status.value?.takeIf { it.petId == pet.name.lowercase() }
        val bond: Int = status?.bond ?: 0
        val habit = if (scene?.isUnwell == false && (status?.energy ?: 0) > 25)
            CompanionBond.habit(pet, home, bond) else null
        val user = CompanionPreferences(requireContext()).userName
        val visit: CompanionMemory? = scene?.memory?.takeIf { it.pet == pet && home != null }
        val routine: SharedHabit? = visit?.sharedHabit()
        val memory = visit?.recall()
        greeting?.text = if (scene?.isTravelling == true) getString(R.string.adventure_travel, name,
            getString(ExpeditionDestination.find(lastWorld.expedition?.destination.orEmpty())?.title ?: R.string.adventures_title))
        else if (routine != null && scene?.isUnwell == false && (status?.energy ?: 0) > 25)
            CompanionGreetings.habitual(requireContext(), pet, name, user, routine)
        else if (memory != null && scene?.isUnwell == false && (status?.energy ?: 0) > 25)
            CompanionGreetings.remembered(requireContext(), pet, name, user, memory)
        else CompanionGreetings.home(requireContext(), name, user, bond, pet, habit)
    }

    private fun growthPetName(pet: PetType): String {
        val home = lastWorld.home?.takeIf { it.petId == pet.name.lowercase() }
        return home?.nickname?.takeIf { it.isNotBlank() } ?: getString(pet.displayNameResId)
    }

    /**
     * Home shows the growth card only after the household has been adopted and never during
     * the first-run introduction or first-home guide. Unadopted homes (adoptedAt == 0) stay
     * hidden; the stage itself comes from PetStageRegistry via getGrowthProgress.
     */
    private fun shouldOfferGrowthCard(pet: PetType): Boolean {
        if (!isAdded) return false
        val home = lastWorld.home?.takeIf { it.petId == pet.name.lowercase() } ?: return false
        if (home.adoptedAt <= 0L) return false
        val preferences = CompanionPreferences(requireContext())
        return preferences.canShowGrowthFor(home.petId)
    }

    private fun renderGrowth(): Unit {
        val card: GrowthCardView = growthCard ?: return
        if (!isAdded) return
        val pet: PetType = model.pet.value
        if (!shouldOfferGrowthCard(pet)) {
            card.visibility = View.GONE
            return
        }
        val bond: Int = model.status.value?.bond ?: 0
        val progress = AppServices.repository(requireContext()).getGrowthProgress(pet, bond)
        // Home is the only Home/profile screen on this branch, so it also shows the adult state.
        card.render(progress, growthPetName(pet), showAdult = true)
    }

    /**
     * Base companions selected from Pals are not passed through the first-run chooser.
     * Mark the first visit to an unadopted home as its adoption so a fresh pet with a
     * complete pack can start as BABY. Only pets whose pack is complete are handled here
     * for now; existing homes (adoptedAt > 0) never reach this branch.
     */
    private fun ensureHomeAdopted(pet: PetType, home: com.pixelpals.app.database.CompanionHomeEntity): Unit {
        if (home.adoptedAt > 0L) return
        val preferences = CompanionPreferences(requireContext())
        if (!preferences.hasSeenIntroduction) return
        if (!BabyPackGuard.isComplete(requireContext().assets, pet)) return
        if (model.busy.value || autoAdoptPet == pet) return
        autoAdoptPet = pet
        val fallbackName = getString(pet.displayNameResId)
        model.perform { model.repository.adopt(pet, home.nickname.ifBlank { fallbackName }) }
    }

    /** Re-binds the room only when the pet or its visible stage actually changed. */
    private fun syncStageIfNeeded(): Unit {
        if (scene == null || !isAdded) return
        val pet: PetType = model.pet.value
        if (currentPet != pet || loadedStage != PetStageRegistry.stageOf(pet) || loadedLook != hasLook(pet) ||
            loadedAlternative != PetLook.alternative(pet)) bindPet(pet)
    }

    private fun confirmEvolution(): Unit {
        if (!isAdded) return
        val pet: PetType = model.pet.value
        GrowthDialogs.showConfirmEvolution(requireContext(), growthPetName(pet)) {
            evolutionLauncher.launch(EvolutionActivity.createIntent(requireContext(), pet))
        }
    }

    private fun openCare(action: CareSceneAction? = null, objectId: String? = null, answersSignal: Boolean = false): Unit {
        if (lastWorld.expedition?.petId == model.pet.value.name.lowercase()) return
        dismissVisitNotice()
        val answered: Boolean = answersSignal || (action != null && scene?.currentSignal() == action)
        webFeeding?.cancel()
        pendingCareObject = objectId
        isCareOpen = true
        renderFirstHomeGuide(null, false)
        UiMotion.finish(scene)
        scene?.beginCarePresentation()
        scene?.visibility = View.GONE
        panel?.visibility = View.VISIBLE
        panel?.resumePresentation()
        careModel?.refresh()
        action?.let { panel?.start(it, answersSignal = answered) }
        panel?.let(::revealContent)
        UiMotion.enter(panel)
    }

    private fun closeCare(): Unit {
        val returning = isCareOpen && isResumed
        pendingCareObject = null
        if (isCareOpen) {
            isCareOpen = false
            renderFirstHomeGuide(lastWorld.home, lastWorld.expedition?.petId == model.pet.value.name.lowercase())
        }
        if (returning) (activity as? com.pixelpals.app.MainActivity)?.scheduleReview()
        renderDebugStage()
        if (returning) { syncStageIfNeeded(); refreshLook() }
        UiMotion.finish(panel)
        panel?.pausePresentation()
        panel?.visibility = View.GONE
        scene?.visibility = View.VISIBLE
        scene?.resume()
        if (returning) UiMotion.enter(scene)
    }

    private fun showAdoption(): Unit {
        if (!isAdded || childFragmentManager.isStateSaved || childFragmentManager.findFragmentByTag(PetNameDialogFragment.TAG) != null) return
        PetNameDialogFragment.create(model.pet.value, lastWorld.home?.nickname.orEmpty())
            .show(childFragmentManager, PetNameDialogFragment.TAG)
    }

    private fun showDecorations(): Unit {
        val view: HomeSceneView = scene ?: return
        if (view.isEditing) return
        view.isEditing = true
        revealContent(view)
    }

    /**
     * Tray of owned decorations that are not currently in the room. Placed
     * objects are selected directly in the scene, so the tray stays short.
     */
    private fun refreshDecorationTray(): Unit {
        val tray: LinearLayout = decorationTray ?: return
        if (!isAdded) return
        val context = requireContext()
        val pet: PetType = model.pet.value
        val placedIds: Set<String> = lastWorld.placements.map { it.decorationId }.toSet()
        val available: List<Decoration> = lastWorld.inventory
            .mapNotNull { DecorationCatalog.find(it.decorationId) }
            .filter { it.id !in placedIds }
        val key: String = pet.name + ":" + available.joinToString(",") { it.id }
        if (key == decorationTrayKey) return
        decorationTrayKey = key
        tray.removeAllViews()
        if (available.isEmpty()) {
            decorationTrayScroll?.visibility = View.GONE
            decorationTrayEmpty?.visibility = View.VISIBLE
            return
        }
        decorationTrayScroll?.visibility = View.VISIBLE
        decorationTrayEmpty?.visibility = View.GONE
        available.forEach { item ->
            val title: String = DecorationPresentation.title(context, item, pet)
            val chip: Button = Button(context).apply {
                text = title
                isAllCaps = false
                textSize = 13f
                setTextColor(ContextCompat.getColor(context, R.color.text_primary))
                minHeight = context.resources.getDimensionPixelSize(R.dimen.touch_min)
                setPadding(HomeUi.dp(context, 12), HomeUi.dp(context, 6), HomeUi.dp(context, 12), HomeUi.dp(context, 6))
                background = HomeUi.surface(
                    ContextCompat.getColor(context, R.color.surface_elevated),
                    HomeUi.dp(context, 16).toFloat(),
                ).apply {
                    setStroke(HomeUi.dp(context, 1), ContextCompat.getColor(context, R.color.surface_subtle))
                }
                setOnClickListener {
                    val view: HomeSceneView = scene ?: return@setOnClickListener
                    if (view.pet != pet || pet != model.pet.value || !view.isEditing) return@setOnClickListener
                    if (HomeGrid.full(lastWorld.placements)) {
                        fullRoom.show(context, pet, item, lastWorld.placements, model) {
                            if (scene === view && view.pet == pet) view.clearEditSelection()
                        }
                    } else {
                        view.beginPlacement(item.id)
                        revealContent(view)
                    }
                }
            }
            tray.addView(chip, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                marginEnd = HomeUi.dp(context, 6)
                topMargin = HomeUi.dp(context, 2)
                bottomMargin = HomeUi.dp(context, 2)
            })
        }
    }

    private fun chooseDesktopObject(): Unit {
        val pet: PetType = model.pet.value
        val home = lastWorld.home ?: return
        if (home.petId != pet.name.lowercase()) return
        val owned = lastWorld.inventory.map { it.decorationId }.toSet()
        val choices = DecorationCatalog.all.filter { it.use.desktop && it.id in owned }
        val labels = listOf(getString(R.string.home_desktop_none)) +
            choices.map { DecorationPresentation.title(requireContext(), it, pet) }
        val selected = choices.indexOfFirst { it.id == home.desktopObject } + 1
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.home_desktop_discovery)
            .setSingleChoiceItems(labels.toTypedArray(), selected) { dialog, index ->
                dialog.dismiss()
                if (pet != model.pet.value || index == selected) return@setSingleChoiceItems
                val next = if (index == 0) "" else choices[index - 1].id
                model.perform {
                    if (!model.repository.changeDesktopObject(pet, home.desktopObject, next)) model.error.value = true
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun updateDecorationHint(id: String?): Unit {
        if (!isAdded) return
        val pet = model.pet.value
        desktopObjectButton?.apply {
            val selected = DecorationCatalog.desktop(lastWorld.home?.desktopObject.orEmpty())
            text = if (selected == null) getString(R.string.home_desktop_object)
                else getString(R.string.home_desktop_selected, DecorationPresentation.title(context, selected, pet))
        }
        val item: Decoration? = id?.let(DecorationCatalog::find)
        val placed: Boolean = id != null && lastWorld.placements.any { it.decorationId == id }
        val hint: String = when {
            HomeGrid.full(lastWorld.placements) && placed -> getString(R.string.home_full_selected)
            HomeGrid.full(lastWorld.placements) -> getString(R.string.home_full_edit)
            item == null -> getString(R.string.home_decorate_hint)
            placed -> getString(
                R.string.home_decorate_move_hint,
                DecorationPresentation.title(requireContext(), item, model.pet.value),
            )
            else -> getString(
                R.string.home_decorate_place_hint,
                DecorationPresentation.title(requireContext(), item, model.pet.value),
            )
        }
        decorationHint?.text = hint
        decorationRemove?.apply {
            isEnabled = placed
            alpha = if (placed) 1f else .45f
        }
    }

    private fun removeSelectedDecoration(): Unit {
        val id: String = editingDecorationId ?: return
        if (!isAdded) return
        if (lastWorld.placements.none { it.decorationId == id }) return
        val pet: PetType = model.pet.value
        scene?.clearEditSelection()
        editingDecorationId = null
        updateDecorationHint(null)
        model.perform { model.repository.store(pet, id) }
    }

    private fun showTreasures() {
        val pet = model.pet.value
        val context = requireContext()
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val items = AppServices.repository(context).getTreasureCollection(pet).items.filter { it.isDiscovered }
                if (!isAdded || model.pet.value != pet) return@launch
                if (items.isEmpty()) {
                    com.google.android.material.dialog.MaterialAlertDialogBuilder(context).setTitle(R.string.home_exhibit_treasure)
                        .setMessage(R.string.home_exhibit_empty).setPositiveButton(android.R.string.ok, null).show()
                    return@launch
                }
                val ids = listOf<String?>(null, "") + items.map { it.id }
                val labels = listOf(getString(R.string.home_exhibit_auto), getString(R.string.home_exhibit_none)) +
                    items.map { if (android.graphics.Paint().hasGlyph(it.emoji)) "${it.emoji} ${it.name}" else it.name }
                val checked = ids.indexOf(lastWorld.home?.selectedTreasureId)
                com.google.android.material.dialog.MaterialAlertDialogBuilder(context).setTitle(R.string.home_exhibit_treasure)
                    .setSingleChoiceItems(labels.toTypedArray(), checked) { dialog, index ->
                        if (model.pet.value == pet) model.perform {
                            check(model.repository.selectTreasure(pet, ids[index]))
                        }
                        dialog.dismiss()
                    }.setNegativeButton(android.R.string.cancel, null).show()
            } catch (exception: CancellationException) { throw exception
            } catch (_: Exception) { model.error.value = true }
        }
    }

    private fun showEnvironments(): Unit {
        val pet: PetType = model.pet.value
        val rooms = scene?.themes
        if (rooms == null) {
            AlertDialog.Builder(requireContext()).setTitle(R.string.home_environment)
                .setItems(HomeEnvironment.entries.map { getString(it.title) }.toTypedArray()) { _, index ->
                    model.perform { model.repository.setEnvironment(pet, HomeEnvironment.entries[index]) }
                }.show()
            return
        }
        viewLifecycleOwner.lifecycleScope.launch {
            val owned = rooms.owned()
            val choices = RoomThemes.catalogue.filter { it.product in owned }
            val previous = rooms.current(pet)?.product
            if (!isResumed || model.pet.value != pet) return@launch
            val labels = HomeEnvironment.entries.map { getString(it.title) } + choices.map { getString(it.title) }
            AlertDialog.Builder(requireContext()).setTitle(R.string.home_environment)
                .setItems(labels.toTypedArray()) { _, index ->
                    if (!isResumed || model.pet.value != pet) return@setItems
                    val free = HomeEnvironment.entries.getOrNull(index)
                    val offer = choices.getOrNull(index - HomeEnvironment.entries.size)
                    model.perform {
                        if (!rooms.select(pet, previous, offer?.product)) {
                            model.error.value = true
                            return@perform
                        }
                        if (free != null) model.repository.setEnvironment(pet, free)
                        if (isResumed && model.pet.value == pet) refreshRoomWall()
                    }
                }.show()
        }
    }

    /** Actions below the room must bring their destination into view, including at large text sizes. */
    private fun revealContent(target: View): Unit {
        target.doOnLayout {
            val scroll: ScrollView = view as? ScrollView ?: return@doOnLayout
            if ((target.parent !== content && (target.parent as? InvitationRoom)?.parent !== content) ||
                target.visibility != View.VISIBLE) return@doOnLayout
            val bounds = android.graphics.Rect()
            target.getDrawingRect(bounds)
            scroll.offsetDescendantRectToMyCoords(target, bounds)
            if (!UiMotion.enabled(requireContext())) scroll.scrollTo(0, bounds.top)
            else scroll.smoothScrollTo(0, bounds.top)
        }
    }

    private fun requestDesktop(): Unit {
        val context = requireContext()
        val pet = model.pet.value
        if (isCareOpen || lastWorld.expedition?.petId == pet.name.lowercase()) return
        if (!Settings.canDrawOverlays(context)) {
            val name = lastWorld.home?.takeIf { it.petId == pet.name.lowercase() }?.nickname
                ?.takeIf { it.isNotBlank() } ?: getString(pet.displayNameResId)
            val label = context.applicationInfo.loadLabel(context.packageManager)
            AlertDialog.Builder(context)
                .setTitle(getString(R.string.home_permission_title, name))
                .setMessage(getString(R.string.home_permission, label))
                .setNegativeButton(R.string.home_permission_later, null)
                .setPositiveButton(R.string.home_permission_open) { _, _ -> openDesktopSettings() }
                .show()
            return
        }
        PetService.requestPetChange(context, pet)
        if (!SelectedPetStore(context).isPetEnabled()) {
            notifyUser(R.string.home_desktop_error)
            return
        }
        val preferences = CompanionPreferences(context)
        if (preferences.firstHomePet == pet.name.lowercase()) {
            preferences.finishFirstHome()
            renderFirstHomeGuide(lastWorld.home, false)
            renderGrowth()
        }
        requireActivity().moveTaskToBack(true)
    }

    private fun openDesktopSettings() {
        val context = requireContext()
        val permission = com.pixelpals.app.core.overlay.OverlayPermissionIntent
        for (intent in listOf(permission.create(context), permission.appDetails(context))) {
            try {
                desktopPermissionLauncher.launch(intent)
                return
            } catch (_: android.content.ActivityNotFoundException) {
                // Some launchers only expose the app details page.
            } catch (_: SecurityException) {
                // Try the less specific system page when an OEM blocks the direct link.
            }
        }
        notifyUser(R.string.home_desktop_error)
    }

    private fun sharePostcard() {
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.home_share)
            .setItems(arrayOf(getString(R.string.invite_only_card), getString(R.string.invite_with_card))) { _, index ->
                sendPostcard(index == 1)
            }.setNegativeButton(android.R.string.cancel, null).show()
    }

    private fun sendPostcard(invite: Boolean) {
        val view: HomeSceneView = scene ?: return
        if (postcardJob?.isActive == true) return
        postcardButton?.isEnabled = false
        postcardJob = viewLifecycleOwner.lifecycleScope.launch {
            try {
                if (invite) {
                    val card = PostcardExporter.prepare(requireContext(), view,
                        getString(R.string.home_postcard, getString(model.pet.value.displayNameResId)))
                    if (isResumed) previewInvite(card)
                } else PostcardExporter.share(requireContext(), view,
                    getString(R.string.home_postcard, lastWorld.home?.nickname?.ifBlank { null } ?: getString(model.pet.value.displayNameResId)))
            } catch (exception: CancellationException) { throw exception
            } catch (_: Exception) { model.error.value = true
            } finally { postcardButton?.isEnabled = true }
        }
    }

    private fun notifyUser(resource: Int): Unit { if (isAdded) Toast.makeText(requireContext(), resource, Toast.LENGTH_LONG).show() }

    /**
     * Registra un cuidado completado en Inicio (panel de escenas o alimentación de
     * Tela con la telaraña) en el progreso global: +1 interacción y +5 XP, con
     * volcado inmediato. El overlay ya registra sus propios toques en PetView y no
     * se duplica aquí.
     */
    private fun recordCompletedCare(): Unit {
        if (!isAdded) return
        val progress: PetProgress = PetProgress(requireContext())
        progress.trackInteraction()
        progress.flush()
        renderGrowth()
    }

    /** The store may have changed just the wall while the pet and atlas stayed alive. */
    private fun refreshRoomWall() {
        val room = scene ?: return
        val rooms = room.themes ?: return
        val owner = model.pet.value
        wallJob?.cancel()
        wallJob = viewLifecycleOwner.lifecycleScope.launch {
            loadJob?.join()
            if (room !== scene || !isResumed || !room.isPetLoaded || model.pet.value != owner) return@launch
            val wall = rooms.load(owner)
            if (room === scene && isResumed && model.pet.value == owner) {
                room.showRoomWall(owner, wall)
                room.invalidate()
            }
        }
    }

    override fun onResume(): Unit {
        super.onResume()
        finishDecorating.isEnabled = scene?.isEditing == true
        growthCard?.resetCtaDismissal()
        model.refresh()
        syncStageIfNeeded()
        renderGreeting()
        renderGrowth()
        careModel?.setRoomVisible(true)
        val restoreScene: Boolean = petSceneReleased
        petSceneReleased = false
        scene?.resume()
        refreshEquipment(model.pet.value)
        if (restoreScene) currentPet?.let(::loadScene) else {
            refreshLook()
            if (loadJob?.isActive != true) refreshRoomWall()
        }
    }
    /** A quick tab switch keeps the animation alive. Never interrupt a furniture edit. */
    internal fun releaseHiddenRoomForStore() {
        if (isHidden && !isResumed && !isCareOpen && scene?.isEditing == false) releaseRoomArt()
    }

    private fun releaseRoomArt() {
        if (!petSceneReleased && scene != null && currentPet != null) {
            loadJob?.cancel()
            loadJob = null
            identity?.identityFrame = null
            scene?.releasePet()
            petSceneReleased = true
        }
    }

    override fun onStop(): Unit {
        releaseRoomArt()
        super.onStop()
    }
    override fun onPause() {
        wallJob?.cancel()
        fullRoom.dismiss()
        lookJob?.cancel()
        dismissVisitNotice()
        // Other tabs keep Home STARTED. They must handle Back themselves.
        finishDecorating.isEnabled = false
        desktopPermissionJob?.cancel()
        postcardJob?.cancel()
        webFeeding?.cancel()
        closeCare()
        needs?.finishTransition()
        UiMotion.finish(identity)
        UiMotion.finish(decorationControls)
        UiMotion.finish(decorateRow)
        UiMotion.finish(scene)
        scene?.pause()
        careModel?.setRoomVisible(false)
        super.onPause()
    }
    override fun onDestroyView(): Unit {
        fullRoom.dismiss()
        dismissVisitNotice()
        scene?.onVisitBlocked = null
        requireView().context.unregisterReceiver(unlockReceiver)
        introductionDialog?.dismiss()
        introductionDialog = null
        offeredIntroduction = false
        loadJob?.cancel(); treasureJob?.cancel(); closeCare(); scene?.pause(); careModel?.setRoomVisible(false)
        webFeeding?.cancel(); webFeeding = null; webButton = null
        signatureButton = null
        furnitureButton = null
        firstHomeGuide = null
        videoEntry = null
        videoAvailable = false
        loadingRoom = null
        personalityView = null
        scene = null; panel = null; content = null; identity = null; needs = null
        postcardJob?.cancel(); postcardJob = null; postcardButton = null
        finishDecorating.isEnabled = false
        decorationControls = null; greeting = null; favorite = null; travel = null; careButton = null; errorText = null; currentPet = null
        decorateRow = null; decorationHint = null; decorationTray = null; decorationRemove = null
        desktopObjectButton = null
        decorationTrayScroll = null; decorationTrayEmpty = null
        editingDecorationId = null; decorationTrayKey = null
        lookJob = null
        growthCard = null; loadedStage = null; debugStageSwitch = null
        loadedAlternative = null
        loadedLook = false
        petSceneReleased = false
        super.onDestroyView()
    }
}
