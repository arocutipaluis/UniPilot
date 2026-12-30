package com.unipilot.app.ui.morning

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import com.unipilot.app.UniPilotApp
import com.unipilot.app.service.alarm.MorningAlarmService
import com.unipilot.app.ui.theme.UniPilotTheme
import kotlinx.coroutines.launch

class MorningRoutineActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureLockScreenPresentation()

        val app = application as UniPilotApp
        val repository = app.container.repository
        val scheduler = app.container.morningAlarmScheduler

        val fallbackCourse = intent.getStringExtra(EXTRA_COURSE_NAME).orEmpty()
            .ifBlank { "Primera clase del día" }
        val fallbackTime = intent.getStringExtra(EXTRA_CLASS_START_TIME).orEmpty()
            .ifBlank { "08:30" }

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (!MorningAlarmService.liveState.value.isRinging) {
                        finish()
                    }
                }
            }
        )

        setContent {
            val liveAlarm by MorningAlarmService.liveState.collectAsState()
            val prefs by repository.preferencesFlow.collectAsState(initial = null)
            val hasPin = prefs?.hasSupervisorPin ?: true

            UniPilotTheme {
                MorningRoutineHudScreen(
                    courseName = liveAlarm.courseName.ifBlank { fallbackCourse },
                    classStartTime = liveAlarm.classStartTime.ifBlank { fallbackTime },
                    isAlarmRinging = liveAlarm.isRinging,
                    hasConfiguredPin = hasPin,
                    onVerifyPin = { enteredPin ->
                        val verified = repository.verifySupervisorPin(enteredPin)
                        if (verified) {
                            startService(MorningAlarmService.createDismissIntent(this@MorningRoutineActivity))
                            repository.completeMorningRoutineCheckIn()
                            scheduler.rescheduleNextMorningAlarm()
                        }
                        verified
                    },
                    onRoutineCompleted = {
                        if (!hasPin && liveAlarm.isRinging) {
                            startService(MorningAlarmService.createDismissIntent(this@MorningRoutineActivity))
                        }
                        lifecycleScope.launch {
                            scheduler.rescheduleNextMorningAlarm()
                        }
                        finish()
                    },
                    onClosePreview = if (!liveAlarm.isRinging) {
                        { finish() }
                    } else {
                        null
                    }
                )
            }
        }
    }

    private fun configureLockScreenPresentation() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        keyguardManager.requestDismissKeyguard(this, null)
    }

    companion object {
        private const val EXTRA_COURSE_NAME = "extra_course_name"
        private const val EXTRA_CLASS_START_TIME = "extra_class_start_time"
        private const val EXTRA_ALARM_ACTIVE = "extra_alarm_active"

        fun createIntent(
            context: Context,
            courseName: String,
            classStartTime: String,
            alarmActive: Boolean
        ): Intent = Intent(context, MorningRoutineActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
            putExtra(EXTRA_COURSE_NAME, courseName)
            putExtra(EXTRA_CLASS_START_TIME, classStartTime)
            putExtra(EXTRA_ALARM_ACTIVE, alarmActive)
        }
    }
}
