package com.unipilot.app.domain.usecase

import com.unipilot.app.domain.model.AssessmentStatus
import com.unipilot.app.domain.model.AssessmentType

data class MissionItem(
    val id: String,
    val courseId: String,
    val title: String,
    val type: AssessmentType,
    val weightPct: Int,
    val dueDateEpoch: Long,
    val status: AssessmentStatus,
    val evidenceNote: String,
    val score: Double?
)

enum class MissionUrgency {
    OVERDUE,
    CRITICAL_24H,
    WARNING_48H,
    UPCOMING,
    COMPLETED
}

data class MissionReminderSchedule(
    val assessmentId: String,
    val reminder48hEpoch: Long?,
    val reminder24hEpoch: Long?
)

class SortMissionsUseCase {

    fun sortMissions(missions: List<MissionItem>): List<MissionItem> {
        return missions.sortedWith(
            compareBy<MissionItem> { it.status == AssessmentStatus.SUBMITTED }
                .thenBy { it.dueDateEpoch }
                .thenByDescending { it.weightPct }
                .thenBy { it.type != AssessmentType.EXAM }
        )
    }

    fun evaluateUrgency(mission: MissionItem, nowEpochMs: Long): MissionUrgency {
        if (mission.status == AssessmentStatus.SUBMITTED) return MissionUrgency.COMPLETED
        val remainingMs = mission.dueDateEpoch - nowEpochMs
        return when {
            remainingMs <= 0L -> MissionUrgency.OVERDUE
            remainingMs <= HOURS_24_MS -> MissionUrgency.CRITICAL_24H
            remainingMs <= HOURS_48_MS -> MissionUrgency.WARNING_48H
            else -> MissionUrgency.UPCOMING
        }
    }

    fun computeReminderSchedule(
        assessmentId: String,
        dueDateEpoch: Long,
        nowEpochMs: Long
    ): MissionReminderSchedule {
        val trigger48h = (dueDateEpoch - HOURS_48_MS).takeIf { it > nowEpochMs }
        val trigger24h = (dueDateEpoch - HOURS_24_MS).takeIf { it > nowEpochMs }
        return MissionReminderSchedule(
            assessmentId = assessmentId,
            reminder48hEpoch = trigger48h,
            reminder24hEpoch = trigger24h
        )
    }

    companion object {
        const val HOURS_24_MS = 24 * 60 * 60 * 1000L
        const val HOURS_48_MS = 48 * 60 * 60 * 1000L
    }
}
