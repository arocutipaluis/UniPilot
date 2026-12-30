package com.unipilot.app.service.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

class MorningAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_TRIGGER_MORNING_ALARM) return

        val courseId = intent.getStringExtra(EXTRA_COURSE_ID).orEmpty()
        val courseName = intent.getStringExtra(EXTRA_COURSE_NAME).orEmpty()
            .ifBlank { "Primera clase del día" }
        val classStartTime = intent.getStringExtra(EXTRA_CLASS_START_TIME).orEmpty()
            .ifBlank { "08:30" }
        val isDemo = intent.getBooleanExtra(EXTRA_IS_DEMO, false)

        val serviceIntent = MorningAlarmService.createStartIntent(
            context = context,
            courseId = courseId,
            courseName = courseName,
            classStartTime = classStartTime,
            isDemo = isDemo
        )
        ContextCompat.startForegroundService(context, serviceIntent)
    }

    companion object {
        const val ACTION_TRIGGER_MORNING_ALARM = "com.unipilot.app.action.TRIGGER_MORNING_ALARM"
        const val EXTRA_COURSE_ID = "extra_course_id"
        const val EXTRA_COURSE_NAME = "extra_course_name"
        const val EXTRA_CLASS_START_TIME = "extra_class_start_time"
        const val EXTRA_IS_DEMO = "extra_is_demo"
    }
}
