package com.unipilot.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import com.unipilot.app.data.local.entity.AssessmentEntity
import com.unipilot.app.data.local.entity.AttendanceLogEntity
import com.unipilot.app.data.local.entity.BlockedNotificationEntity
import com.unipilot.app.data.local.entity.ClassSessionEntity
import com.unipilot.app.data.local.entity.CourseEntity
import com.unipilot.app.data.local.entity.CourseWithSessions
import com.unipilot.app.data.local.entity.FocusSessionEntity
import com.unipilot.app.data.local.entity.PlayerProfileEntity
import com.unipilot.app.domain.model.AssessmentStatus
import com.unipilot.app.domain.model.AttendanceStatus
import com.unipilot.app.domain.model.PlayerRank
import kotlinx.coroutines.flow.Flow

@Dao
interface CourseDao {
    @Query("SELECT * FROM courses ORDER BY name ASC")
    fun observeAllCourses(): Flow<List<CourseEntity>>

    @Transaction
    @Query("SELECT * FROM courses ORDER BY name ASC")
    fun observeCoursesWithSessions(): Flow<List<CourseWithSessions>>

    @Query("SELECT * FROM courses ORDER BY name ASC")
    suspend fun getAllCourses(): List<CourseEntity>

    @Query("SELECT * FROM courses WHERE id = :courseId LIMIT 1")
    suspend fun getCourseById(courseId: String): CourseEntity?

    @Upsert
    suspend fun upsertCourses(courses: List<CourseEntity>)

    @Upsert
    suspend fun upsertCourse(course: CourseEntity)

    @Query("UPDATE courses SET currentAbsences = :absences WHERE id = :courseId")
    suspend fun updateCurrentAbsences(courseId: String, absences: Int)

    @Query("DELETE FROM courses")
    suspend fun deleteAll()
}

@Dao
interface ClassSessionDao {
    @Query("SELECT * FROM class_sessions ORDER BY dayOfWeek ASC, startTime ASC")
    fun observeAllSessions(): Flow<List<ClassSessionEntity>>

    @Query("SELECT * FROM class_sessions ORDER BY dayOfWeek ASC, startTime ASC")
    suspend fun getAllSessions(): List<ClassSessionEntity>

    @Query("SELECT * FROM class_sessions WHERE dayOfWeek = :dayOfWeek ORDER BY startTime ASC")
    suspend fun getSessionsForDay(dayOfWeek: Int): List<ClassSessionEntity>

    @Query("SELECT * FROM class_sessions WHERE courseId = :courseId ORDER BY dayOfWeek ASC, startTime ASC")
    suspend fun getSessionsForCourse(courseId: String): List<ClassSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(sessions: List<ClassSessionEntity>)

    @Query("DELETE FROM class_sessions")
    suspend fun deleteAll()
}

@Dao
interface AssessmentDao {
    @Query("SELECT * FROM assessments ORDER BY dueDateEpoch ASC")
    fun observeAllAssessments(): Flow<List<AssessmentEntity>>

    @Query("SELECT * FROM assessments WHERE courseId = :courseId ORDER BY dueDateEpoch ASC")
    fun observeAssessmentsForCourse(courseId: String): Flow<List<AssessmentEntity>>

    @Query("SELECT * FROM assessments WHERE status != 'SUBMITTED' AND dueDateEpoch >= :fromEpoch ORDER BY dueDateEpoch ASC")
    suspend fun getUpcomingPendingAssessments(fromEpoch: Long): List<AssessmentEntity>

    @Query("SELECT * FROM assessments WHERE id = :id LIMIT 1")
    suspend fun getAssessmentById(id: String): AssessmentEntity?

    @Upsert
    suspend fun upsertAssessment(assessment: AssessmentEntity)

    @Upsert
    suspend fun upsertAll(assessments: List<AssessmentEntity>)

    @Query("UPDATE assessments SET status = :status, evidenceNote = :evidenceNote, score = :score WHERE id = :id")
    suspend fun updateAssessmentProgress(
        id: String,
        status: AssessmentStatus,
        evidenceNote: String,
        score: Double?
    )

    @Query("DELETE FROM assessments WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface AttendanceLogDao {
    @Query("SELECT * FROM attendance_logs ORDER BY sessionDateEpoch DESC")
    fun observeAllLogs(): Flow<List<AttendanceLogEntity>>

    @Query("SELECT * FROM attendance_logs WHERE courseId = :courseId ORDER BY sessionDateEpoch DESC")
    fun observeLogsForCourse(courseId: String): Flow<List<AttendanceLogEntity>>

    @Query("SELECT * FROM attendance_logs ORDER BY sessionDateEpoch DESC")
    suspend fun getAllLogs(): List<AttendanceLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: AttendanceLogEntity): Long

    @Query("SELECT COUNT(*) FROM attendance_logs WHERE status = :status")
    suspend fun countByStatus(status: AttendanceStatus): Int

    @Query("SELECT COUNT(*) FROM attendance_logs WHERE courseId = :courseId AND status = 'ABSENT'")
    suspend fun countAbsencesForCourse(courseId: String): Int
}

@Dao
interface FocusSessionDao {
    @Query("SELECT * FROM focus_sessions ORDER BY startedAt DESC")
    fun observeAllSessions(): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions ORDER BY startedAt DESC LIMIT 1")
    fun observeLatestSession(): Flow<FocusSessionEntity?>

    @Query("SELECT * FROM focus_sessions WHERE id = :id LIMIT 1")
    suspend fun getSessionById(id: Long): FocusSessionEntity?

    @Query("SELECT * FROM focus_sessions WHERE endsAt > :nowEpoch ORDER BY startedAt DESC LIMIT 1")
    suspend fun getActiveSession(nowEpoch: Long): FocusSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: FocusSessionEntity): Long

    @Update
    suspend fun updateSession(session: FocusSessionEntity)
}

@Dao
interface BlockedNotificationDao {
    @Query("SELECT * FROM blocked_notifications WHERE focusSessionId = :focusSessionId ORDER BY receivedAt DESC")
    fun observeNotificationsForSession(focusSessionId: Long): Flow<List<BlockedNotificationEntity>>

    @Query("SELECT * FROM blocked_notifications ORDER BY receivedAt DESC LIMIT :limit")
    fun observeRecentNotifications(limit: Int = 50): Flow<List<BlockedNotificationEntity>>

    @Query("SELECT * FROM blocked_notifications WHERE focusSessionId = :focusSessionId ORDER BY receivedAt DESC")
    suspend fun getNotificationsForSession(focusSessionId: Long): List<BlockedNotificationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(notification: BlockedNotificationEntity): Long

    @Query("DELETE FROM blocked_notifications WHERE focusSessionId = :focusSessionId")
    suspend fun clearForSession(focusSessionId: Long)
}

@Dao
interface PlayerProfileDao {
    @Query("SELECT * FROM player_profile WHERE id = 1 LIMIT 1")
    fun observeProfile(): Flow<PlayerProfileEntity?>

    @Query("SELECT * FROM player_profile WHERE id = 1 LIMIT 1")
    suspend fun getProfile(): PlayerProfileEntity?

    @Upsert
    suspend fun upsertProfile(profile: PlayerProfileEntity)

    @Query("UPDATE player_profile SET totalXp = :newTotalXp, currentRank = :newRank WHERE id = 1")
    suspend fun updateXpAndRank(newTotalXp: Int, newRank: PlayerRank)

    @Query("UPDATE player_profile SET dailyStreak = :newStreak, totalXp = :newTotalXp, currentRank = :newRank WHERE id = 1")
    suspend fun updateStreakXpAndRank(newStreak: Int, newTotalXp: Int, newRank: PlayerRank)

    @Query("UPDATE player_profile SET wakeUpLeadMinutes = :minutes WHERE id = 1")
    suspend fun updateWakeUpLeadMinutes(minutes: Int)

    @Query("UPDATE player_profile SET supervisorPinHash = :pinHash WHERE id = 1")
    suspend fun updateSupervisorPinHash(pinHash: String)
}
