package com.pixelpals.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import java.io.ByteArrayOutputStream
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.Toast
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.pixelpals.app.data.backup.ProgressBackup
import com.pixelpals.app.data.backup.ProgressBackupCodec
import com.pixelpals.app.data.backup.ProgressBackupManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date
import com.pixelpals.app.core.analytics.AnalyticsTracker
import com.pixelpals.app.core.ads.GoogleMobileAdsConsentManager
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.feature.home.CompanionPreferences
import com.pixelpals.app.feature.home.HomeUi
import com.pixelpals.app.feature.home.UserNameDialogFragment
import com.pixelpals.app.data.prefs.SelectedPetStore
import com.pixelpals.app.databinding.ActivityMainBinding
import com.pixelpals.app.feature.treasure.TreasureAlbumActivity
import com.pixelpals.app.navigation.PixelPalsDestination
import com.pixelpals.app.navigation.RootNavigator
import com.pixelpals.app.status.PetDashboardActivity
import com.pixelpals.app.notifications.PetCareNotificationManager
import com.pixelpals.app.notifications.PetCareNotificationScheduler
import com.pixelpals.app.notifications.PetCareReminderPreferences
import com.pixelpals.app.core.review.PlayReviewLauncher

class SettingsFragment : Fragment() {
    companion object {
        private const val STATE_HAS_ANIMATED: String = "home_has_animated"
        private const val PERMISSIONS_PREFS: String = "pixelpals_permissions"
        private const val MAX_BACKUP_FILE_BYTES: Long = 2L * 1024L * 1024L
        private const val REQUESTED_NOTIFICATIONS: String = "requested_notifications"
    }

    private var bindingReference: ActivityMainBinding? = null
    private val binding: ActivityMainBinding
        get() = requireNotNull(bindingReference)
    private val analytics: AnalyticsTracker by lazy { AppServices.analytics(requireContext()) }
    private val selectedPetStore: SelectedPetStore by lazy { SelectedPetStore(requireContext()) }
    private val careReminderPreferences: PetCareReminderPreferences by lazy {
        PetCareReminderPreferences(requireContext())
    }
    private var hasAnimated: Boolean = false
    private var isSyncingCareReminders: Boolean = false
    private val preferences: CompanionPreferences by lazy { CompanionPreferences(requireContext()) }
    private val consentManager: GoogleMobileAdsConsentManager by lazy {
        GoogleMobileAdsConsentManager.getInstance(requireContext())
    }
    private val overlayPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        updatePermissionUi()
    }

    private val exportProgressLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> if (uri != null) exportProgress(uri) }

    private val importProgressLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) previewImport(uri) }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            syncCareReminderUi()
        } else if (careReminderPreferences.isOptedIn()) {
            // The user asked for reminders but declined the permission:
            // keep the switch honest instead of silently doing nothing.
            careReminderPreferences.setEnabled(false)
            binding.switchCareReminders.isChecked = false
            PetCareNotificationScheduler.cancel(requireContext())
        }
        updatePermissionUi()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hasAnimated = savedInstanceState?.getBoolean(STATE_HAS_ANIMATED) ?: false
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val inflatedBinding: ActivityMainBinding = ActivityMainBinding.inflate(inflater, container, false)
        bindingReference = inflatedBinding
        return inflatedBinding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        configureIdentity()
        configureQuickPreferences()
        configureRestSettings()
        configurePrivacyOptions()
        configureLanguageSelector()
        configureActions()
        configureCareReminders()
        updatePermissionUi()
        if (!hasAnimated) {
            animateEntrance()
            hasAnimated = true
        }
    }

    override fun onResume() {
        super.onResume()
        refreshUserNameButton()
        PetService.refreshNotificationChannel(requireContext())
        PetCareNotificationManager.createChannel(requireContext())
        updatePermissionUi()
        syncCareReminderUi()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(STATE_HAS_ANIMATED, hasAnimated)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroyView() {
        bindingReference = null
        super.onDestroyView()
    }

    private fun configureLanguageSelector() {
        updateLanguageSelector()
        binding.btnLanguageSystem.setOnClickListener {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
        }
        binding.btnLanguageEnglish.setOnClickListener {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("en"))
        }
        binding.btnLanguageSpanish.setOnClickListener {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("es"))
        }
    }

    private fun configureIdentity() {
        refreshUserNameButton()
        binding.btnUserName.setOnClickListener { showUserNameDialog() }
        parentFragmentManager.setFragmentResultListener(UserNameDialogFragment.RESULT, viewLifecycleOwner) { _, _ ->
            refreshUserNameButton()
        }
    }

    private fun refreshUserNameButton() {
        if (bindingReference == null) return
        binding.btnUserName.text = preferences.userName.takeIf { it.isNotEmpty() }
            ?.let { getString(R.string.identity_name_button_format, it) }
            ?: getString(R.string.identity_name_button_empty)
    }

    private fun showUserNameDialog() {
        if (parentFragmentManager.isStateSaved ||
            parentFragmentManager.findFragmentByTag(UserNameDialogFragment.TAG) != null
        ) return
        UserNameDialogFragment.create().show(parentFragmentManager, UserNameDialogFragment.TAG)
    }

    private fun configureQuickPreferences() {
        binding.switchSound.isChecked = preferences.sound
        binding.switchSound.setOnCheckedChangeListener { _, checked -> preferences.sound = checked }
        binding.switchHaptics.isChecked = preferences.haptics
        binding.switchHaptics.setOnCheckedChangeListener { _, checked -> preferences.haptics = checked }
        binding.switchReducedMotion.isChecked = preferences.reducedMotion
        binding.switchReducedMotion.setOnCheckedChangeListener { _, checked -> preferences.reducedMotion = checked }
    }

    private fun configureRestSettings() {
        binding.btnRestSettings.setOnClickListener { showRestSettings() }
    }

    private fun configurePrivacyOptions() {
        binding.btnPrivacyOptions.setOnClickListener {
            consentManager.showPrivacyOptionsForm(requireActivity()) { error ->
                if (error != null) Log.w("UMP", "Privacy options failed: ${error.message}")
                updatePrivacyOptionsVisibility()
            }
        }
        updatePrivacyOptionsVisibility()
        if (BuildConfig.ADS_ENABLED) {
            consentManager.gatherConsent(requireActivity()) { error ->
                if (error != null) Log.w("UMP", "Consent failed: ${error.errorCode} ${error.message}")
                updatePrivacyOptionsVisibility()
            }
        }
    }

    private fun updatePrivacyOptionsVisibility() {
        bindingReference?.btnPrivacyOptions?.visibility = if (
            BuildConfig.ADS_ENABLED && consentManager.isPrivacyOptionsRequired
        ) View.VISIBLE else View.GONE
    }

    private fun showRestSettings() {
        val context = requireContext()
        val content = HomeUi.column(context)
        content.addView(TextView(context).apply {
            setText(R.string.rest_description)
            setTextColor(ContextCompat.getColor(context, R.color.text_primary))
        })
        fun toggle(label: Int, initial: Boolean, change: (Boolean) -> Unit) {
            content.addView(SwitchCompat(context).apply {
                setText(label)
                isChecked = initial
                minHeight = HomeUi.dp(context, 48)
                setTextColor(ContextCompat.getColor(context, R.color.text_primary))
                setOnCheckedChangeListener { _, value -> change(value) }
            })
        }
        toggle(R.string.rest_follow_dnd, preferences.restSchedule.followDoNotDisturb) {
            preferences.restSchedule = preferences.restSchedule.copy(followDoNotDisturb = it)
        }
        toggle(R.string.rest_schedule_enabled, preferences.restSchedule.enabled) {
            preferences.restSchedule = preferences.restSchedule.copy(enabled = it)
        }
        fun timeButton(label: Int, start: Boolean) {
            val button = HomeUi.button(context, "") {}
            fun refresh() {
                val minute = if (start) preferences.restSchedule.startMinute else preferences.restSchedule.endMinute
                val time = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(
                    java.util.Calendar.getInstance().apply {
                        set(java.util.Calendar.HOUR_OF_DAY, minute / 60)
                        set(java.util.Calendar.MINUTE, minute % 60)
                    }.time,
                )
                button.text = context.getString(label, time)
            }
            refresh()
            button.setOnClickListener {
                val minute = if (start) preferences.restSchedule.startMinute else preferences.restSchedule.endMinute
                android.app.TimePickerDialog(
                    context,
                    { _, hour, minutes ->
                        val value = hour * 60 + minutes
                        preferences.restSchedule = if (start) preferences.restSchedule.copy(startMinute = value)
                        else preferences.restSchedule.copy(endMinute = value)
                        refresh()
                    },
                    minute / 60, minute % 60,
                    android.text.format.DateFormat.is24HourFormat(context),
                ).show()
            }
            content.addView(button)
        }
        timeButton(R.string.rest_start, true)
        timeButton(R.string.rest_end, false)
        AlertDialog.Builder(context)
            .setTitle(R.string.rest_settings)
            .setView(android.widget.ScrollView(context).apply { addView(content) })
            .setPositiveButton(R.string.home_close, null)
            .show()
    }

    private fun configureActions() {
        binding.btnOverlay.setOnClickListener { requestOverlayPermission() }
        binding.btnNotification.setOnClickListener { requestNotificationPermission() }
        binding.btnUsage.setOnClickListener {
            analytics.track("usage_access_requested")
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }
        binding.btnLaunch.setOnClickListener {
            analytics.track("main_launch_tapped")
            openPetSelection()
        }
        binding.btnStopPet.setOnClickListener {
            PetService.stopPet(requireContext())
            updatePermissionUi()
            Toast.makeText(requireContext(), getString(R.string.pet_stopped), Toast.LENGTH_SHORT).show()
        }
        binding.btnAlbum.setOnClickListener {
            analytics.track("album_opened")
            startActivity(Intent(requireContext(), TreasureAlbumActivity::class.java))
        }
        binding.btnDashboard.setOnClickListener {
            analytics.track("dashboard_opened_from_main")
            startActivity(Intent(requireContext(), PetDashboardActivity::class.java))
        }
        binding.btnExportProgress.setOnClickListener {
            exportProgressLauncher.launch("pixelpals-progress.json")
        }
        binding.btnImportProgress.setOnClickListener {
            importProgressLauncher.launch(arrayOf("application/json", "text/plain"))
        }
        binding.btnRateApp.setOnClickListener {
            PlayReviewLauncher.openStoreListing(requireContext())
        }
    }

    private fun exportProgress(uri: Uri) {
        val appContext: Context = requireContext().applicationContext
        val doneMessage: String = getString(R.string.backup_export_done)
        val failedMessage: String = getString(R.string.backup_failed)
        AppServices.applicationScope.launch {
            val ok = runCatching {
                withContext(Dispatchers.IO) {
                    // Serialization + checksum are CPU/IO work and can grow with long journals.
                    val backup = ProgressBackupManager(appContext).snapshot()
                    val text = ProgressBackupCodec.encode(backup)
                    appContext.contentResolver.openOutputStream(uri)?.use {
                        it.write(text.toByteArray(Charsets.UTF_8))
                    } ?: error("no output stream")
                }
            }.isSuccess
            if (isAdded) Toast.makeText(
                appContext,
                if (ok) doneMessage else failedMessage,
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    private fun previewImport(uri: Uri) {
        val appContext: Context = requireContext().applicationContext
        AppServices.applicationScope.launch {
            val backup: ProgressBackup? = runCatching {
                withContext(Dispatchers.IO) {
                    val text = readBackupText(appContext, uri) ?: error("backup too large or unreadable")
                    ProgressBackupCodec.decode(text)
                }
            }.getOrNull()
            if (!isAdded || activity == null) return@launch
            if (backup == null) {
                Toast.makeText(requireContext(), R.string.backup_import_invalid, Toast.LENGTH_LONG).show()
                return@launch
            }
            val date = DateFormat.getDateInstance().format(Date(backup.exportedAt))
            AlertDialog.Builder(requireContext())
                .setTitle(R.string.backup_import_title)
                .setMessage(getString(R.string.backup_import_message, date, backup.adoptedPets))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.backup_import_confirm) { _, _ -> restoreProgress(backup) }
                .show()
        }
    }

    private fun restoreProgress(backup: ProgressBackup) {
        val appContext: Context = requireContext().applicationContext
        val doneMessage: String = getString(R.string.backup_import_done)
        val failedMessage: String = getString(R.string.backup_failed)
        // Application scope + NonCancellable inside the manager: leaving Settings mid-import
        // must not leave the database restored while preferences/cosmetics stay old.
        AppServices.applicationScope.launch {
            val ok = runCatching {
                withContext(Dispatchers.IO) { ProgressBackupManager(appContext).restore(backup) }
            }.isSuccess
            Toast.makeText(
                appContext,
                if (ok) doneMessage else failedMessage,
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    private fun readBackupText(context: Context, uri: Uri): String? {
        val resolver = context.contentResolver
        val declaredLength: Long = resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
        if (declaredLength > MAX_BACKUP_FILE_BYTES) return null
        val stream = resolver.openInputStream(uri) ?: return null
        return stream.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8_192)
            var total: Long = 0L
            while (true) {
                val read: Int = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > MAX_BACKUP_FILE_BYTES) return null
                output.write(buffer, 0, read)
            }
            output.toString(Charsets.UTF_8.name())
        }
    }

    private fun configureCareReminders() {
        binding.switchCareReminders.isChecked = careReminderPreferences.isOptedIn()
        binding.switchCareReminders.setOnCheckedChangeListener { _, isChecked ->
            if (isSyncingCareReminders) return@setOnCheckedChangeListener
            careReminderPreferences.setEnabled(isChecked)
            if (isChecked && !hasNotificationPermission()) {
                requestNotificationPermission()
            }
            refreshCareReminderSchedule()
            updatePermissionUi()
            analytics.track("care_reminders_changed", mapOf("enabled" to isChecked.toString()))
        }
    }

    /** Keeps the switch and the WorkManager chain in sync with the real opt-in + permission. */
    private fun syncCareReminderUi() {
        if (bindingReference == null) return
        val optedIn: Boolean = careReminderPreferences.isOptedIn()
        if (binding.switchCareReminders.isChecked != optedIn) {
            isSyncingCareReminders = true
            binding.switchCareReminders.isChecked = optedIn
            isSyncingCareReminders = false
        }
        refreshCareReminderSchedule()
    }

    private fun refreshCareReminderSchedule() {
        if (careReminderPreferences.isEnabled(hasNotificationPermission())) {
            PetCareNotificationScheduler.schedule(requireContext())
        } else {
            PetCareNotificationScheduler.cancel(requireContext())
        }
    }

    private fun updateLanguageSelector() {
        val language: String? = AppCompatDelegate.getApplicationLocales().get(0)?.language
        binding.btnLanguageSystem.isChecked = language == null
        binding.btnLanguageEnglish.isChecked = language == "en"
        binding.btnLanguageSpanish.isChecked = language == "es"
    }

    private fun requestOverlayPermission() {
        if (Settings.canDrawOverlays(requireContext())) return
        analytics.track("overlay_permission_requested")
        try {
            overlayPermissionLauncher.launch(
                com.pixelpals.app.core.overlay.OverlayPermissionIntent.create(requireContext()),
            )
        } catch (_: android.content.ActivityNotFoundException) {
            overlayPermissionLauncher.launch(
                com.pixelpals.app.core.overlay.OverlayPermissionIntent.appDetails(requireContext()),
            )
        }
    }

    private fun requestNotificationPermission() {
        if (hasNotificationPermission()) {
            if (!PetCareNotificationManager.isCareChannelEnabled(requireContext())) {
                startActivity(Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, requireContext().packageName)
                    .putExtra(Settings.EXTRA_CHANNEL_ID, PetCareNotificationManager.CHANNEL_ID))
            }
            return
        }
        val needsRuntimePermission: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && ContextCompat.checkSelfPermission(
            requireContext(),
            Manifest.permission.POST_NOTIFICATIONS,
        ) != PackageManager.PERMISSION_GRANTED
        analytics.track("notification_permission_requested")
        if (needsRuntimePermission && !needsNotificationSettings()) {
            requireContext().getSharedPreferences(PERMISSIONS_PREFS, Context.MODE_PRIVATE)
                .edit().putBoolean(REQUESTED_NOTIFICATIONS, true).apply()
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, requireContext().packageName))
        }
    }

    private fun hasOverlayPermission(): Boolean = Settings.canDrawOverlays(requireContext())

    private fun hasNotificationPermission(): Boolean = PetCareNotificationManager.canNotify(requireContext())

    private fun needsNotificationSettings(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        val context = requireContext()
        val denied = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        val requested = context.getSharedPreferences(PERMISSIONS_PREFS, Context.MODE_PRIVATE)
            .getBoolean(REQUESTED_NOTIFICATIONS, false)
        return denied && requested && !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun hasUsageAccess(): Boolean = DesktopForegroundHelper.hasUsageAccess(requireContext())

    private fun updatePermissionUi() {
        if (bindingReference == null) return
        val isOverlayGranted: Boolean = hasOverlayPermission()
        val isNotificationGranted: Boolean = hasNotificationPermission()
        val isUsageGranted: Boolean = hasUsageAccess()
        renderPermissionUi(isOverlayGranted, isNotificationGranted, isUsageGranted)
    }

    private fun renderPermissionUi(
        isOverlayGranted: Boolean,
        isNotificationGranted: Boolean,
        isUsageGranted: Boolean,
    ) {
        updatePermissionSummary(isOverlayGranted, isNotificationGranted, isUsageGranted)
        updateOverlayCard(isOverlayGranted)
        updateNotificationCard(isNotificationGranted)
        updateUsageCard(isUsageGranted)
        // Choosing a companion no longer requires the overlay permission: the desktop
        // mode is optional and is only needed when the user wants the floating pet.
        binding.btnLaunch.isEnabled = true
        binding.btnLaunch.alpha = 1f
        val isPetEnabled: Boolean = selectedPetStore.isPetEnabled()
        binding.btnStopPet.isEnabled = isPetEnabled
        binding.btnStopPet.alpha = if (isPetEnabled) 1f else 0.5f
        binding.btnStopPet.text = getString(if (isPetEnabled) R.string.stop_pet else R.string.pet_stopped)
    }

    private fun updatePermissionSummary(
        isOverlayGranted: Boolean,
        isNotificationGranted: Boolean,
        isUsageGranted: Boolean,
    ) {
        val launchReason: String = when {
            !isOverlayGranted -> getString(R.string.launch_disabled_reason_overlay)
            !isNotificationGranted -> getString(R.string.launch_ready_without_notifications)
            else -> getString(R.string.launch_ready)
        }
        binding.txtLaunchReason.text = launchReason
        binding.txtLaunchReason.setTextColor(
            ContextCompat.getColor(
                requireContext(),
                if (isOverlayGranted) {
                    R.color.status_success_fg
                } else {
                    R.color.status_info_fg
                },
            ),
        )
        binding.btnLaunch.contentDescription = launchReason
        binding.txtPermissionSummary.text = getString(
            if (isUsageGranted) R.string.permissions_optional_label else R.string.usage_optional_note,
        )
    }

    private fun updateOverlayCard(isGranted: Boolean) {
        val color: Int = ContextCompat.getColor(
            requireContext(),
            if (isGranted) R.color.status_success_fg else R.color.coral_text,
        )
        binding.statusOverlay.text = getString(
            if (isGranted) R.string.permission_granted else R.string.permission_required,
        )
        binding.statusOverlay.setTextColor(color)
        binding.iconOverlay.setColorFilter(color)
        binding.btnOverlay.isEnabled = !isGranted
        binding.btnOverlay.alpha = if (isGranted) 0.5f else 1f
        binding.btnOverlay.text = getString(
            if (isGranted) R.string.permission_granted else R.string.grant_permission,
        )
    }

    private fun updateNotificationCard(isGranted: Boolean) {
        val color: Int = ContextCompat.getColor(
            requireContext(),
            if (isGranted) R.color.status_success_fg else R.color.coral_text,
        )
        binding.statusNotification.text = getString(
            if (isGranted) R.string.permission_granted else R.string.permission_optional,
        )
        binding.statusNotification.setTextColor(color)
        binding.iconNotification.setColorFilter(color)
        val channelBlocked: Boolean = isGranted && !PetCareNotificationManager.isCareChannelEnabled(requireContext())
        binding.btnNotification.visibility = if (isGranted && !channelBlocked) View.GONE else View.VISIBLE
        binding.btnNotification.isEnabled = !isGranted || channelBlocked
        binding.btnNotification.text = getString(
            when {
                channelBlocked -> R.string.care_channel_settings
                !isGranted && needsNotificationSettings() -> R.string.notification_open_settings
                else -> R.string.grant_permission
            },
        )
        binding.txtCareReminderSummary.setText(if (channelBlocked) R.string.care_channel_blocked else R.string.care_reminders_summary)
        // The switch stays usable without the permission: turning it on is
        // the opt-in and triggers the permission request.
        binding.switchCareReminders.isEnabled = true
    }

    private fun updateUsageCard(isGranted: Boolean) {
        val color: Int = ContextCompat.getColor(
            requireContext(),
            if (isGranted) R.color.status_success_fg else R.color.coral_text,
        )
        binding.statusUsage.text = getString(
            if (isGranted) R.string.permission_granted else R.string.permission_optional,
        )
        binding.statusUsage.setTextColor(color)
        binding.iconUsage.setColorFilter(color)
        binding.btnUsage.isEnabled = !isGranted
        binding.btnUsage.alpha = if (isGranted) 0.5f else 1f
        binding.btnUsage.text = getString(
            if (isGranted) R.string.permission_granted else R.string.grant_permission,
        )
    }

    private fun openPetSelection() {
        (requireActivity() as RootNavigator).navigate(PixelPalsDestination.PETS)
    }

    private fun animateEntrance() {
        val views: List<View> = listOf(
            binding.btnUserName,
            binding.btnDashboard,
            binding.btnAlbum,
            binding.switchSound,
            binding.switchHaptics,
            binding.switchReducedMotion,
            binding.btnRestSettings,
            binding.languageSelector,
            binding.cardPermissionSummary,
            binding.cardOverlay,
            binding.cardNotification,
            binding.cardUsage,
            binding.btnLaunch,
            binding.btnStopPet,
            binding.btnExportProgress,
            binding.btnImportProgress,
            binding.btnPrivacyOptions,
            binding.btnRateApp,
        )
        views.forEachIndexed { index, item ->
            item.alpha = 0f
            item.translationY = 60f
            item.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(500)
                .setStartDelay((index * 120).toLong())
                .setInterpolator(AccelerateDecelerateInterpolator())
                .start()
        }
    }
}
