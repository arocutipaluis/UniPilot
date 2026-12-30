package com.unipilot.app.service.focus

import android.Manifest
import android.app.KeyguardManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.unipilot.app.R
import com.unipilot.app.UniPilotApp
import com.unipilot.app.data.local.entity.FocusSessionEntity
import com.unipilot.app.domain.rules.FocusRaidEffect
import com.unipilot.app.domain.rules.FocusRaidEvent
import com.unipilot.app.domain.rules.FocusRaidPhase
import com.unipilot.app.domain.rules.FocusRaidState
import com.unipilot.app.domain.rules.FocusShieldStateMachine
import com.unipilot.app.service.NotificationChannels
import com.unipilot.app.ui.focus.ShieldBreakActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class FocusSessionService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var tickerJob: Job? = null
    private var unlockReceiver: UnlockMonitorReceiver? = null
    private var overlayManager: ShieldBreakOverlayManager? = null

    @Volatile
    private var currentState: FocusRaidState? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        NotificationChannels.ensureChannels(this)
        overlayManager = ShieldBreakOverlayManager(
            context = this,
            onEmergencyCall = { launchEmergencyDialer() },
            onPhotoModeRequested = {
                handleEvent(FocusRaidEvent.RequestPhotoMode(System.currentTimeMillis()))
                launchCameraForNotes()
            },
            onAbandonConfirmed = { heldMs ->
                handleEvent(
                    FocusRaidEvent.AbandonRaidConfirmed(
                        heldDurationMs = heldMs,
                        nowEpochMs = System.currentTimeMillis()
                    )
                )
            }
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_RAID -> {
                val courseId = intent.getStringExtra(EXTRA_COURSE_ID).orEmpty()
                val courseName = intent.getStringExtra(EXTRA_COURSE_NAME).orEmpty()
                    .ifBlank { "Sesión de Clase" }
                val durationMinutes = intent.getIntExtra(EXTRA_DURATION_MINUTES, 60).coerceIn(1, 360)
                startNewRaid(courseId, courseName, durationMinutes)
            }

            ACTION_TACTICAL_PAUSE -> {
                handleEvent(FocusRaidEvent.RequestTacticalPause(System.currentTimeMillis()))
            }

            ACTION_PHOTO_MODE -> {
                handleEvent(FocusRaidEvent.RequestPhotoMode(System.currentTimeMillis()))
                if (intent.getBooleanExtra(EXTRA_LAUNCH_CAMERA, true)) {
                    launchCameraForNotes()
                }
            }

            ACTION_END_SUSPENSION -> {
                handleEvent(FocusRaidEvent.EndSuspensionEarly(System.currentTimeMillis()))
            }

            ACTION_ABANDON_RAID -> {
                val heldMs = intent.getLongExtra(
                    EXTRA_HELD_DURATION_MS,
                    FocusShieldStateMachine.ABANDON_HOLD_DURATION_MS
                )
                handleEvent(
                    FocusRaidEvent.AbandonRaidConfirmed(
                        heldDurationMs = heldMs,
                        nowEpochMs = System.currentTimeMillis()
                    )
                )
            }

            ACTION_SIMULATE_UNLOCK -> {
                handleEvent(FocusRaidEvent.ScreenUnlocked(System.currentTimeMillis()))
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        unregisterUnlockMonitor()
        overlayManager?.dismiss()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startNewRaid(courseId: String, courseName: String, durationMinutes: Int) {
        val now = System.currentTimeMillis()
        val endsAt = now + (durationMinutes * 60_000L)

        // Start foreground immediately with initial state so Android 14 FGS contract is always met
        val bootstrapState = FocusShieldStateMachine.createInitialState(
            focusSessionId = 0L,
            courseId = courseId,
            courseName = courseName,
            startedAtEpochMs = now,
            endsAtEpochMs = endsAt
        )
        currentState = bootstrapState
        FocusSessionStateHolder.updateRaidState(bootstrapState)
        promoteToForeground(bootstrapState)
        registerUnlockMonitor()

        val app = applicationContext as? UniPilotApp ?: return
        serviceScope.launch(Dispatchers.IO) {
            val persistedId = app.container.repository.createFocusSession(
                courseId = courseId,
                startedAt = now,
                endsAt = endsAt
            )
            val syncedState = (currentState ?: bootstrapState).copy(focusSessionId = persistedId)
            currentState = syncedState
            FocusSessionStateHolder.updateRaidState(syncedState)

            // If screen is already unlocked when class raid starts, begin unlock timer immediately
            if (isDeviceCurrentlyUnlocked()) {
                handleEvent(FocusRaidEvent.ScreenUnlocked(System.currentTimeMillis()))
            }
            startTicker()
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            while (isActive) {
                delay(1000L)
                val now = System.currentTimeMillis()
                handleEvent(FocusRaidEvent.Tick(now))
                val live = currentState ?: break
                if (live.isFinished) break

                updateForegroundNotification(live)
                if (live.phase == FocusRaidPhase.SHIELD_BREAK && overlayManager?.isShowing() == true) {
                    overlayManager?.updateCountdown(live.courseName, live.remainingRaidMillis(now))
                }
            }
        }
    }

    private fun handleEvent(event: FocusRaidEvent) {
        val previous = currentState ?: return
        val syncedBlocked = FocusSessionStateHolder.activeRaidState.value?.blockedNotificationsCount
            ?: previous.blockedNotificationsCount
        val stateWithBlocked = previous.copy(blockedNotificationsCount = syncedBlocked)
        val transition = FocusShieldStateMachine.reduce(stateWithBlocked, event)
        currentState = transition.state
        FocusSessionStateHolder.updateRaidState(transition.state)

        transition.effects.forEach { effect ->
            executeEffect(transition.state, effect)
        }
    }

    private fun executeEffect(state: FocusRaidState, effect: FocusRaidEffect) {
        val app = applicationContext as? UniPilotApp ?: return

        when (effect) {
            is FocusRaidEffect.ShieldDamaged -> {
                vibrateWarning(isCritical = false)
                postShieldAlertNotification(
                    title = "Escudo dañado (${effect.remainingShields}/3)",
                    body = "Desbloqueo > 15s detectado (${effect.xpPenalty} XP). Bloquea tu pantalla para proteger el Raid."
                )
                serviceScope.launch(Dispatchers.IO) {
                    app.container.repository.applyXpDelta(effect.xpPenalty)
                    persistSessionTelemetry(app, state, finalXp = state.accumulatedXpDelta)
                }
            }

            FocusRaidEffect.TriggerShieldBreak -> {
                vibrateWarning(isCritical = true)
                postShieldAlertNotification(
                    title = "SHIELD BREAK ACTIVADO",
                    body = "0 escudos restantes. Pantalla de contención activa hasta finalizar la clase."
                )
                serviceScope.launch(Dispatchers.IO) {
                    persistSessionTelemetry(app, state, finalXp = state.accumulatedXpDelta)
                }
                val overlayDisplayed = overlayManager?.show(
                    courseName = state.courseName,
                    remainingMillis = state.remainingRaidMillis()
                ) ?: false
                if (!overlayDisplayed) {
                    runCatching {
                        startActivity(ShieldBreakActivity.createIntent(this))
                    }
                }
            }

            is FocusRaidEffect.TacticalPauseStarted -> {
                overlayManager?.dismiss()
                updateForegroundNotification(state)
                serviceScope.launch(Dispatchers.IO) {
                    persistSessionTelemetry(app, state, finalXp = state.accumulatedXpDelta)
                }
            }

            is FocusRaidEffect.PhotoModeStarted -> {
                overlayManager?.dismiss()
                updateForegroundNotification(state)
            }

            is FocusRaidEffect.SuspensionEnded -> {
                updateForegroundNotification(state)
            }

            is FocusRaidEffect.CompleteRaid -> {
                tickerJob?.cancel()
                overlayManager?.dismiss()
                unregisterUnlockMonitor()
                serviceScope.launch(Dispatchers.IO) {
                    val entity = buildSessionEntity(state, finalXp = state.accumulatedXpDelta)
                    app.container.repository.completeFocusSessionWithAttendance(
                        session = entity,
                        xpBonus = effect.xpBonus,
                        grantAttendance = effect.grantAttendancePresent
                    )
                    val blockedCount = app.container.repository
                        .getBlockedNotificationsForSession(state.focusSessionId).size
                    postShieldAlertNotification(
                        title = "Raid Completado • +${effect.xpBonus} XP",
                        body = "Asistencia PRESENT registrada en ${state.courseName}. Buzón Post-Clase: $blockedCount avisos liberados."
                    )
                    FocusSessionStateHolder.markSessionFinished(state.focusSessionId)
                    stopForegroundAndSelf()
                }
            }

            is FocusRaidEffect.AbandonRaid -> {
                tickerJob?.cancel()
                overlayManager?.dismiss()
                unregisterUnlockMonitor()
                serviceScope.launch(Dispatchers.IO) {
                    persistSessionTelemetry(app, state, finalXp = state.accumulatedXpDelta)
                    app.container.repository.abandonFocusRaidPenalty()
                    app.container.preferences.setActiveFocusSessionId(null)
                    postShieldAlertNotification(
                        title = "Raid Abandonado (${effect.xpPenalty} XP)",
                        body = "Tu racha diaria se reinició a 0 y se liberó tu Buzón Post-Clase."
                    )
                    FocusSessionStateHolder.markSessionFinished(state.focusSessionId)
                    stopForegroundAndSelf()
                }
            }
        }
    }

    private suspend fun persistSessionTelemetry(
        app: UniPilotApp,
        state: FocusRaidState,
        finalXp: Int
    ) {
        if (state.focusSessionId <= 0L) return
        app.container.repository.updateFocusSession(buildSessionEntity(state, finalXp))
    }

    private fun buildSessionEntity(state: FocusRaidState, finalXp: Int): FocusSessionEntity =
        FocusSessionEntity(
            id = state.focusSessionId,
            courseId = state.courseId,
            startedAt = state.startedAtEpochMs,
            endsAt = state.endsAtEpochMs,
            initialShields = state.initialShields,
            remainingShields = state.remainingShields,
            tacticalPausesUsed = state.tacticalPausesUsed,
            shieldBreakTriggered = state.shieldBreakTriggered,
            xpEarned = finalXp
        )

    private fun promoteToForeground(state: FocusRaidState) {
        val notification = buildFocusNotification(state)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateForegroundNotification(state: FocusRaidState) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        NotificationManagerCompat.from(this)
            .notify(NOTIFICATION_ID, buildFocusNotification(state))
    }

    private fun buildFocusNotification(state: FocusRaidState): android.app.Notification {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        val contentIntent = launchIntent?.let {
            PendingIntent.getActivity(
                this,
                3001,
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
        val phaseLabel = when (state.phase) {
            FocusRaidPhase.ACTIVE -> "Escudos: ${state.remainingShields}/3"
            FocusRaidPhase.TACTICAL_PAUSE -> "Pausa Táctica (${ShieldBreakOverlayManager.formatCountdown(state.remainingSuspensionMillis())})"
            FocusRaidPhase.PHOTO_MODE -> "Modo Foto (${ShieldBreakOverlayManager.formatCountdown(state.remainingSuspensionMillis())})"
            FocusRaidPhase.SHIELD_BREAK -> "SHIELD BREAK • 0/3 Escudos"
            FocusRaidPhase.COMPLETED -> "Completado"
            FocusRaidPhase.ABANDONED -> "Abandonado"
        }
        val countdown = ShieldBreakOverlayManager.formatCountdown(state.remainingRaidMillis())

        return NotificationCompat.Builder(this, NotificationChannels.FOCUS_RAID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("${state.courseName} • $countdown")
            .setContentText("$phaseLabel • Bloqueadas: ${state.blockedNotificationsCount}")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .apply { if (contentIntent != null) setContentIntent(contentIntent) }
            .build()
    }

    private fun postShieldAlertNotification(title: String, body: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val notification = NotificationCompat.Builder(this, NotificationChannels.SHIELD_ALERTS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(this).notify(ALERT_NOTIFICATION_ID, notification)
    }

    private fun vibrateWarning(isCritical: Boolean) {
        val deviceVibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            manager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        if (!deviceVibrator.hasVibrator()) return
        val effect = if (isCritical) {
            VibrationEffect.createWaveform(longArrayOf(0L, 400L, 150L, 400L, 150L, 600L), -1)
        } else {
            VibrationEffect.createWaveform(longArrayOf(0L, 250L, 120L, 250L), -1)
        }
        deviceVibrator.vibrate(effect)
    }

    private fun registerUnlockMonitor() {
        if (unlockReceiver != null) return
        val receiver = UnlockMonitorReceiver(
            onUserPresent = { timestamp ->
                handleEvent(FocusRaidEvent.ScreenUnlocked(timestamp))
            },
            onScreenOff = { timestamp ->
                handleEvent(FocusRaidEvent.ScreenLocked(timestamp))
            }
        )
        ContextCompat.registerReceiver(
            this,
            receiver,
            UnlockMonitorReceiver.createIntentFilter(),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        unlockReceiver = receiver
    }

    private fun unregisterUnlockMonitor() {
        unlockReceiver?.let { receiver ->
            runCatching { unregisterReceiver(receiver) }
        }
        unlockReceiver = null
    }

    private fun isDeviceCurrentlyUnlocked(): Boolean {
        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        return powerManager.isInteractive && !keyguardManager.isKeyguardLocked
    }

    private fun launchEmergencyDialer() {
        val dialIntent = Intent(Intent.ACTION_DIAL).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(dialIntent) }
    }

    private fun launchCameraForNotes() {
        val cameraIntent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(cameraIntent) }
    }

    private fun stopForegroundAndSelf() {
        currentState = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    companion object {
        private const val NOTIFICATION_ID = 3000
        private const val ALERT_NOTIFICATION_ID = 3005

        const val ACTION_START_RAID = "com.unipilot.app.action.START_RAID"
        const val ACTION_TACTICAL_PAUSE = "com.unipilot.app.action.TACTICAL_PAUSE"
        const val ACTION_PHOTO_MODE = "com.unipilot.app.action.PHOTO_MODE"
        const val ACTION_END_SUSPENSION = "com.unipilot.app.action.END_SUSPENSION"
        const val ACTION_ABANDON_RAID = "com.unipilot.app.action.ABANDON_RAID"
        const val ACTION_SIMULATE_UNLOCK = "com.unipilot.app.action.SIMULATE_UNLOCK"

        const val EXTRA_COURSE_ID = "extra_course_id"
        const val EXTRA_COURSE_NAME = "extra_course_name"
        const val EXTRA_DURATION_MINUTES = "extra_duration_minutes"
        const val EXTRA_HELD_DURATION_MS = "extra_held_duration_ms"
        const val EXTRA_LAUNCH_CAMERA = "extra_launch_camera"

        fun startRaid(
            context: Context,
            courseId: String,
            courseName: String,
            durationMinutes: Int
        ) {
            val intent = Intent(context, FocusSessionService::class.java).apply {
                action = ACTION_START_RAID
                putExtra(EXTRA_COURSE_ID, courseId)
                putExtra(EXTRA_COURSE_NAME, courseName)
                putExtra(EXTRA_DURATION_MINUTES, durationMinutes)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun requestTacticalPause(context: Context) {
            context.startService(
                Intent(context, FocusSessionService::class.java).apply {
                    action = ACTION_TACTICAL_PAUSE
                }
            )
        }

        fun requestPhotoMode(context: Context, launchCamera: Boolean = true) {
            context.startService(
                Intent(context, FocusSessionService::class.java).apply {
                    action = ACTION_PHOTO_MODE
                    putExtra(EXTRA_LAUNCH_CAMERA, launchCamera)
                }
            )
        }

        fun endSuspensionEarly(context: Context) {
            context.startService(
                Intent(context, FocusSessionService::class.java).apply {
                    action = ACTION_END_SUSPENSION
                }
            )
        }

        fun abandonRaid(context: Context, heldDurationMs: Long) {
            context.startService(
                Intent(context, FocusSessionService::class.java).apply {
                    action = ACTION_ABANDON_RAID
                    putExtra(EXTRA_HELD_DURATION_MS, heldDurationMs)
                }
            )
        }
    }
}
