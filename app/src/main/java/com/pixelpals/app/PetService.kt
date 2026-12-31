package com.pixelpals.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import com.pixelpals.app.data.prefs.SelectedPetStore
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.BatteryManager
import android.os.Handler
import android.os.IBinder
import android.os.PowerManager
import com.pixelpals.app.core.domain.PetType
import com.pixelpals.app.core.motion.PetArtworkScale
import com.pixelpals.app.core.stage.PetStageRegistry
import com.pixelpals.app.core.thermal.YukiHeatPolicy
import com.pixelpals.app.core.thermal.YukiThermalSignal
import android.os.Looper
import android.os.Build
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.pixelpals.app.navigation.PixelPalsDestination
import com.pixelpals.app.feature.overlay.behavior.OverlayPollPolicy
import com.pixelpals.app.feature.overlay.behavior.OverlayVisibilityPolicy
import com.pixelpals.app.feature.overlay.behavior.OverlayVisibilityState
import com.pixelpals.app.feature.overlay.behavior.TelaCornerWebState
import com.pixelpals.app.feature.overlay.behavior.TelaSilkState
import com.pixelpals.app.notifications.PetCareNotificationManager
import com.pixelpals.app.notifications.PetCareNotificationScheduler
import com.pixelpals.app.core.services.AppServices
import com.pixelpals.app.feature.care.CorgiCareCloud
import com.pixelpals.app.feature.care.CorgiFetchBallOverlay
import com.pixelpals.app.feature.care.GingerYarnBallOverlay
import com.pixelpals.app.feature.care.CarePoseLoader
import com.pixelpals.app.feature.care.DesktopCarePlayback
import com.pixelpals.app.core.care.scene.CarePresentation
import com.pixelpals.app.core.care.scene.OverlayCarePolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext

class PetService : Service() {

    companion object {
        private const val TAG = "PetService"
        private const val YUKI_THERMAL_POLL_MS = 4_000L
        @Volatile
        var isRunning: Boolean = false

        /** True while PixelPals' own UI is foreground; overlay hides then. */
        @Volatile
        var isOwnAppForeground: Boolean = false
            private set

        @Volatile
        private var foregroundListener: (() -> Unit)? = null

        fun setOwnAppForeground(@Suppress("UNUSED_PARAMETER") context: Context, foreground: Boolean) {
            if (isOwnAppForeground == foreground) return
            isOwnAppForeground = foreground
            foregroundListener?.invoke()
        }

        /**
         * True mientras el checkout de Google Play está abierto: el overlay y la
         * nube de cuidados se suprimen (M4). Lo activa y libera
         * GooglePlayBillingRepository en todos los caminos de la compra.
         */
        @Volatile
        var isBillingFlowActive: Boolean = false
            private set

        @Volatile
        private var billingFlowListener: (() -> Unit)? = null

        /**
         * Activa o libera la supresión del overlay durante el checkout de Play.
         * Al activarse se oculta de inmediato; al liberarse el servicio reevalúa
         * la visibilidad (con un pequeño margen al volver de Play). Idempotente.
         */
        fun setBillingFlowActive(@Suppress("UNUSED_PARAMETER") context: Context, active: Boolean) {
            if (isBillingFlowActive == active) return
            isBillingFlowActive = active
            billingFlowListener?.invoke()
        }
        @Volatile
        var isRewardAdActive: Boolean = false
            private set

        internal fun setRewardAdActive(active: Boolean) {
            if (isRewardAdActive == active) return
            isRewardAdActive = active
            billingFlowListener?.invoke()
        }

        const val CHANNEL_ID = "pixelpals_channel"
        const val NOTIFICATION_ID = 1001
        const val ACTION_HIDE = "com.pixelpals.app.ACTION_HIDE"
        const val ACTION_SHOW = "com.pixelpals.app.ACTION_SHOW"
        const val ACTION_STOP = "com.pixelpals.app.ACTION_STOP"
        const val ACTION_CONSUME_TREASURE = "com.pixelpals.app.ACTION_CONSUME_TREASURE"
        const val ACTION_REFRESH_PET = "com.pixelpals.app.ACTION_REFRESH_PET"
        const val ACTION_RELOAD_PET = "com.pixelpals.app.ACTION_RELOAD_PET"
        const val ACTION_DEBUG_TELA_WEB = "com.pixelpals.app.ACTION_DEBUG_TELA_WEB"
        const val ACTION_DEBUG_TELA_CORNER_WEB = "com.pixelpals.app.ACTION_DEBUG_TELA_CORNER_WEB"
        const val EXTRA_PET_TYPE = "pet_type"
        private const val EXTRA_REFRESH_MESSAGE = "REFRESH_MESSAGE"
        private const val EXTRA_REFRESH_CELEBRATE = "REFRESH_CELEBRATE"
        private const val PET_SIZE_DP = 80
        /** Tope defensivo: la ventana táctil nunca supera este % del ancho de pantalla. */
        private const val MAX_VIEW_SIZE_RATIO = 0.40f
        /** Margen para que la app recupere el primer plano al volver del checkout de Play. */
        private const val BILLING_RETURN_SETTLE_MS = 350L

        fun requestPetRefresh(context: Context, message: String? = null, celebrate: Boolean = false) {
            if (!isRunning) return
            val intent = Intent(context, PetService::class.java).apply {
                action = ACTION_REFRESH_PET
                putExtra(EXTRA_REFRESH_MESSAGE, message)
                putExtra(EXTRA_REFRESH_CELEBRATE, celebrate)
            }
            context.startService(intent)
        }

        /**
         * Recreates the running overlay with the current stage artwork (after evolution or
         * backup restore). Preserves manual-hide and enabled state; no-op if not running.
         * Call while PixelPals is foreground: the overlay is already hidden and will be
         * recreated with the new stage before the app goes to background.
         */
        fun requestOverlayReload(context: Context) {
            if (!isRunning) return
            val intent = Intent(context, PetService::class.java).apply { action = ACTION_RELOAD_PET }
            runCatching { context.startService(intent) }.onFailure { Log.w(TAG, "Overlay reload failed", it) }
        }

        /** A confirmed pet selection preserves an active desktop and never enables a disabled one. */
        internal fun selectCompanion(context: Context, petType: PetType) {
            val selection = SelectedPetStore(context)
            if (selection.isPetEnabled() && (android.provider.Settings.canDrawOverlays(context) || isRunning)) {
                requestPetChange(context, petType)
            } else {
                stopPet(context)
                selection.save(petType)
            }
        }

        fun requestPetChange(context: Context, petType: PetType) {
            val selectedPetStore = SelectedPetStore(context)
            selectedPetStore.save(petType)
            selectedPetStore.setPetEnabled(true)
            val intent = Intent(context, PetService::class.java).apply {
                putExtra(EXTRA_PET_TYPE, petType.name)
            }
            runCatching { ContextCompat.startForegroundService(context, intent) }
                .onFailure {
                    selectedPetStore.setPetEnabled(false)
                    Log.w(TAG, "Pet service start failed", it)
                }
            PetCareNotificationScheduler.schedule(context)
        }

        fun stopPet(context: Context) {
            SelectedPetStore(context).setPetEnabled(false)
            // Care reminders are independent of the overlay; stopping the
            // pet on screen does not cancel an opted-in daily reminder.
            context.stopService(Intent(context, PetService::class.java))
        }

        /**
         * Sincroniza el overlay con la mascota restaurada tras importar una copia
         * (`ProgressBackupManager.restore`).
         *
         * - Si el servicio no está corriendo, limpia un posible `pet_enabled` huérfano y
         *   sale: restaurar no debe dejar la mascota marcada como activa sin overlay.
         * - Si corre pero está desactivado o falta el permiso de overlay, lo detiene para
         *   no dejar un servicio inconsistente.
         * - Si corre, está activo y hay permiso de overlay, cambia el overlay a
         *   [selectedPet] con [requestPetChange] (guarda selección, activa y reinicia).
         */
        fun syncAfterRestore(context: Context, selectedPet: PetType) {
            val appContext: Context = context.applicationContext
            val selectedPetStore = SelectedPetStore(appContext)
            if (!isRunning) {
                selectedPetStore.setPetEnabled(false)
                return
            }
            val canDrawOverlays: Boolean = android.provider.Settings.canDrawOverlays(appContext)
            if (!selectedPetStore.isPetEnabled() || !canDrawOverlays) {
                stopPet(appContext)
                return
            }
            requestPetChange(appContext, selectedPet)
        }

        /**
         * Reconcilia el flag `pet_enabled` con el estado real del servicio al abrir la UI.
         *
         * Debe llamarse desde `MainActivity.onCreate` (y pantallas de entrada equivalentes)
         * y NUNCA desde `Application.onCreate`: el proceso puede arrancar solo para iniciar
         * el servicio y `isRunning` todavía sería false.
         *
         * - Servicio parado + `pet_enabled` true: limpia el flag huérfano.
         * - Servicio corriendo + `pet_enabled` false: lo detiene con [stopPet].
         */
        fun reconcileEnabledState(context: Context) {
            val appContext: Context = context.applicationContext
            val selectedPetStore = SelectedPetStore(appContext)
            if (!isRunning) {
                if (selectedPetStore.isPetEnabled()) selectedPetStore.setPetEnabled(false)
                return
            }
            if (!selectedPetStore.isPetEnabled()) {
                stopPet(appContext)
            }
        }

        fun requestTreasureReactionIfRunning(context: Context, emoji: String) {
            if (!isRunning) return
            val intent = Intent(context, PetService::class.java).apply {
                action = ACTION_CONSUME_TREASURE
                putExtra("TREASURE_EMOJI", emoji)
            }
            context.startService(intent)
        }

        fun requestTelaWebTest(context: Context) {
            val selectedPetStore = SelectedPetStore(context)
            selectedPetStore.save(PetType.TELA)
            selectedPetStore.setPetEnabled(true)
            val intent = Intent(context, PetService::class.java).apply {
                action = ACTION_DEBUG_TELA_WEB
                putExtra(EXTRA_PET_TYPE, PetType.TELA.name)
            }
            runCatching { ContextCompat.startForegroundService(context, intent) }
                .onFailure { Log.w(TAG, "Tela web test start failed", it) }
        }

        fun requestTelaCornerWebTest(context: Context) {
            val selectedPetStore = SelectedPetStore(context)
            selectedPetStore.save(PetType.TELA)
            selectedPetStore.setPetEnabled(true)
            val intent = Intent(context, PetService::class.java).apply {
                action = ACTION_DEBUG_TELA_CORNER_WEB
                putExtra(EXTRA_PET_TYPE, PetType.TELA.name)
            }
            runCatching { ContextCompat.startForegroundService(context, intent) }
                .onFailure { Log.w(TAG, "Tela corner web test start failed", it) }
        }

        fun refreshNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = context.getString(R.string.notif_channel_desc)
            }
            context.getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    @Volatile
    private var windowManager: WindowManager? = null
    private var petView: PetView? = null
    private var pendingOverlayPosition: Pair<Int, Int>? = null
    private var careOverlay: CorgiCareCloud? = null
    private var fetchBall: CorgiFetchBallOverlay? = null
    private var yarnBall: GingerYarnBallOverlay? = null
    private val careScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var isCareRoomVisible: Boolean = false
    private var isScreenOn: Boolean = true
    // Hasta el primer sondeo, la pantalla se considera bloqueada para no mostrar
    // la mascota sobre el keyguard; ACTION_USER_PRESENT o el sondeo lo confirman.
    private var isKeyguardLocked: Boolean = true
    private var isKeyguardKnown: Boolean = false
    // Último resultado cacheado del sondeo en segundo plano; null = desconocido.
    private var hasUsageAccess: Boolean? = null
    private var isLauncherForeground: Boolean? = null
    // Se incrementa con cada evento de pantalla/keyguard: una consulta que llegue
    // tarde no debe aplicar datos obsoletos.
    private var screenStateGeneration: Int = 0
    private var isHomePollInFlight: Boolean = false
    private var refreshQueued: Boolean = false
    private var telaWebOverlay: TelaWebOverlayController? = null
    private var screenReceiver: ScreenStateReceiver? = null
    private var userPresentReceiver: BroadcastReceiver? = null
    private var batteryReceiver: BroadcastReceiver? = null
    private var airplaneReceiver: BroadcastReceiver? = null
    private var isViewAttached = false
    private var currentPetType: PetType = PetType.CORGI
    private var isForegroundStarted = false
    private lateinit var selectedPetStore: SelectedPetStore

    private val homeCheckHandler = Handler(Looper.getMainLooper())
    private val yukiThermalRunnable = object : Runnable {
        override fun run() {
            if (!isRunning) return
            petView?.onBatteryTemperatureChanged(
                YukiThermalSignal.readEffectiveCelsius(this@PetService)
            )
            homeCheckHandler.postDelayed(this, YUKI_THERMAL_POLL_MS)
        }
    }
    private var userManuallyHidden = false
    private var lastAppliedPetVisible: Boolean? = null

    private val baseOverlayFlags =
        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED

    private data class ImeSnapshot(
        val visible: Boolean,
        val height: Int,
    )

    private data class ForegroundPollResult(
        val keyguardLocked: Boolean,
        val hasUsageAccess: Boolean? = null,
        val launcherForeground: Boolean? = null,
        val ime: ImeSnapshot? = null,
    )

    /**
     * Tick ligero: comprueba el permiso de overlay (para detenerse si se revoca)
     * y delega en [requestOverlayPolicyRefresh], que solo lanza consultas caras
     * cuando el overlay es elegible. Las consultas de primer plano se ejecutan en
     * IO y se aplican en main.
     */
    private val homeCheckRunnable = object : Runnable {
        override fun run() {
            try {
                if (!isRunning) return
                if (!canDrawOverlays()) {
                    Log.w(TAG, "Overlay permission revoked; stopping pet service")
                    selectedPetStore.setPetEnabled(false)
                    try {
                        removePetOverlay()
                    } catch (exception: Exception) {
                        Log.w(TAG, "Overlay cleanup after permission revocation failed", exception)
                    } finally {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    }
                    return
                }
                if (!isViewAttached) {
                    scheduleHomeCheck(OverlayPollPolicy.DETACHED_INTERVAL_MS)
                    return
                }
                requestOverlayPolicyRefresh()
            } catch (e: Exception) {
                Log.w(TAG, "Polling cycle failed; keeping service alive", e)
                scheduleHomeCheck(OverlayPollPolicy.ACTIVE_INTERVAL_MS)
            }
        }
    }

    private var lastImeVisible: Boolean? = null

    private fun currentPollState(): OverlayPollPolicy.Input = OverlayPollPolicy.Input(
        isViewAttached = isViewAttached,
        isScreenOn = isScreenOn,
        isKeyguardKnown = isKeyguardKnown,
        isKeyguardLocked = isKeyguardLocked,
        isOwnAppForeground = isOwnAppForeground,
        isManuallyHidden = userManuallyHidden,
        isCareRoomVisible = isCareRoomVisible,
        isOnExpedition = isOnExpedition,
        isBillingFlowActive = isBillingFlowActive || isRewardAdActive,
    )

    /**
     * Reevalúa la visibilidad con el estado actual (siempre en main). Si el
     * overlay es elegible lanza una consulta en IO; si está oculto por una causa
     * conocida aplica el estado cacheado sin consultar UsageStats/AppOps/IME y
     * programa un tick ligero. Los listeners (app propia, pantalla, keyguard,
     * sala de cuidados, expedición, checkout o acción manual) llaman aquí para
     * reevaluar al volver.
     */
    private fun requestOverlayPolicyRefresh() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            homeCheckHandler.post { requestOverlayPolicyRefresh() }
            return
        }
        if (!isRunning || !isViewAttached) return
        val decision: OverlayPollPolicy.Decision = OverlayPollPolicy.decide(currentPollState())
        if (decision.runPoll) {
            pollForegroundAsync()
        } else {
            applyPetOverlayVisible(shouldShowPetForPolicy())
            scheduleHomeCheck(decision.nextIntervalMs)
        }
    }

    private fun startHomeForegroundPolling() {
        homeCheckHandler.removeCallbacks(homeCheckRunnable)
        requestOverlayPolicyRefresh()
    }

    private fun scheduleHomeCheck(delayMs: Long) {
        homeCheckHandler.removeCallbacks(homeCheckRunnable)
        if (!isRunning) return
        homeCheckHandler.postDelayed(homeCheckRunnable, delayMs)
    }

    private fun pollForegroundAsync() {
        if (!isRunning || !isViewAttached) return
        if (isHomePollInFlight) {
            refreshQueued = true
            return
        }
        isHomePollInFlight = true
        val generation: Int = screenStateGeneration
        careScope.launch(Dispatchers.IO) {
            val result: ForegroundPollResult? = queryForegroundState()
            withContext(Dispatchers.Main.immediate) {
                onForegroundPollFinished(generation, result)
            }
        }
    }

    /**
     * Consulta en IO: keyguard primero; si está bloqueado no toca UsageStats ni IME.
     * Cada lectura degrada por separado al comportamiento histórico (sin acceso de
     * uso) para que un fallo puntual de AppOps/UsageStats no deje la mascota oculta.
     */
    private fun queryForegroundState(): ForegroundPollResult? {
        return try {
            val keyguardManager: KeyguardManager? = getSystemService(KeyguardManager::class.java)
            val keyguardLocked: Boolean = runCatching { keyguardManager?.isKeyguardLocked == true }
                .getOrDefault(false)
            if (keyguardLocked) return ForegroundPollResult(keyguardLocked = true)
            val usageAccess: Boolean = runCatching { DesktopForegroundHelper.hasUsageAccess(this) }
                .getOrDefault(false)
            val launcherForeground: Boolean = if (usageAccess) {
                runCatching { DesktopForegroundHelper.isLauncherForeground(this) }.getOrDefault(false)
            } else {
                true
            }
            ForegroundPollResult(
                keyguardLocked = false,
                hasUsageAccess = usageAccess,
                launcherForeground = launcherForeground,
                ime = readImeSnapshot(),
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w(TAG, "Foreground query failed", error)
            null
        }
    }

    /** Lee el estado del IME fuera del hilo principal; [applyImeSnapshot] lo aplica en main. */
    private fun readImeSnapshot(): ImeSnapshot? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val wm: WindowManager = windowManager ?: return null
        val metrics = runCatching { wm.currentWindowMetrics }.getOrNull() ?: return null
        val insets = metrics.windowInsets
        return ImeSnapshot(
            visible = insets.isVisible(WindowInsets.Type.ime()),
            height = insets.getInsets(WindowInsets.Type.ime()).bottom,
        )
    }

    private fun applyImeSnapshot(snapshot: ImeSnapshot) {
        if (snapshot.visible == lastImeVisible) return
        lastImeVisible = snapshot.visible
        if (snapshot.visible) careOverlay?.close()
        petView?.onKeyboardChanged(snapshot.visible, snapshot.height)
        if (!snapshot.visible) {
            // Re-afirma la posición tras cerrar el teclado por si el sistema re-layout la ventana.
            val view: PetView = petView ?: return
            val params: WindowManager.LayoutParams = view.getWindowParams() ?: return
            runCatching { view.updateWindowLayout(params) }
        }
    }

    private fun onForegroundPollFinished(generation: Int, result: ForegroundPollResult?) {
        isHomePollInFlight = false
        val shouldRequery: Boolean = refreshQueued || generation != screenStateGeneration
        refreshQueued = false
        if (!isRunning || !isViewAttached) return
        if (shouldRequery) {
            // Llegó tarde (p. ej. la pantalla se apagó/encendió o se desbloqueó
            // mientras consultábamos) o hubo otro evento: no aplicar datos
            // obsoletos y reevaluar con el estado actual.
            requestOverlayPolicyRefresh()
            return
        }
        if (result != null) {
            isKeyguardKnown = true
            isKeyguardLocked = result.keyguardLocked
            result.hasUsageAccess?.let { usageAccess -> hasUsageAccess = usageAccess }
            result.launcherForeground?.let { foreground -> isLauncherForeground = foreground }
            result.ime?.let(::applyImeSnapshot)
            applyPetOverlayVisible(shouldShowPetForPolicy())
        } else {
            Log.w(TAG, "Foreground poll failed; keeping last known visibility")
            applyPetOverlayVisible(shouldShowPetForPolicy())
        }
        val decision: OverlayPollPolicy.Decision = OverlayPollPolicy.decide(currentPollState())
        scheduleHomeCheck(decision.nextIntervalMs)
    }

    /**
     * Checkout de Play (M4): al activarse se oculta de inmediato; al liberarse
     * (vuelta de Play) se espera un margen para que la app recupere el primer
     * plano antes de reevaluar, y así no reaparecer sobre el checkout cuando no
     * hay acceso de uso.
     */
    private fun onBillingFlowActiveChanged() {
        val delayMs: Long = if (isBillingFlowActive || isRewardAdActive) 0L else BILLING_RETURN_SETTLE_MS
        homeCheckHandler.postDelayed({ requestOverlayPolicyRefresh() }, delayMs)
    }

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        // Si el servicio arranca con la pantalla apagada no debe animarse nada.
        isScreenOn = runCatching { getSystemService(PowerManager::class.java)?.isInteractive ?: true }
            .getOrDefault(true)
        if (!isScreenOn) {
            isKeyguardLocked = true
            isKeyguardKnown = true
        }
        foregroundListener = { requestOverlayPolicyRefresh() }
        billingFlowListener = { onBillingFlowActiveChanged() }
        selectedPetStore = SelectedPetStore(this)
        currentPetType = selectedPetStore.load()
        careScope.launch {
            AppServices.careScenes(this@PetService).roomOwners.collect { owners ->
                isCareRoomVisible = owners.isNotEmpty()
                if (isCareRoomVisible) careOverlay?.close()
                applyPetOverlayVisible(shouldShowPetForPolicy())
                requestOverlayPolicyRefresh()
            }
        }
        createNotificationChannel()
        careScope.launch {
            AppServices.companions(this@PetService).dao.observeExpedition().collect { expedition ->
                expeditionVisibility.update(expedition?.petId)
                if (isOnExpedition) careOverlay?.close()
                applyPetOverlayVisible(shouldShowPetForPolicy())
                requestOverlayPolicyRefresh()
            }
        }
        PetCareNotificationManager.createChannel(this)
        PetCareNotificationScheduler.schedule(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == ACTION_DEBUG_TELA_WEB || action == ACTION_DEBUG_TELA_CORNER_WEB) {
            currentPetType = PetType.TELA
            selectedPetStore.save(currentPetType)
            selectedPetStore.setPetEnabled(true)
        }
        if (action == ACTION_SHOW) selectedPetStore.setPetEnabled(true)
        val shouldStartForeground = when (action) {
            ACTION_STOP -> false
            ACTION_SHOW -> true
            ACTION_HIDE,
            ACTION_CONSUME_TREASURE,
            ACTION_REFRESH_PET,
            ACTION_RELOAD_PET -> selectedPetStore.isPetEnabled()
            else -> selectedPetStore.isPetEnabled()
        }
        if (shouldStartForeground && !ensureForeground()) {
            selectedPetStore.setPetEnabled(false)
            stopSelf()
            return START_NOT_STICKY
        }

        when (intent?.action) {
            ACTION_HIDE -> {
                if (!selectedPetStore.isPetEnabled()) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return START_NOT_STICKY
                }
                userManuallyHidden = true
                selectedPetStore.recordAttachment(false)
                applyPetOverlayVisible(false)
                updateNotification(true)
                requestOverlayPolicyRefresh()
                return START_NOT_STICKY
            }
            ACTION_SHOW -> {
                userManuallyHidden = false
                ensureOverlayReady()
                if (isViewAttached) selectedPetStore.recordAttachment(true)
                applyPetOverlayVisible(shouldShowPetForPolicy())
                updateNotification(false)
                return START_NOT_STICKY
            }
            ACTION_STOP -> {
                selectedPetStore.setPetEnabled(false)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_CONSUME_TREASURE -> {
                if (!selectedPetStore.isPetEnabled()) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return START_NOT_STICKY
                }
                ensureOverlayReady()
                val emoji = intent.getStringExtra("TREASURE_EMOJI") ?: "✨"
                petView?.consumeTreasure(emoji)
                return START_NOT_STICKY
            }
            ACTION_REFRESH_PET -> {
                if (!selectedPetStore.isPetEnabled()) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return START_NOT_STICKY
                }
                ensureOverlayReady()
                petView?.refreshFromRepository(
                    message = intent.getStringExtra(EXTRA_REFRESH_MESSAGE),
                    celebrate = intent.getBooleanExtra(EXTRA_REFRESH_CELEBRATE, false),
                )
                return START_NOT_STICKY
            }
            ACTION_RELOAD_PET -> {
                if (!selectedPetStore.isPetEnabled()) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return START_NOT_STICKY
                }
                reloadPetOverlay()
                return START_NOT_STICKY
            }
        }

        val petTypeName = intent?.getStringExtra(EXTRA_PET_TYPE)
        if (petTypeName != null) {
            currentPetType = try { PetType.valueOf(petTypeName) } catch (e: Exception) { selectedPetStore.load() }
            selectedPetStore.save(currentPetType)
            userManuallyHidden = false
            if (isViewAttached) removePetOverlay()
        } else {
            currentPetType = selectedPetStore.load()
        }

        if (action == ACTION_DEBUG_TELA_WEB) {
            ensureOverlayReady()
            petView?.debugStartTelaWeb()
            return START_NOT_STICKY
        }
        if (action == ACTION_DEBUG_TELA_CORNER_WEB) {
            ensureOverlayReady()
            petView?.debugStartTelaCornerWeb()
            return START_NOT_STICKY
        }

        if (!selectedPetStore.isPetEnabled()) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        ensureOverlayReady()
        PetCareNotificationScheduler.schedule(this)

        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createPetOverlay() {
        if (isViewAttached) return
        windowManager = getSystemService(WindowManager::class.java)
        if (windowManager == null) {
            Log.e(TAG, "WindowManager unavailable")
            selectedPetStore.setPetEnabled(false)
            stopSelf()
            return
        }
        if (!canDrawOverlays()) {
            Log.e(TAG, "Overlay permission missing")
            selectedPetStore.setPetEnabled(false)
            stopSelf()
            return
        }

        val metrics = getDisplayMetrics()
        val petSize = (PET_SIZE_DP * resources.displayMetrics.density).toInt()
        // La ventana táctil envuelve al sprite dibujado con un margen pequeño de
        // animación. Como todo su rectángulo pertenece a la mascota, el margen
        // transparente ya no se traga toques destinados a la app de debajo.
        val stage = PetStageRegistry.stageOf(currentPetType)
        val viewSize = PetArtworkScale.overlayWindowSize(currentPetType, petSize, stage)
        val maxViewSize = (metrics.widthPixels * MAX_VIEW_SIZE_RATIO).toInt()
        val safeViewSize = minOf(viewSize, maxViewSize).coerceAtLeast(petSize)

        telaWebOverlay = if (currentPetType == PetType.TELA) {
            TelaWebOverlayController(
                context = this,
                windowManager = windowManager!!,
                screenWidth = metrics.widthPixels,
                screenHeight = metrics.heightPixels,
            )
        } else {
            null
        }

        petView = PetView(
            this,
            metrics.widthPixels,
            metrics.heightPixels,
            petSize,
            currentPetType,
            petStage = stage,
            onTelaSilkChanged = ::onTelaSilkChanged,
            onTelaCornerWebChanged = ::onTelaCornerWebChanged,
        )
        companionHomeJob?.cancel()
        val owner = petView
        val observedPet = currentPetType
        companionHomeJob = careScope.launch {
            val repository = AppServices.companions(this@PetService)
            combine(repository.dao.observeHome(observedPet.name.lowercase()), repository.sharedMoments(observedPet)) {
                home, moments -> home to moments
            }.collect { (home, moments) ->
                if (petView === owner) owner?.setCompanionHome(home, moments)
            }
        }
        // The care cloud always exists; animated scenes only ship in debug /
        // release-candidate builds, ordinary releases use functional care.
        val carePresentation: CarePresentation = OverlayCarePolicy.decide(
            scenesEnabled = BuildConfig.CARE_SCENES_ENABLED &&
                currentPetType in DesktopCarePlayback.SUPPORTED_PETS,
            assetsAvailable = CarePoseLoader.isAvailable(assets, currentPetType),
        )
        if (carePresentation == CarePresentation.SCENE) {
            val bodySize = (petSize * PetArtworkScale.growthScale(currentPetType, stage)).toInt()
            when (currentPetType) {
                PetType.CORGI -> {
                    fetchBall = CorgiFetchBallOverlay(this, windowManager!!, bodySize)
                    petView?.onFetchBallChanged = { frame ->
                        if (fetchBall?.render(frame) == false) petView?.cancelDesktopCare()
                    }
                }
                PetType.GINGER -> {
                    yarnBall = GingerYarnBallOverlay(this, windowManager!!, bodySize)
                    petView?.onYarnBallChanged = { frame ->
                        if (yarnBall?.render(frame) == false) petView?.cancelDesktopCare()
                    }
                }
                else -> Unit
            }
        }
        careOverlay = CorgiCareCloud(this, windowManager!!, petSize, currentPetType,
            readStatus = { petView?.petStatus },
            onMedicineUnavailable = { petView?.showMedicineUnavailable() }) { action, answered ->
            if (!isCareRoomVisible && shouldShowPetForPolicy()) {
                if (carePresentation == CarePresentation.SCENE) petView?.startDesktopCare(action, answered)
                else petView?.applyFallbackCare(action, answered)
            }
        }
        petView?.onCareStatusChanged = { careOverlay?.refreshActions() }
        petView?.onCareDismiss = { careOverlay?.close() }
        petView?.onDesktopPositionChanged = { x, y -> careOverlay?.follow(x, y) }
        petView?.isCareCloudOpen = { careOverlay?.isShowing == true }
        petView?.onCareAffordance = { suggested ->
            if (!isCareRoomVisible && shouldShowPetForPolicy()) {
                val position: WindowManager.LayoutParams? = petView?.getWindowParams()
                if (position != null) careOverlay?.show(position.x + petSize / 2, position.y, suggested)
            }
        }

        // Evita robar foco al sistema (mejora back/gestos), manteniendo el overlay touchable.
        // adjustNothing: el sistema no debe panear/insetar la ventana cuando abre el teclado;
        // la mascota se reposiciona por nuestra cuenta según el IME.
        val params = WindowManager.LayoutParams(
            safeViewSize,
            safeViewSize,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            baseOverlayFlags,
            PixelFormat.TRANSPARENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
            val previous: Pair<Int, Int>? = pendingOverlayPosition
            pendingOverlayPosition = null
            x = previous?.first ?: (metrics.widthPixels / 2 - safeViewSize / 2)
            y = requireNotNull(petView).initialWindowTop(safeViewSize)
        }
        try {
            windowManager?.addView(petView, params)
            isViewAttached = true
            selectedPetStore.recordAttachment(!userManuallyHidden)
            lastAppliedPetVisible = null
            applyPetOverlayVisible(shouldShowPetForPolicy())
            startHomeForegroundPolling()
        } catch (e: WindowManager.BadTokenException) {
            Log.e(TAG, "Overlay attach failed", e)
            selectedPetStore.setPetEnabled(false)
            stopSelf()
        } catch (e: IllegalStateException) {
            Log.e(TAG, "Overlay attach failed", e)
            selectedPetStore.setPetEnabled(false)
            stopSelf()
        } catch (e: Exception) {
            Log.e(TAG, "Overlay attach failed", e)
            selectedPetStore.setPetEnabled(false)
            stopSelf()
        }
    }

    private fun removePetOverlay() {
        companionHomeJob?.cancel(); companionHomeJob = null
        val previousCare: CorgiCareCloud? = careOverlay
        careOverlay = null
        try { previousCare?.close() } catch (exception: Exception) {
            Log.w(TAG, "Care overlay detach failed", exception)
        }
        homeCheckHandler.removeCallbacks(homeCheckRunnable)
        petView?.let {
            it.pauseAnimation()
            if (isViewAttached) {
                try { windowManager?.removeViewImmediate(it) } catch (_: Exception) { Log.w(TAG, "Overlay detach failed") }
                isViewAttached = false
            }
        }
        petView = null
        try { fetchBall?.close() } catch (exception: Exception) {
            Log.w(TAG, "Fetch overlay detach failed", exception)
        }
        fetchBall = null
        try { yarnBall?.close() } catch (exception: Exception) {
            Log.w(TAG, "Yarn overlay detach failed", exception)
        }
        yarnBall = null
        try { telaWebOverlay?.destroy() } catch (exception: Exception) {
            Log.w(TAG, "Tela overlay cleanup failed", exception)
        }
        telaWebOverlay = null
        lastAppliedPetVisible = null
    }

    /** Detach and rebuild the overlay so PetView/PetBehavior pick up the new stage art. */
    private fun reloadPetOverlay() {
        if (!isRunning) return
        pendingOverlayPosition = petView?.getWindowParams()?.let { params -> params.x to params.y }
        if (isViewAttached) removePetOverlay()
        ensureOverlayReady()
    }

    private fun onTelaSilkChanged(state: TelaSilkState?) {
        if (currentPetType == PetType.TELA) telaWebOverlay?.render(state)
    }

    private fun onTelaCornerWebChanged(state: TelaCornerWebState?) {
        if (currentPetType == PetType.TELA) telaWebOverlay?.renderCornerWeb(state)
    }

    private val expeditionVisibility = com.pixelpals.app.core.motion.ExpeditionVisibility()
    private val isOnExpedition: Boolean
        get() = expeditionVisibility.hides(currentPetType.name.lowercase())
    private var companionHomeJob: kotlinx.coroutines.Job? = null

    /**
     * Con acceso de uso: solo visible en el lanzador. Sin acceso: siempre visible salvo causa dura.
     * No se puede poner un TYPE_APPLICATION_OVERLAY detrás de otras apps; se oculta para no taparlas.
     * La decisión es pura y usa el último resultado cacheado del sondeo en IO.
     */
    private fun currentVisibilityState(): OverlayVisibilityState = OverlayVisibilityState(
        onExpedition = isOnExpedition,
        manuallyHidden = userManuallyHidden,
        screenOn = isScreenOn,
        keyguardLocked = isKeyguardLocked,
        careRoomVisible = isCareRoomVisible,
        ownAppForeground = isOwnAppForeground,
        billingFlowActive = isBillingFlowActive || isRewardAdActive,
        hasUsageAccess = hasUsageAccess,
        launcherForeground = isLauncherForeground,
    )

    private fun shouldShowPetForPolicy(): Boolean =
        OverlayVisibilityPolicy.shouldShow(currentVisibilityState())

    private fun applyPetOverlayVisible(visible: Boolean) {
        val v = petView ?: return
        val visibilityState: OverlayVisibilityState = currentVisibilityState()
        val effectiveVisible: Boolean = OverlayVisibilityPolicy.effectiveVisible(visibilityState, visible)
        if (!effectiveVisible) careOverlay?.close()
        val already = lastAppliedPetVisible == effectiveVisible &&
            v.visibility == if (effectiveVisible) View.VISIBLE else View.GONE
        if (already) return
        lastAppliedPetVisible = effectiveVisible
        v.visibility = if (effectiveVisible) View.VISIBLE else View.GONE
        telaWebOverlay?.setVisible(effectiveVisible)
        updateOverlayTouchThrough(!effectiveVisible)
        if (effectiveVisible) {
            v.resumeAnimation()
        } else {
            if (OverlayVisibilityPolicy.canHandOffStory(visibilityState)) v.initiative?.handOff()
            v.pauseAnimation()
            // Hidden overlay (own app, screen off, keyguard, care room, billing, manual hide):
            // drop unused frame/atlas/hit-mask caches for background/cached states.
            v.trimMemoryCaches()
        }
    }

    private fun updateOverlayTouchThrough(passThrough: Boolean) {
        val v = petView ?: return
        val wm = windowManager ?: return
        val p = v.layoutParams as? WindowManager.LayoutParams ?: return
        val newFlags = if (passThrough) {
            baseOverlayFlags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        } else {
            baseOverlayFlags
        }
        if (p.flags == newFlags) return
        p.flags = newFlags
        try {
            wm.updateViewLayout(v, p)
        } catch (e: Exception) {
            Log.w(TAG, "Overlay flag update failed")
        }
    }

    private fun canDrawOverlays(): Boolean = android.provider.Settings.canDrawOverlays(this)

    private fun getDisplayMetrics(): DisplayMetrics {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager?.currentWindowMetrics?.bounds ?: Rect()
            DisplayMetrics().apply {
                widthPixels = bounds.width().coerceAtLeast(1)
                heightPixels = bounds.height().coerceAtLeast(1)
                density = resources.displayMetrics.density
                densityDpi = resources.displayMetrics.densityDpi
            }
        } else {
            DisplayMetrics().also {
                @Suppress("DEPRECATION")
                windowManager?.defaultDisplay?.getRealMetrics(it)
                if (it.widthPixels <= 0 || it.heightPixels <= 0) {
                    it.setTo(resources.displayMetrics)
                }
            }
        }
    }

    private fun createNotificationChannel() {
        refreshNotificationChannel(this)
    }

    private fun buildNotification(isHidden: Boolean): Notification {
        val contentIntent = PendingIntent.getActivity(
            this,
            100,
            MainActivity.createIntent(this, PixelPalsDestination.HOME),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            101,
            Intent(this, PetService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val toggleIntent = PendingIntent.getService(
            this,
            102,
            Intent(this, PetService::class.java).setAction(
                if (isHidden) ACTION_SHOW else ACTION_HIDE
            ),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.notif_active_title))
            .setContentText(
                getString(if (isHidden) R.string.notif_hidden_subtitle else R.string.notif_active_subtitle)
            )
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentIntent(contentIntent)
            .addAction(
                android.R.drawable.ic_menu_view,
                getString(if (isHidden) R.string.notif_show_pet else R.string.notif_hide_pet),
                toggleIntent,
            )
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, getString(R.string.notif_stop_pet), stopIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun registerBatteryReceiver() {
        if (batteryReceiver != null) return
        batteryReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL
                val percent = ((level * 100f) / scale).toInt().coerceIn(0, 100)
                val rawTemperature = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
                val temperatureCelsius = rawTemperature
                    .takeUnless { it == Int.MIN_VALUE }
                    ?.div(10f)
                petView?.onBatteryChanged(percent, isCharging)
                petView?.onBatteryTemperatureChanged(
                    YukiHeatPolicy.effectiveTemperatureCelsius(
                        temperatureCelsius,
                        YukiThermalSignal.readThermalStatus(this@PetService),
                    )
                )
            }
        }
        try {
            ContextCompat.registerReceiver(this, batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        } catch (_: Exception) {
            Log.w(TAG, "Battery receiver registration failed")
            batteryReceiver = null
        }
    }

    private fun startYukiThermalPolling() {
        homeCheckHandler.removeCallbacks(yukiThermalRunnable)
        homeCheckHandler.post(yukiThermalRunnable)
    }
    
    private fun registerAirplaneReceiver() {
        if (airplaneReceiver != null) return
        airplaneReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val isAirplane = intent.getBooleanExtra("state", false)
                petView?.onAirplaneModeChanged(isAirplane)
            }
        }
        try {
            ContextCompat.registerReceiver(this, airplaneReceiver, IntentFilter(Intent.ACTION_AIRPLANE_MODE_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        } catch (_: Exception) {
            Log.w(TAG, "Airplane receiver registration failed")
            airplaneReceiver = null
        }
    }

    private fun registerScreenReceiver() {
        if (screenReceiver != null) return
        screenReceiver = ScreenStateReceiver { on ->
            screenStateGeneration += 1
            isScreenOn = on
            if (on) {
                if (com.pixelpals.app.core.visuals.TrialAppearance.changes.value.look != null) {
                    com.pixelpals.app.feature.rewards.RewardCenter.resume()
                }
                // Hasta confirmar con KeyguardManager, tratar la pantalla como bloqueada
                // para no mostrar la mascota sobre el keyguard.
                isKeyguardLocked = true
                isKeyguardKnown = false
            } else {
                isKeyguardLocked = true
                isKeyguardKnown = true
                careOverlay?.close()
            }
            applyPetOverlayVisible(shouldShowPetForPolicy())
            requestOverlayPolicyRefresh()
        }
        val filter = IntentFilter().apply { addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_SCREEN_ON) }
        try {
            ContextCompat.registerReceiver(this, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        } catch (_: Exception) {
            Log.w(TAG, "Screen receiver registration failed")
            screenReceiver = null
        }
        registerUserPresentReceiver()
    }

    /**
     * Keyguard: al desbloquear se reevalúa de inmediato; el tick lento de keyguard
     * queda como red de seguridad si el broadcast se pierde.
     */
    private fun registerUserPresentReceiver() {
        if (userPresentReceiver != null) return
        userPresentReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.action != Intent.ACTION_USER_PRESENT) return
                petView?.onUserPresent()
                screenStateGeneration += 1
                isScreenOn = true
                isKeyguardLocked = false
                isKeyguardKnown = true
                requestOverlayPolicyRefresh()
            }
        }
        val filter = IntentFilter(Intent.ACTION_USER_PRESENT)
        try {
            ContextCompat.registerReceiver(this, userPresentReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        } catch (_: Exception) {
            Log.w(TAG, "User-present receiver registration failed")
            userPresentReceiver = null
        }
    }

    private fun ensureForeground(): Boolean {
        if (isForegroundStarted) return true
        try {
            startForeground(NOTIFICATION_ID, buildNotification(userManuallyHidden))
            isForegroundStarted = true
            return true
        } catch (e: SecurityException) {
            Log.w(TAG, "Foreground permission unavailable", e)
        } catch (e: IllegalStateException) {
            Log.w(TAG, "Foreground start denied", e)
        }
        return false
    }

    private fun updateNotification(isHidden: Boolean) {
        if (!isForegroundStarted) return
        getSystemService(NotificationManager::class.java).notify(
            NOTIFICATION_ID,
            buildNotification(isHidden),
        )
    }

    private fun ensureOverlayReady() {
        if (!isViewAttached) {
            createPetOverlay()
            if (!isViewAttached) return
            registerScreenReceiver()
            registerBatteryReceiver()
            startYukiThermalPolling()
            registerAirplaneReceiver()
        } else {
            startHomeForegroundPolling()
            if (!userManuallyHidden) {
                applyPetOverlayVisible(shouldShowPetForPolicy())
            }
        }
    }

    override fun onDestroy() {
        careScope.cancel()
        removePetOverlay()
        homeCheckHandler.removeCallbacksAndMessages(null)
        isForegroundStarted = false
        // Un servicio destruido no debe dejar `pet_enabled` huérfano. Si el proceso muere
        // sin pasar por onDestroy, `MainActivity` lo reconcilia al arrancar la UI.
        if (::selectedPetStore.isInitialized) {
            selectedPetStore.setPetEnabled(false)
        }
        try { 
            batteryReceiver?.let { unregisterReceiver(it) }
            airplaneReceiver?.let { unregisterReceiver(it) }
            screenReceiver?.let { unregisterReceiver(it) }
            userPresentReceiver?.let { unregisterReceiver(it) }
        } catch (e: Exception) {}
        batteryReceiver = null
        airplaneReceiver = null
        screenReceiver = null
        userPresentReceiver = null
        foregroundListener = null
        billingFlowListener = null
        isHomePollInFlight = false
        refreshQueued = false
        isRunning = false
        super.onDestroy()
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration): Unit {
        careOverlay?.close()
        petView?.cancelDesktopCare()
        telaWebOverlay?.let { controller ->
            val metrics = resources.displayMetrics
            controller.updateViewport(metrics.widthPixels, metrics.heightPixels)
        }
        super.onConfigurationChanged(newConfig)
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        selectedPetStore.setPetEnabled(false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }
}
