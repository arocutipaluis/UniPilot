package com.unipilot.app.service.focus

import android.app.Notification
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.unipilot.app.UniPilotApp
import com.unipilot.app.data.preferences.UserPreferencesSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class DistractionNotificationListener : NotificationListenerService() {

    private var serviceScope: CoroutineScope? = null

    @Volatile
    private var cachedBlacklist: Set<String> = UserPreferencesSnapshot.DEFAULT_BLACKLISTED_PACKAGES

    override fun onListenerConnected() {
        super.onListenerConnected()
        FocusSessionStateHolder.setListenerConnected(true)
        serviceScope?.cancel()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        serviceScope = scope

        val app = applicationContext as? UniPilotApp ?: return
        scope.launch {
            app.container.preferences.preferencesFlow.collectLatest { prefs ->
                cachedBlacklist = prefs.blacklistedPackages
            }
        }
    }

    override fun onListenerDisconnected() {
        FocusSessionStateHolder.setListenerConnected(false)
        serviceScope?.cancel()
        serviceScope = null
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        FocusSessionStateHolder.setListenerConnected(false)
        serviceScope?.cancel()
        serviceScope = null
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val activeState = FocusSessionStateHolder.activeRaidState.value ?: return
        if (activeState.isFinished) return

        val pkg = sbn.packageName ?: return
        if (pkg == applicationContext.packageName || pkg in PROTECTED_EMERGENCY_PACKAGES) {
            return
        }

        if (pkg !in cachedBlacklist) return

        // Suppress distracting notification immediately
        runCatching { cancelNotification(sbn.key) }

        val extras = sbn.notification?.extras
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
            .ifBlank { resolveAppLabel(pkg) }
        val bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val bodyText = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val finalText = bigText.ifBlank { bodyText }.ifBlank { "Notificación silenciada durante clase" }
        val appName = resolveAppLabel(pkg)
        val receivedAt = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis()

        FocusSessionStateHolder.incrementBlockedCount()

        val app = applicationContext as? UniPilotApp ?: return
        val scope = serviceScope ?: CoroutineScope(SupervisorJob() + Dispatchers.IO).also {
            serviceScope = it
        }
        scope.launch {
            runCatching {
                app.container.repository.logBlockedNotification(
                    focusSessionId = activeState.focusSessionId,
                    packageName = pkg,
                    appName = appName,
                    title = title,
                    text = finalText,
                    receivedAt = receivedAt
                )
            }
        }
    }

    private fun resolveAppLabel(packageName: String): String {
        return runCatching {
            val info = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrElse {
            UserPreferencesSnapshot.DEFAULT_DISTRACTION_CATALOG
                .firstOrNull { it.packageName == packageName }
                ?.displayName
                ?: packageName
        }
    }

    companion object {
        private val PROTECTED_EMERGENCY_PACKAGES = setOf(
            "com.android.phone",
            "com.android.dialer",
            "com.google.android.dialer",
            "com.samsung.android.dialer",
            "com.android.incallui",
            "com.android.server.telecom",
            "com.android.cellbroadcastreceiver"
        )
    }
}
