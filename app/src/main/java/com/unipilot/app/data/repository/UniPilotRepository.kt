package com.unipilot.app.data.repository

import androidx.room.withTransaction
import com.unipilot.app.data.importer.ScheduleImportResult
import com.unipilot.app.data.importer.ScheduleImporter
import com.unipilot.app.data.local.AppDatabase
import com.unipilot.app.data.local.entity.AssessmentEntity
import com.unipilot.app.data.local.entity.AttendanceLogEntity
import com.unipilot.app.data.local.entity.BlockedNotificationEntity
import com.unipilot.app.data.local.entity.ClassSessionEntity
import com.unipilot.app.data.local.entity.CourseEntity
import com.unipilot.app.data.local.entity.CourseWithSessions
import com.unipilot.app.data.local.entity.FocusSessionEntity
import com.unipilot.app.data.local.entity.PlayerProfileEntity
import com.unipilot.app.data.preferences.UserPreferencesRepository
import com.unipilot.app.data.preferences.UserPreferencesSnapshot
import com.unipilot.app.domain.model.AssessmentStatus
import com.unipilot.app.domain.model.AssessmentType
import com.unipilot.app.domain.model.AttendanceStatus
import com.unipilot.app.domain.rules.XpAndRankCalculator
import com.unipilot.app.domain.rules.XpUpdateResult
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.util.UUID

class UniPilotRepository(
    private val database: AppDatabase,
    val preferences: UserPreferencesRepository,
    private val scheduleImporter: ScheduleImporter
) {
    val coursesWithSessionsFlow: Flow<List<CourseWithSessions>> =
        database.courseDao().observeCoursesWithSessions()

    val coursesFlow: Flow<List<CourseEntity>> =
        database.courseDao().observeAllCourses()

    val classSessionsFlow: Flow<List<ClassSessionEntity>> =
        database.classSessionDao().observeAllSessions()

    val assessmentsFlow: Flow<List<AssessmentEntity>> =
        database.assessmentDao().observeAllAssessments()

    val attendanceLogsFlow: Flow<List<AttendanceLogEntity>> =
        database.attendanceLogDao().observeAllLogs()

    val focusSessionsFlow: Flow<List<FocusSessionEntity>> =
        database.focusSessionDao().observeAllSessions()

    val recentBlockedNotificationsFlow: Flow<List<BlockedNotificationEntity>> =
        database.blockedNotificationDao().observeRecentNotifications(limit = 50)

    val playerProfileFlow: Flow<PlayerProfileEntity?> =
        database.playerProfileDao().observeProfile()

    val preferencesFlow: Flow<UserPreferencesSnapshot> =
        preferences.preferencesFlow

    suspend fun ensurePlayerProfileExists(): PlayerProfileEntity {
        val existing = database.playerProfileDao().getProfile()
        if (existing != null) return existing
        val prefs = preferences.getSnapshot()
        val created = PlayerProfileEntity(
            id = 1,
            supervisorPinHash = prefs.supervisorPinHash,
            wakeUpLeadMinutes = prefs.wakeUpLeadMinutes
        )
        database.playerProfileDao().upsertProfile(created)
        return created
    }

    suspend fun saveSupervisorPin(rawPin: String) {
        val hash = preferences.saveSupervisorPin(rawPin)
        ensurePlayerProfileExists()
        database.playerProfileDao().updateSupervisorPinHash(hash)
    }

    suspend fun verifySupervisorPin(rawPin: String): Boolean =
        preferences.verifySupervisorPin(rawPin)

    suspend fun importDemoSchedule(): ScheduleImportResult =
        scheduleImporter.importFromAssets()

    suspend fun updateWakeUpLeadMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(15, 180)
        preferences.setWakeUpLeadMinutes(clamped)
        ensurePlayerProfileExists()
        database.playerProfileDao().updateWakeUpLeadMinutes(clamped)
    }

    suspend fun getAllClassSessions(): List<ClassSessionEntity> =
        database.classSessionDao().getAllSessions()

    suspend fun getCourseById(courseId: String): CourseEntity? =
        database.courseDao().getCourseById(courseId)

    suspend fun applyXpDelta(delta: Int): XpUpdateResult {
        val profile = ensurePlayerProfileExists()
        val result = XpAndRankCalculator.applyXpDelta(profile.totalXp, delta)
        database.playerProfileDao().updateXpAndRank(result.newTotalXp, result.newRank)
        return result
    }

    suspend fun completeMorningRoutineCheckIn(): XpUpdateResult {
        val todayIso = LocalDate.now().toString()
        val prefs = preferences.getSnapshot()
        val profile = ensurePlayerProfileExists()
        val alreadyCheckedToday = prefs.lastMorningCheckInDate == todayIso

        val xpResult = XpAndRankCalculator.applyXpDelta(
            currentXp = profile.totalXp,
            delta = if (alreadyCheckedToday) 0 else XpAndRankCalculator.MORNING_ROUTINE_BONUS_XP
        )
        val nextStreak = if (alreadyCheckedToday) profile.dailyStreak else profile.dailyStreak + 1

        database.playerProfileDao().updateStreakXpAndRank(
            newStreak = nextStreak,
            newTotalXp = xpResult.newTotalXp,
            newRank = xpResult.newRank
        )
        preferences.setLastMorningCheckInDate(todayIso)
        return xpResult
    }

    suspend fun abandonFocusRaidPenalty(): XpUpdateResult {
        val profile = ensurePlayerProfileExists()
        val xpResult = XpAndRankCalculator.applyXpDelta(
            currentXp = profile.totalXp,
            delta = XpAndRankCalculator.ABANDON_RAID_PENALTY_XP
        )
        database.playerProfileDao().updateStreakXpAndRank(
            newStreak = 0,
            newTotalXp = xpResult.newTotalXp,
            newRank = xpResult.newRank
        )
        return xpResult
    }

    suspend fun createFocusSession(
        courseId: String,
        startedAt: Long,
        endsAt: Long
    ): Long {
        val sessionId = database.focusSessionDao().insertSession(
            FocusSessionEntity(
                courseId = courseId,
                startedAt = startedAt,
                endsAt = endsAt,
                initialShields = 3,
                remainingShields = 3,
                tacticalPausesUsed = 0,
                shieldBreakTriggered = false,
                xpEarned = 0
            )
        )
        preferences.setActiveFocusSessionId(sessionId)
        return sessionId
    }

    suspend fun updateFocusSession(session: FocusSessionEntity) {
        database.focusSessionDao().updateSession(session)
    }

    suspend fun getFocusSessionById(sessionId: Long): FocusSessionEntity? =
        database.focusSessionDao().getSessionById(sessionId)

    suspend fun completeFocusSessionWithAttendance(
        session: FocusSessionEntity,
        xpBonus: Int,
        grantAttendance: Boolean
    ): XpUpdateResult {
        database.focusSessionDao().updateSession(session)
        preferences.setActiveFocusSessionId(null)
        if (grantAttendance) {
            database.attendanceLogDao().insertLog(
                AttendanceLogEntity(
                    courseId = session.courseId,
                    sessionDateEpoch = session.endsAt,
                    status = AttendanceStatus.PRESENT,
                    verifiedByFocusSession = true
                )
            )
        }
        return if (xpBonus != 0) applyXpDelta(xpBonus) else {
            val profile = ensurePlayerProfileExists()
            XpAndRankCalculator.applyXpDelta(profile.totalXp, 0)
        }
    }

    suspend fun logBlockedNotification(
        focusSessionId: Long,
        packageName: String,
        appName: String,
        title: String,
        text: String,
        receivedAt: Long
    ): Long {
        return database.blockedNotificationDao().insertNotification(
            BlockedNotificationEntity(
                focusSessionId = focusSessionId,
                packageName = packageName,
                appName = appName,
                title = title,
                text = text,
                receivedAt = receivedAt
            )
        )
    }

    fun observeBlockedNotificationsForSession(focusSessionId: Long): Flow<List<BlockedNotificationEntity>> =
        database.blockedNotificationDao().observeNotificationsForSession(focusSessionId)

    suspend fun getBlockedNotificationsForSession(focusSessionId: Long): List<BlockedNotificationEntity> =
        database.blockedNotificationDao().getNotificationsForSession(focusSessionId)

    suspend fun recordManualAttendance(
        courseId: String,
        status: AttendanceStatus,
        sessionDateEpoch: Long = System.currentTimeMillis()
    ) {
        database.withTransaction {
            database.attendanceLogDao().insertLog(
                AttendanceLogEntity(
                    courseId = courseId,
                    sessionDateEpoch = sessionDateEpoch,
                    status = status,
                    verifiedByFocusSession = false
                )
            )
            val course = database.courseDao().getCourseById(courseId) ?: return@withTransaction
            if (status == AttendanceStatus.ABSENT) {
                database.courseDao().updateCurrentAbsences(
                    courseId = courseId,
                    absences = course.currentAbsences + 1
                )
            }
        }
    }

    suspend fun adjustCourseAbsences(courseId: String, delta: Int) {
        val course = database.courseDao().getCourseById(courseId) ?: return
        val next = (course.currentAbsences + delta).coerceAtLeast(0)
        database.courseDao().updateCurrentAbsences(courseId, next)
    }

    suspend fun createAssessment(
        courseId: String,
        title: String,
        type: AssessmentType,
        weightPct: Int,
        dueDateEpoch: Long,
        evidenceNote: String = ""
    ): AssessmentEntity {
        val entity = AssessmentEntity(
            id = "asm-${UUID.randomUUID().toString().take(8)}",
            courseId = courseId,
            title = title.trim(),
            type = type,
            weightPct = weightPct.coerceIn(0, 100),
            dueDateEpoch = dueDateEpoch,
            status = AssessmentStatus.PENDING,
            evidenceNote = evidenceNote.trim(),
            score = null
        )
        database.assessmentDao().upsertAssessment(entity)
        return entity
    }

    suspend fun updateAssessmentProgress(
        assessmentId: String,
        newStatus: AssessmentStatus,
        evidenceNote: String,
        score: Double?
    ): XpUpdateResult? {
        val existing = database.assessmentDao().getAssessmentById(assessmentId) ?: return null
        database.assessmentDao().updateAssessmentProgress(
            id = assessmentId,
            status = newStatus,
            evidenceNote = evidenceNote,
            score = score
        )
        val transitionedToSubmitted =
            existing.status != AssessmentStatus.SUBMITTED && newStatus == AssessmentStatus.SUBMITTED
        return if (transitionedToSubmitted) {
            applyXpDelta(XpAndRankCalculator.xpForAssessment(existing.type))
        } else {
            null
        }
    }

    suspend fun deleteAssessment(assessmentId: String) {
        database.assessmentDao().deleteById(assessmentId)
    }
}
