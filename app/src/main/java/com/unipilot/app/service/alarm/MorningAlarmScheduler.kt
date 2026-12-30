package com.unipilot.app.service.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.unipilot.app.data.repository.UniPilotRepository
import com.unipilot.app.domain.usecase.ScheduleNextAlarmUseCase
import com.unipilot.app.domain.usecase.ScheduledAlarmTarget
import com.unipilot.app.domain.usecase.ScheduledSessionSlot
import com.unipilot.app.ui.morning.MorningRoutineActivity
import java.time.ZonedDateTime

sealed interface MorningAlarmScheduleResult {
    data class Scheduled(val target: ScheduledAlarmTarget) : MorningAlarmScheduleResult
    data object ExactAlarmPermissionRequired : MorningAlarmScheduleResult
    data object NoScheduledClasses : MorningAlarmScheduleResult
    data object DisabledByUser : MorningAlarmScheduleResult
}

class MorningAlarmScheduler(
    private val context: Context,
    private val repository: UniPilotRepository,
    private val scheduleNextAlarmUseCase: ScheduleNextAlarmUseCase
) {
    private val alarmManager: AlarmManager
        get() = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun canScheduleExactAlarms(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    suspend fun rescheduleNextMorningAlarm(
        now: ZonedDateTime = ZonedDateTime.now()
    ): MorningAlarmScheduleResult {
        val prefs = repository.preferences.getSnapshot()
        if (!prefs.morningAlarmEnabled) {
            cancelMorningAlarm()
            return MorningAlarmScheduleResult.DisabledByUser
        }

        val sessions = repository.getAllClassSessions().map { entity ->
            ScheduledSessionSlot(
                courseId = entity.courseId,
                dayOfWeek = entity.dayOfWeek,
                startTime = entity.startTime,
                endTime = entity.endTime
            )
        }

        val target = scheduleNextAlarmUseCase.computeNextMorningAlarm(
            sessions = sessions,
            wakeUpLeadMinutes = prefs.wakeUpLeadMinutes,
            now = now
        ) ?: run {
            cancelMorningAlarm()
            return MorningAlarmScheduleResult.NoScheduledClasses
        }

        if (!canScheduleExactAlarms()) {
            return MorningAlarmScheduleResult.ExactAlarmPermissionRequired
        }

        val courseName = repository.getCourseById(target.courseId)?.name ?: "Primera clase del día"
        enqueueAlarmClock(
            triggerAtMillis = target.triggerEpochMillis,
            courseId = target.courseId,
            courseName = courseName,
            classStartTime = target.classStartTime,
            isDemo = false
        )
        return MorningAlarmScheduleResult.Scheduled(target)
    }

    fun scheduleDemoAlarmInSeconds(seconds: Int = 5): Boolean {
        if (!canScheduleExactAlarms()) return false
        val triggerAt = System.currentTimeMillis() + (seconds.coerceIn(3, 60) * 1000L)
        enqueueAlarmClock(
            triggerAtMillis = triggerAt,
            courseId = "demo",
            courseName = "Prueba Alarma Matutina",
            classStartTime = "08:30",
            isDemo = true
        )
        return true
    }

    fun cancelMorningAlarm() {
        val operation = buildAlarmReceiverPendingIntent(
            courseId = "",
            courseName = "",
            classStartTime = "",
            isDemo = false
        )
        alarmManager.cancel(operation)
        operation.cancel()
    }

    private fun enqueueAlarmClock(
        triggerAtMillis: Long,
        courseId: String,
        courseName: String,
        classStartTime: String,
        isDemo: Boolean
    ) {
        val showIntent = PendingIntent.getActivity(
            context,
            SHOW_INTENT_REQUEST_CODE,
            MorningRoutineActivity.createIntent(
                context = context,
                courseName = courseName,
                classStartTime = classStartTime,
                alarmActive = true
            ),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val operationIntent = buildAlarmReceiverPendingIntent(
            courseId = courseId,
            courseName = courseName,
            classStartTime = classStartTime,
            isDemo = isDemo
        )

        val alarmClockInfo = AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent)
        alarmManager.setAlarmClock(alarmClockInfo, operationIntent)
    }

    private fun buildAlarmReceiverPendingIntent(
        courseId: String,
        courseName: String,
        classStartTime: String,
        isDemo: Boolean
    ): PendingIntent {
        val intent = Intent(context, MorningAlarmReceiver::class.java).apply {
            action = MorningAlarmReceiver.ACTION_TRIGGER_MORNING_ALARM
            putExtra(MorningAlarmReceiver.EXTRA_COURSE_ID, courseId)
            putExtra(MorningAlarmReceiver.EXTRA_COURSE_NAME, courseName)
            putExtra(MorningAlarmReceiver.EXTRA_CLASS_START_TIME, classStartTime)
            putExtra(MorningAlarmReceiver.EXTRA_IS_DEMO, isDemo)
        }
        return PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        private const val ALARM_REQUEST_CODE = 1001
        private const val SHOW_INTENT_REQUEST_CODE = 1002
    }
}
