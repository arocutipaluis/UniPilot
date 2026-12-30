package com.unipilot.app.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.unipilot.app.domain.model.AssessmentStatus
import com.unipilot.app.domain.model.AssessmentType
import com.unipilot.app.domain.model.AttendanceStatus
import com.unipilot.app.domain.model.PlayerRank

@Entity(tableName = "courses")
data class CourseEntity(
    @PrimaryKey val id: String,
    val code: String,
    val name: String,
    val credits: Int,
    val modality: String,
    val totalSessions: Int,
    val maxAbsencesAllowed: Int,
    val currentAbsences: Int = 0
)

@Entity(
    tableName = "class_sessions",
    foreignKeys = [
        ForeignKey(
            entity = CourseEntity::class,
            parentColumns = ["id"],
            childColumns = ["courseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["courseId"]), Index(value = ["dayOfWeek"])]
)
data class ClassSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val courseId: String,
    val dayOfWeek: Int,
    val startTime: String,
    val endTime: String
)

data class CourseWithSessions(
    @Embedded val course: CourseEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "courseId"
    )
    val sessions: List<ClassSessionEntity>
)

@Entity(
    tableName = "assessments",
    foreignKeys = [
        ForeignKey(
            entity = CourseEntity::class,
            parentColumns = ["id"],
            childColumns = ["courseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["courseId"]), Index(value = ["dueDateEpoch"])]
)
data class AssessmentEntity(
    @PrimaryKey val id: String,
    val courseId: String,
    val title: String,
    val type: AssessmentType,
    val weightPct: Int,
    val dueDateEpoch: Long,
    val status: AssessmentStatus = AssessmentStatus.PENDING,
    val evidenceNote: String = "",
    val score: Double? = null
)

@Entity(
    tableName = "attendance_logs",
    foreignKeys = [
        ForeignKey(
            entity = CourseEntity::class,
            parentColumns = ["id"],
            childColumns = ["courseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["courseId"]), Index(value = ["sessionDateEpoch"])]
)
data class AttendanceLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val courseId: String,
    val sessionDateEpoch: Long,
    val status: AttendanceStatus,
    val verifiedByFocusSession: Boolean = false
)

@Entity(
    tableName = "focus_sessions",
    foreignKeys = [
        ForeignKey(
            entity = CourseEntity::class,
            parentColumns = ["id"],
            childColumns = ["courseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["courseId"]), Index(value = ["startedAt"])]
)
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val courseId: String,
    val startedAt: Long,
    val endsAt: Long,
    val initialShields: Int = 3,
    val remainingShields: Int = 3,
    val tacticalPausesUsed: Int = 0,
    val shieldBreakTriggered: Boolean = false,
    val xpEarned: Int = 0
)

@Entity(
    tableName = "blocked_notifications",
    foreignKeys = [
        ForeignKey(
            entity = FocusSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["focusSessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["focusSessionId"]), Index(value = ["receivedAt"])]
)
data class BlockedNotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val focusSessionId: Long,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val receivedAt: Long
)

@Entity(tableName = "player_profile")
data class PlayerProfileEntity(
    @PrimaryKey val id: Int = 1,
    val totalXp: Int = 0,
    val currentRank: PlayerRank = PlayerRank.E,
    val dailyStreak: Int = 0,
    val supervisorPinHash: String = "",
    val wakeUpLeadMinutes: Int = 75
)
