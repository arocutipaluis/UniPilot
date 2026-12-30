package com.unipilot.app.service.alarm

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.unipilot.app.UniPilotApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val isSupportedAction = action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_LOCKED_BOOT_COMPLETED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED

        if (!isSupportedAction) return

        val pendingResult = goAsync()
        val app = context.applicationContext as? UniPilotApp
        if (app == null) {
            pendingResult.finish()
            return
        }

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                app.container.morningAlarmScheduler.rescheduleNextMorningAlarm()
                val upcomingAssessments = app.container.database.assessmentDao()
                    .getUpcomingPendingAssessments(System.currentTimeMillis())
                upcomingAssessments.forEach { assessment ->
                    app.container.assessmentReminderScheduler.scheduleRemindersForAssessment(assessment)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
