package com.unipilot.app.data.importer

import kotlinx.serialization.Serializable

@Serializable
data class SchedulePayloadDto(
    val version: Int = 1,
    val term: String,
    val wakeUpLeadMinutes: Int = 75,
    val courses: List<CourseScheduleDto>,
    val assessments: List<AssessmentDto> = emptyList()
)

@Serializable
data class CourseScheduleDto(
    val id: String,
    val code: String,
    val name: String,
    val credits: Int,
    val modality: String,
    val totalSessions: Int,
    val maxAbsencesAllowed: Int,
    val currentAbsences: Int = 0,
    val schedule: List<ClassSlotDto> = emptyList()
)

@Serializable
data class ClassSlotDto(
    val dayOfWeek: Int,
    val startTime: String,
    val endTime: String
)

@Serializable
data class AssessmentDto(
    val id: String,
    val courseId: String,
    val title: String,
    val type: String = "DELIVERABLE",
    val weightPct: Int = 10,
    val dueDateEpoch: Long,
    val status: String = "PENDING",
    val evidenceNote: String = "",
    val score: Double? = null
)
