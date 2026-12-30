package com.unipilot.app.data.importer

import android.content.Context
import androidx.room.withTransaction
import com.unipilot.app.data.local.AppDatabase
import com.unipilot.app.data.local.entity.AssessmentEntity
import com.unipilot.app.data.local.entity.ClassSessionEntity
import com.unipilot.app.data.local.entity.CourseEntity
import com.unipilot.app.data.local.entity.PlayerProfileEntity
import com.unipilot.app.data.preferences.UserPreferencesRepository
import com.unipilot.app.domain.model.AssessmentStatus
import com.unipilot.app.domain.model.AssessmentType
import kotlinx.serialization.json.Json

data class ScheduleImportResult(
    val term: String,
    val coursesImported: Int,
    val classSessionsImported: Int,
    val assessmentsImported: Int,
    val wakeUpLeadMinutes: Int
)

class ScheduleImporter(
    private val context: Context,
    private val database: AppDatabase,
    private val preferencesRepository: UserPreferencesRepository
) {
    suspend fun importFromAssets(
        assetFileName: String = DEFAULT_ASSET_FILE
    ): ScheduleImportResult {
        val rawJson = context.assets.open(assetFileName).bufferedReader(Charsets.UTF_8).use {
            it.readText()
        }
        return importFromJsonString(rawJson)
    }

    suspend fun importFromJsonString(rawJson: String): ScheduleImportResult {
        val payload = parseScheduleJson(rawJson)
        val courseEntities = payload.courses.map { dto ->
            CourseEntity(
                id = dto.id,
                code = dto.code,
                name = dto.name,
                credits = dto.credits,
                modality = dto.modality,
                totalSessions = dto.totalSessions,
                maxAbsencesAllowed = dto.maxAbsencesAllowed,
                currentAbsences = dto.currentAbsences
            )
        }
        val sessionEntities = payload.courses.flatMap { courseDto ->
            courseDto.schedule.map { slot ->
                ClassSessionEntity(
                    courseId = courseDto.id,
                    dayOfWeek = slot.dayOfWeek,
                    startTime = slot.startTime,
                    endTime = slot.endTime
                )
            }
        }
        val assessmentEntities = payload.assessments.map { dto ->
            AssessmentEntity(
                id = dto.id,
                courseId = dto.courseId,
                title = dto.title,
                type = AssessmentType.entries.firstOrNull { it.name == dto.type }
                    ?: AssessmentType.DELIVERABLE,
                weightPct = dto.weightPct.coerceIn(0, 100),
                dueDateEpoch = dto.dueDateEpoch,
                status = AssessmentStatus.entries.firstOrNull { it.name == dto.status }
                    ?: AssessmentStatus.PENDING,
                evidenceNote = dto.evidenceNote,
                score = dto.score
            )
        }

        database.withTransaction {
            database.courseDao().upsertCourses(courseEntities)
            database.classSessionDao().deleteAll()
            database.classSessionDao().insertAll(sessionEntities)
            if (assessmentEntities.isNotEmpty()) {
                database.assessmentDao().upsertAll(assessmentEntities)
            }
            val existingProfile = database.playerProfileDao().getProfile()
            if (existingProfile == null) {
                val pinHash = preferencesRepository.getSnapshot().supervisorPinHash
                database.playerProfileDao().upsertProfile(
                    PlayerProfileEntity(
                        id = 1,
                        supervisorPinHash = pinHash,
                        wakeUpLeadMinutes = payload.wakeUpLeadMinutes
                    )
                )
            } else {
                database.playerProfileDao().updateWakeUpLeadMinutes(payload.wakeUpLeadMinutes)
            }
        }

        preferencesRepository.setWakeUpLeadMinutes(payload.wakeUpLeadMinutes)
        preferencesRepository.setCurrentTerm(payload.term)

        return ScheduleImportResult(
            term = payload.term,
            coursesImported = courseEntities.size,
            classSessionsImported = sessionEntities.size,
            assessmentsImported = assessmentEntities.size,
            wakeUpLeadMinutes = payload.wakeUpLeadMinutes
        )
    }

    companion object {
        const val DEFAULT_ASSET_FILE = "demo_schedule.json"

        private val jsonParser = Json {
            ignoreUnknownKeys = true
            isLenient = false
        }

        fun parseScheduleJson(rawJson: String): SchedulePayloadDto {
            val payload = jsonParser.decodeFromString(SchedulePayloadDto.serializer(), rawJson)
            require(payload.courses.isNotEmpty()) { "Schedule JSON must contain at least one course." }
            payload.courses.forEach { course ->
                course.schedule.forEach { slot ->
                    require(slot.dayOfWeek in 1..7) {
                        "Invalid dayOfWeek ${slot.dayOfWeek} in course ${course.id}"
                    }
                }
            }
            return payload
        }
    }
}
