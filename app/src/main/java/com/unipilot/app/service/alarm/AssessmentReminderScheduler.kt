package com.unipilot.app.service.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.unipilot.app.data.local.entity.AssessmentEntity
import com.unipilot.app.domain.model.AssessmentStatus
import com.unipilot.app.domain.usecase.SortMissionsUseCase

class AssessmentReminderScheduler(
    private val context: Context,
    private val sortMissionsUseCase: SortMissionsUseCase
) {
    private val alarmManager: AlarmManager
        get() = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun scheduleRemindersForAssessment(
        assessment: AssessmentEntity,
        nowEpochMs: Long = System.currentTimeMillis()
    ) {
        if (assessment.status == AssessmentStatus.SUBMITTED) {
            cancelRemindersForAssessment(assessment.id)
            return
        }

        val schedule = sortMissionsUseCase.computeReminderSchedule(
            assessmentId = assessment.id,
            dueDateEpoch = assessment.dueDateEpoch,
            nowEpochMs = nowEpochMs
        )

        schedule.reminder48hEpoch?.let { triggerMs ->
            enqueueReminder(assessment, hoursBefore = 48, triggerAtMillis = triggerMs)
        }
        schedule.reminder24hEpoch?.let { triggerMs ->
            enqueueReminder(assessment, hoursBefore = 24, triggerAtMillis = triggerMs)
        }
    }

    fun cancelRemindersForAssessment(assessmentId: String) {
        listOf(48, 24).forEach { hours ->
            val pendingIntent = buildReminderPendingIntent(
                assessmentId = assessmentId,
                title = "",
                typeLabel = "",
                weightPct = 0,
                hoursBefore = hours
            )
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    private fun enqueueReminder(
        assessment: AssessmentEntity,
        hoursBefore: Int,
        triggerAtMillis: Long
    ) {
        val pendingIntent = buildReminderPendingIntent(
            assessmentId = assessment.id,
            title = assessment.title,
            typeLabel = assessment.type.label,
            weightPct = assessment.weightPct,
            hoursBefore = hoursBefore
        )

        val canUseExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            alarmManager.canScheduleExactAlarms()

        if (canUseExact) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        }
    }

    private fun buildReminderPendingIntent(
        assessmentId: String,
        title: String,
        typeLabel: String,
        weightPct: Int,
        hoursBefore: Int
    ): PendingIntent {
        val intent = Intent(context, AssessmentReminderReceiver::class.java).apply {
            action = AssessmentReminderReceiver.ACTION_MISSION_REMINDER
            putExtra(AssessmentReminderReceiver.EXTRA_ASSESSMENT_ID, assessmentId)
            putExtra(AssessmentReminderReceiver.EXTRA_TITLE, title)
            putExtra(AssessmentReminderReceiver.EXTRA_TYPE_LABEL, typeLabel)
            putExtra(AssessmentReminderReceiver.EXTRA_WEIGHT_PCT, weightPct)
            putExtra(AssessmentReminderReceiver.EXTRA_HOURS_BEFORE, hoursBefore)
        }
        val requestCode = (assessmentId.hashCode() and 0x0FFF_FFFF) + hoursBefore
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
