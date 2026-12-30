package com.unipilot.app.service.focus

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter

class UnlockMonitorReceiver(
    private val onUserPresent: (Long) -> Unit,
    private val onScreenOff: (Long) -> Unit
) : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val now = System.currentTimeMillis()
        when (intent.action) {
            Intent.ACTION_USER_PRESENT -> onUserPresent(now)
            Intent.ACTION_SCREEN_OFF -> onScreenOff(now)
        }
    }

    companion object {
        fun createIntentFilter(): IntentFilter = IntentFilter().apply {
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
    }
}
