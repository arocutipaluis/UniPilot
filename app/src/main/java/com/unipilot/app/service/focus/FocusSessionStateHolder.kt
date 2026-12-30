package com.unipilot.app.service.focus

import com.unipilot.app.domain.rules.FocusRaidState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object FocusSessionStateHolder {
    private val _activeRaidState = MutableStateFlow<FocusRaidState?>(null)
    val activeRaidState: StateFlow<FocusRaidState?> = _activeRaidState.asStateFlow()

    private val _lastFinishedSessionId = MutableStateFlow<Long?>(null)
    val lastFinishedSessionId: StateFlow<Long?> = _lastFinishedSessionId.asStateFlow()

    private val _postClassInboxReleased = MutableStateFlow(false)
    val postClassInboxReleased: StateFlow<Boolean> = _postClassInboxReleased.asStateFlow()

    private val _notificationListenerConnected = MutableStateFlow(false)
    val notificationListenerConnected: StateFlow<Boolean> = _notificationListenerConnected.asStateFlow()

    fun isRaidActive(): Boolean {
        val state = _activeRaidState.value ?: return false
        return !state.isFinished
    }

    fun updateRaidState(state: FocusRaidState?) {
        _activeRaidState.value = state
    }

    fun incrementBlockedCount() {
        val current = _activeRaidState.value ?: return
        if (!current.isFinished) {
            _activeRaidState.value = current.copy(
                blockedNotificationsCount = current.blockedNotificationsCount + 1
            )
        }
    }

    fun markSessionFinished(sessionId: Long) {
        _lastFinishedSessionId.value = sessionId
        _postClassInboxReleased.value = true
        _activeRaidState.value = null
    }

    fun clearPostClassInboxBadge() {
        _postClassInboxReleased.value = false
    }

    fun setListenerConnected(connected: Boolean) {
        _notificationListenerConnected.value = connected
    }
}
