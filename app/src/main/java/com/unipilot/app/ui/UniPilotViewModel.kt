package com.unipilot.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.unipilot.app.AppContainer
import com.unipilot.app.data.local.entity.AssessmentEntity
import com.unipilot.app.data.local.entity.AttendanceLogEntity
import com.unipilot.app.data.local.entity.BlockedNotificationEntity
import com.unipilot.app.data.local.entity.CourseWithSessions
import com.unipilot.app.data.local.entity.FocusSessionEntity
import com.unipilot.app.data.local.entity.PlayerProfileEntity
import com.unipilot.app.data.preferences.UserPreferencesSnapshot
import com.unipilot.app.domain.model.AssessmentStatus
import com.unipilot.app.domain.model.AssessmentType
import com.unipilot.app.domain.model.AttendanceStatus
import com.unipilot.app.domain.rules.FocusRaidState
import com.unipilot.app.domain.usecase.MissionItem
import com.unipilot.app.domain.usecase.ScheduledAlarmTarget
import com.unipilot.app.domain.usecase.ScheduledSessionSlot
import com.unipilot.app.domain.usecase.UpcomingClassBlock
import com.unipilot.app.service.alarm.MorningAlarmScheduleResult
import com.unipilot.app.service.focus.FocusSessionStateHolder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class UniPilotUiState(
    val isLoading: Boolean = true,
    val preferences: UserPreferencesSnapshot = UserPreferencesSnapshot(),
    val profile: PlayerProfileEntity = PlayerProfileEntity(),
    val coursesWithSessions: List<CourseWithSessions> = emptyList(),
    val sortedMissions: List<MissionItem> = emptyList(),
    val attendanceLogs: List<AttendanceLogEntity> = emptyList(),
    val focusSessions: List<FocusSessionEntity> = emptyList(),
    val recentBlockedNotifications: List<BlockedNotificationEntity> = emptyList(),
    val activeRaid: FocusRaidState? = null,
    val postClassInboxReleased: Boolean = false,
    val notificationListenerConnected: Boolean = false,
    val nextMorningAlarm: ScheduledAlarmTarget? = null,
    val currentOrNextClass: UpcomingClassBlock? = null
)

class UniPilotViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val repository = container.repository
    private val scheduleUseCase = container.scheduleNextAlarmUseCase
    private val sortMissionsUseCase = container.sortMissionsUseCase

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val coreDataFlow = combine(
        repository.preferencesFlow,
        repository.playerProfileFlow,
        repository.coursesWithSessionsFlow,
        repository.assessmentsFlow,
        repository.attendanceLogsFlow
    ) { prefs, profile, courses, assessments, attendance ->
        CoreDataBundle(prefs, profile ?: PlayerProfileEntity(), courses, assessments, attendance)
    }

    private val telemetryFlow = combine(
        repository.focusSessionsFlow,
        repository.recentBlockedNotificationsFlow,
        FocusSessionStateHolder.activeRaidState,
        FocusSessionStateHolder.postClassInboxReleased,
        FocusSessionStateHolder.notificationListenerConnected
    ) { sessions, blocked, activeRaid, inboxReleased, listenerConnected ->
        TelemetryBundle(sessions, blocked, activeRaid, inboxReleased, listenerConnected)
    }

    val uiState: StateFlow<UniPilotUiState> = combine(coreDataFlow, telemetryFlow) { core, telemetry ->
        val slots = core.courses.flatMap { cws ->
            cws.sessions.map { s ->
                ScheduledSessionSlot(
                    courseId = s.courseId,
                    dayOfWeek = s.dayOfWeek,
                    startTime = s.startTime,
                    endTime = s.endTime
                )
            }
        }
        val nextAlarm = if (core.prefs.morningAlarmEnabled) {
            scheduleUseCase.computeNextMorningAlarm(
                sessions = slots,
                wakeUpLeadMinutes = core.prefs.wakeUpLeadMinutes
            )
        } else {
            null
        }
        val upcomingClass = scheduleUseCase.findCurrentOrNextClassBlock(slots)

        val sortedMissions = sortMissionsUseCase.sortMissions(
            core.assessments.map { entity ->
                MissionItem(
                    id = entity.id,
                    courseId = entity.courseId,
                    title = entity.title,
                    type = entity.type,
                    weightPct = entity.weightPct,
                    dueDateEpoch = entity.dueDateEpoch,
                    status = entity.status,
                    evidenceNote = entity.evidenceNote,
                    score = entity.score
                )
            }
        )

        UniPilotUiState(
            isLoading = false,
            preferences = core.prefs,
            profile = core.profile,
            coursesWithSessions = core.courses,
            sortedMissions = sortedMissions,
            attendanceLogs = core.attendance,
            focusSessions = telemetry.sessions,
            recentBlockedNotifications = telemetry.blocked,
            activeRaid = telemetry.activeRaid,
            postClassInboxReleased = telemetry.inboxReleased,
            notificationListenerConnected = telemetry.listenerConnected,
            nextMorningAlarm = nextAlarm,
            currentOrNextClass = upcomingClass
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = UniPilotUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensurePlayerProfileExists()
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun completeOnboarding(
        supervisorPin: String,
        blacklistedPackages: Set<String>,
        wakeUpLeadMinutes: Int,
        onCompleted: () -> Unit
    ) {
        viewModelScope.launch {
            repository.saveSupervisorPin(supervisorPin)
            repository.preferences.setBlacklistedPackages(blacklistedPackages)
            val imported = repository.importDemoSchedule()
            repository.updateWakeUpLeadMinutes(wakeUpLeadMinutes)
            repository.preferences.setOnboardingCompleted(true)

            val alarmResult = container.morningAlarmScheduler.rescheduleNextMorningAlarm()
            _statusMessage.value = when (alarmResult) {
                is MorningAlarmScheduleResult.Scheduled ->
                    "Horario ${imported.term} cargado (${imported.coursesImported} cursos) y alarma programada."

                MorningAlarmScheduleResult.ExactAlarmPermissionRequired ->
                    "Horario cargado (${imported.coursesImported} cursos). Habilita 'Alarmas exactas' en la Guía de Permisos."

                else -> "Horario ${imported.term} cargado (${imported.coursesImported} cursos)."
            }
            onCompleted()
        }
    }

    fun reimportDemoSchedule() {
        viewModelScope.launch {
            val result = repository.importDemoSchedule()
            container.morningAlarmScheduler.rescheduleNextMorningAlarm()
            _statusMessage.value =
                "Importado ${result.term}: ${result.coursesImported} cursos y ${result.classSessionsImported} sesiones."
        }
    }

    fun updateWakeUpLeadMinutes(minutes: Int) {
        viewModelScope.launch {
            repository.updateWakeUpLeadMinutes(minutes)
            val alarmResult = container.morningAlarmScheduler.rescheduleNextMorningAlarm()
            _statusMessage.value = if (alarmResult is MorningAlarmScheduleResult.ExactAlarmPermissionRequired) {
                "Anticipación actualizada a $minutes min. Habilita permiso de alarmas exactas."
            } else {
                "Anticipación matutina actualizada a $minutes min."
            }
        }
    }

    fun toggleMorningAlarm(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferences.setMorningAlarmEnabled(enabled)
            if (enabled) {
                val res = container.morningAlarmScheduler.rescheduleNextMorningAlarm()
                _statusMessage.value = when (res) {
                    is MorningAlarmScheduleResult.Scheduled -> "Alarma matutina activada."
                    MorningAlarmScheduleResult.ExactAlarmPermissionRequired ->
                        "Activa 'Alarmas exactas' en Guía de Permisos para programar la alarma."

                    else -> "Alarma matutina habilitada."
                }
            } else {
                container.morningAlarmScheduler.cancelMorningAlarm()
                _statusMessage.value = "Alarma matutina pausada."
            }
        }
    }

    fun scheduleDemoMorningAlarm() {
        val ok = container.morningAlarmScheduler.scheduleDemoAlarmInSeconds(5)
        _statusMessage.value = if (ok) {
            "Alarma de prueba programada en 5 segundos. Bloquea la pantalla si deseas probar FullScreenIntent."
        } else {
            "Habilita el permiso de Alarmas Exactas en Guía de Permisos."
        }
    }

    fun toggleBlacklistedPackage(packageName: String) {
        viewModelScope.launch {
            repository.preferences.toggleBlacklistedPackage(packageName)
        }
    }

    fun addCustomBlacklistedPackage(packageName: String) {
        val clean = packageName.trim()
        if (clean.isBlank() || !clean.contains(".")) {
            _statusMessage.value = "Ingresa un packageName válido (ej. com.reddit.frontpage)."
            return
        }
        viewModelScope.launch {
            val current = repository.preferences.getSnapshot().blacklistedPackages
            repository.preferences.setBlacklistedPackages(current + clean)
            _statusMessage.value = "App agregada al filtro: $clean"
        }
    }

    suspend fun changeSupervisorPin(currentPin: String, newPin: String): Boolean {
        val valid = repository.verifySupervisorPin(currentPin)
        if (!valid) return false
        repository.saveSupervisorPin(newPin)
        _statusMessage.value = "PIN de supervisor actualizado con SHA-256."
        return true
    }

    fun recordManualAttendance(courseId: String, status: AttendanceStatus) {
        viewModelScope.launch {
            repository.recordManualAttendance(courseId, status)
            _statusMessage.value = "Asistencia registrada: ${status.label}"
        }
    }

    fun adjustAbsences(courseId: String, delta: Int) {
        viewModelScope.launch {
            repository.adjustCourseAbsences(courseId, delta)
        }
    }

    fun createMission(
        courseId: String,
        title: String,
        type: AssessmentType,
        weightPct: Int,
        dueDateEpoch: Long,
        evidenceNote: String
    ) {
        if (title.isBlank()) {
            _statusMessage.value = "Ingresa un título para la misión."
            return
        }
        viewModelScope.launch {
            val entity = repository.createAssessment(
                courseId = courseId,
                title = title,
                type = type,
                weightPct = weightPct,
                dueDateEpoch = dueDateEpoch,
                evidenceNote = evidenceNote
            )
            container.assessmentReminderScheduler.scheduleRemindersForAssessment(entity)
            _statusMessage.value =
                "${type.label} creada con alertas 48h/24h (+${type.xpReward} XP al entregar)."
        }
    }

    fun updateMissionStatus(
        assessmentId: String,
        newStatus: AssessmentStatus,
        evidenceNote: String,
        score: Double?
    ) {
        viewModelScope.launch {
            val xpResult = repository.updateAssessmentProgress(
                assessmentId = assessmentId,
                newStatus = newStatus,
                evidenceNote = evidenceNote,
                score = score
            )
            if (newStatus == AssessmentStatus.SUBMITTED) {
                container.assessmentReminderScheduler.cancelRemindersForAssessment(assessmentId)
            }
            if (xpResult != null && xpResult.appliedDelta > 0) {
                val rankMsg = if (xpResult.rankedUp) " • ¡SUBISTE A RANGO ${xpResult.newRank.name}!" else ""
                _statusMessage.value = "Misión entregada: +${xpResult.appliedDelta} XP$rankMsg"
            } else {
                _statusMessage.value = "Estado actualizado a ${newStatus.label}."
            }
        }
    }

    fun deleteMission(assessmentId: String) {
        viewModelScope.launch {
            container.assessmentReminderScheduler.cancelRemindersForAssessment(assessmentId)
            repository.deleteAssessment(assessmentId)
            _statusMessage.value = "Misión eliminada."
        }
    }

    fun markPostClassInboxViewed() {
        FocusSessionStateHolder.clearPostClassInboxBadge()
    }

    private data class CoreDataBundle(
        val prefs: UserPreferencesSnapshot,
        val profile: PlayerProfileEntity,
        val courses: List<CourseWithSessions>,
        val assessments: List<AssessmentEntity>,
        val attendance: List<AttendanceLogEntity>
    )

    private data class TelemetryBundle(
        val sessions: List<FocusSessionEntity>,
        val blocked: List<BlockedNotificationEntity>,
        val activeRaid: FocusRaidState?,
        val inboxReleased: Boolean,
        val listenerConnected: Boolean
    )

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return UniPilotViewModel(container) as T
        }
    }
}
