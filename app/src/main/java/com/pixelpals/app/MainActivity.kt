package com.pixelpals.app

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.pixelpals.app.core.ads.AppOpenAdController
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.review.PendingReviewMomentPolicy
import com.pixelpals.app.core.review.PendingReviewMomentStore
import com.pixelpals.app.core.review.PlayReviewLauncher
import com.pixelpals.app.core.review.ReviewLaunchOutcome
import com.pixelpals.app.core.review.ReviewPromptInput
import com.pixelpals.app.core.review.ReviewUsageStore
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.databinding.ActivityRootBinding
import com.pixelpals.app.feature.store.StoreFragment
import com.pixelpals.app.navigation.PixelPalsDestination
import com.pixelpals.app.navigation.RootDestinationReducer
import com.pixelpals.app.navigation.RootNavigationController
import com.pixelpals.app.navigation.RootNavigator
import com.pixelpals.app.navigation.StoreSection
import com.pixelpals.app.status.CareAction
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity(), RootNavigator {
    companion object {
        private const val EXTRA_DESTINATION: String = "root_destination"
        private const val EXTRA_STORE_SECTION: String = "root_store_section"
        private const val EXTRA_CARE_ACTION: String = "suggested_care_action"
        private const val EXTRA_CARE_PET_ID: String = "pet_care_pet_id"
        private const val STATE_DESTINATION: String = "state_root_destination"
        private const val STATE_STORE_SECTION: String = "state_store_section"

        fun createIntent(
            context: Context,
            destination: PixelPalsDestination,
            storeSection: StoreSection? = null,
        ): Intent = Intent(context, MainActivity::class.java).apply {
            putExtra(EXTRA_DESTINATION, destination.name)
            storeSection?.let { putExtra(EXTRA_STORE_SECTION, it.name) }
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }

        /** Deep link used by care reminders: Home opens the requested care action. */
        fun createCareIntent(context: Context, petType: PetType, action: CareAction): Intent =
            createIntent(context, PixelPalsDestination.HOME).apply {
                putExtra(EXTRA_CARE_ACTION, action.name)
                putExtra(EXTRA_CARE_PET_ID, petType.name.lowercase())
            }
    }

    private lateinit var binding: ActivityRootBinding
    private lateinit var bottomNavigation: BottomNavigationView
    private lateinit var navigationController: RootNavigationController
    private var currentDestination: PixelPalsDestination? = null
    private val appOpenAdController: AppOpenAdController by lazy {
        AppOpenAdController.getInstance(applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.pixelpals.app.core.ui.SecureWindow.hideOverlayWindows(window)
        if (BuildConfig.DEBUG) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        setTitle(R.string.app_name)
        configureEdgeToEdge()
        binding = ActivityRootBinding.inflate(layoutInflater)
        setContentView(binding.root)
        bottomNavigation = findViewById(R.id.bottomNavigation)
        clearPetAfterTaskManagerStop()
        // El proceso pudo arrancar de nuevo tras una muerte del servicio (LMK, OEM,
        // reinicio): si el overlay no está corriendo, no dejamos `pet_enabled` huérfano.
        PetService.reconcileEnabledState(this)
        applySystemBarInsets()
        navigationController = RootNavigationController(supportFragmentManager, R.id.rootContent)
        configureBottomNavigation()
        configureBackNavigation()
        val requestedDestination: PixelPalsDestination = RootDestinationReducer.restore(
            savedInstanceState?.getString(STATE_DESTINATION),
            intent.getStringExtra(EXTRA_DESTINATION),
        )
        val requestedSection: StoreSection? = savedInstanceState
            ?.getString(STATE_STORE_SECTION)
            ?.let(::parseStoreSection)
            ?: parseStoreSection(intent)
        showDestination(requestedDestination, requestedSection, false)
        handleCareDeepLink(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val destination: PixelPalsDestination = RootDestinationReducer.parse(
            intent.getStringExtra(EXTRA_DESTINATION),
        ) ?: PixelPalsDestination.HOME
        showDestination(destination, parseStoreSection(intent), currentDestination != destination)
        handleCareDeepLink(intent)
    }

    private fun handleCareDeepLink(source: Intent) {
        val action: String = source.getStringExtra(EXTRA_CARE_ACTION) ?: return
        val petId: String? = source.getStringExtra(EXTRA_CARE_PET_ID)
        source.removeExtra(EXTRA_CARE_ACTION)
        source.removeExtra(EXTRA_CARE_PET_ID)
        if (currentDestination != PixelPalsDestination.HOME) navigate(PixelPalsDestination.HOME)
        val home: HomeFragment? = supportFragmentManager
            .findFragmentByTag(PixelPalsDestination.HOME.fragmentTag) as? HomeFragment
        home?.openCareFromDeepLink(petId, action)
    }

    override fun onResume() {
        super.onResume()
        ReviewUsageStore(this).recordSession()
        consumePendingReviewMoment()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        currentDestination?.let { outState.putString(STATE_DESTINATION, it.name) }
        if (currentDestination == PixelPalsDestination.STORE) {
            val storeFragment: StoreFragment? = supportFragmentManager
                .findFragmentByTag(PixelPalsDestination.STORE.fragmentTag) as? StoreFragment
            storeFragment?.getCurrentSection()?.let { section ->
                outState.putString(STATE_STORE_SECTION, section.name)
            }
        }
        super.onSaveInstanceState(outState)
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        appOpenAdController.onUserInteraction()
    }

    override fun navigate(destination: PixelPalsDestination, storeSection: StoreSection?) {
        showDestination(destination, storeSection, currentDestination != destination)
    }

    private fun showDestination(
        destination: PixelPalsDestination,
        storeSection: StoreSection?,
        isAnimated: Boolean,
    ) {
        if (currentDestination == destination && storeSection == null) return
        val target: Fragment = navigationController.show(
            destination = destination,
            isAnimated = isAnimated && com.pixelpals.app.feature.home.UiMotion.enabled(this),
        )
        currentDestination = destination
        bottomNavigation.menu.findItem(destination.menuId).isChecked = true
        if (target is StoreFragment && storeSection != null) {
            target.selectSection(storeSection)
        }
    }

    private fun configureBottomNavigation() {
        bottomNavigation.setOnItemSelectedListener { item ->
            val destination: PixelPalsDestination = PixelPalsDestination.entries
                .firstOrNull { it.menuId == item.itemId }
                ?: return@setOnItemSelectedListener false
            if (destination != currentDestination) navigate(destination)
            true
        }
    }

    private fun configureBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val target: PixelPalsDestination? = currentDestination
                    ?.let(RootDestinationReducer::backTarget)
                if (target != null) {
                    navigate(target)
                    return
                }
                isEnabled = false
                onBackPressedDispatcher.onBackPressed()
                isEnabled = true
            }
        })
    }

    private fun parseStoreSection(intent: Intent): StoreSection? {
        return parseStoreSection(intent.getStringExtra(EXTRA_STORE_SECTION))
    }

    private fun parseStoreSection(value: String?): StoreSection? {
        return StoreSection.entries.firstOrNull { it.name == value }
    }

    private fun clearPetAfterTaskManagerStop() {
        val store = SelectedPetStore(this)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || !store.isPetEnabled()) return
        val enabledAt: Long = store.getPetEnabledAt() ?: return
        val manager: ActivityManager = getSystemService(ActivityManager::class.java) ?: return
        val lastExit = manager.getHistoricalProcessExitReasons(packageName, 0, 1).firstOrNull()
        if (lastExit?.reason == ApplicationExitInfo.REASON_USER_REQUESTED && lastExit.timestamp >= enabledAt) {
            store.setPetEnabled(false)
        }
    }

    private fun consumePendingReviewMoment() {
        val store = PendingReviewMomentStore(this)
        // Peek first: deleting before the eligibility check used to throw
        // away moments from users who were not eligible yet that day.
        val pending = store.peek() ?: return
        if (PendingReviewMomentPolicy.isExpired(pending, System.currentTimeMillis())) {
            store.clear()
            return
        }
        val pet: PetType = PetType.entries.firstOrNull { it.name.lowercase() == pending.petId } ?: return
        lifecycleScope.launch {
            val home = AppServices.companions(this@MainActivity).dao.getHome(pending.petId) ?: return@launch
            val status = AppServices.repository(this@MainActivity).getStatusSnapshot(pet)
            PlayReviewLauncher(this@MainActivity).maybeLaunch(
                this@MainActivity,
                ReviewPromptInput(
                    moment = pending.moment,
                    firstSeenAt = home.adoptedAt,
                    bond = status.bond,
                    careStreakDays = status.careStreakDays,
                    eventAt = pending.eventAt,
                ),
            ) { outcome: ReviewLaunchOutcome ->
                // El pendiente solo se consume cuando Play confirma que el
                // flujo se lanzó. Si falla (sin Play/red) la reserva se revierte
                // y el momento se conserva hasta caducar para reintentarlo en
                // el próximo primer plano; pedir el flujo (STARTED) tampoco
                // borra nada todavía. Solo se borra si sigue siendo el mismo
                // momento que se lanzó (no uno más nuevo grabado entretanto).
                if (PendingReviewMomentPolicy.shouldClearOnOutcome(outcome, pending, store.peek())) {
                    store.clear()
                }
            }
        }
    }

    private fun configureEdgeToEdge() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = ContextCompat.getColor(this, R.color.surface_base)
        window.navigationBarColor = ContextCompat.getColor(this, R.color.surface_base)
        com.pixelpals.app.core.ui.applySystemBarAppearance(this)
    }

    private fun applySystemBarInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsetsCompat.Builder(insets).setInsets(WindowInsetsCompat.Type.systemBars(), androidx.core.graphics.Insets.NONE).build()
        }
        ViewCompat.requestApplyInsets(binding.root)
    }
}
