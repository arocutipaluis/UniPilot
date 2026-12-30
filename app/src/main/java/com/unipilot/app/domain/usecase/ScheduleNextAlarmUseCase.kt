package com.unipilot.app.domain.usecase

import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

data class ScheduledSessionSlot(
    val courseId: String,
    val dayOfWeek: Int,
    val startTime: String,
    val endTime: String
)

data class ScheduledAlarmTarget(
    val courseId: String,
    val classDayOfWeek: Int,
    val classStartTime: String,
    val triggerDateTime: ZonedDateTime,
    val triggerEpochMillis: Long
)

data class UpcomingClassBlock(
    val courseId: String,
    val dayOfWeek: Int,
    val startTime: String,
    val endTime: String,
    val startDateTime: ZonedDateTime,
    val endDateTime: ZonedDateTime,
    val isInProgress: Boolean
)

class ScheduleNextAlarmUseCase {

    fun computeNextMorningAlarm(
        sessions: List<ScheduledSessionSlot>,
        wakeUpLeadMinutes: Int,
        now: ZonedDateTime = ZonedDateTime.now()
    ): ScheduledAlarmTarget? {
        if (sessions.isEmpty()) return null
        val safeLead = wakeUpLeadMinutes.coerceIn(1, 240).toLong()

        // Group sessions by day of week and select ONLY the earliest class of each day
        val earliestPerDay = sessions
            .filter { it.dayOfWeek in 1..7 }
            .groupBy { it.dayOfWeek }
            .mapValues { (_, daySessions) ->
                daySessions.minByOrNull { parseLocalTime(it.startTime) }
            }

        val candidates = mutableListOf<ScheduledAlarmTarget>()
        for (dayOffset in 0L..7L) {
            val targetDate = now.toLocalDate().plusDays(dayOffset)
            val isoDay = targetDate.dayOfWeek.value // 1=Monday .. 7=Sunday
            val firstClass = earliestPerDay[isoDay] ?: continue
            val classStart = parseLocalTime(firstClass.startTime)
            val classStartZdt = ZonedDateTime.of(targetDate, classStart, now.zone)
            val alarmTrigger = classStartZdt.minusMinutes(safeLead)

            if (alarmTrigger.isAfter(now)) {
                candidates += ScheduledAlarmTarget(
                    courseId = firstClass.courseId,
                    classDayOfWeek = firstClass.dayOfWeek,
                    classStartTime = firstClass.startTime,
                    triggerDateTime = alarmTrigger,
                    triggerEpochMillis = alarmTrigger.toInstant().toEpochMilli()
                )
            }
        }

        return candidates.minByOrNull { it.triggerEpochMillis }
    }

    fun findCurrentOrNextClassBlock(
        sessions: List<ScheduledSessionSlot>,
        now: ZonedDateTime = ZonedDateTime.now()
    ): UpcomingClassBlock? {
        if (sessions.isEmpty()) return null
        val candidates = mutableListOf<UpcomingClassBlock>()

        for (dayOffset in 0L..7L) {
            val targetDate = now.toLocalDate().plusDays(dayOffset)
            val isoDay = targetDate.dayOfWeek.value
            val daySessions = sessions.filter { it.dayOfWeek == isoDay }
            for (slot in daySessions) {
                val startZdt = ZonedDateTime.of(targetDate, parseLocalTime(slot.startTime), now.zone)
                val endZdt = ZonedDateTime.of(targetDate, parseLocalTime(slot.endTime), now.zone)
                if (endZdt.isAfter(now)) {
                    val inProgress = !now.isBefore(startZdt) && now.isBefore(endZdt)
                    candidates += UpcomingClassBlock(
                        courseId = slot.courseId,
                        dayOfWeek = slot.dayOfWeek,
                        startTime = slot.startTime,
                        endTime = slot.endTime,
                        startDateTime = startZdt,
                        endDateTime = endZdt,
                        isInProgress = inProgress
                    )
                }
            }
        }

        return candidates.minWithOrNull(
            compareByDescending<UpcomingClassBlock> { it.isInProgress }
                .thenBy { it.startDateTime.toInstant().toEpochMilli() }
        )
    }

    companion object {
        private val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

        fun parseLocalTime(timeText: String): LocalTime = LocalTime.parse(timeText, TIME_FORMATTER)

        fun dayOfWeekShortLabel(isoDay: Int): String = when (DayOfWeek.of(isoDay.coerceIn(1, 7))) {
            DayOfWeek.MONDAY -> "Lun"
            DayOfWeek.TUESDAY -> "Mar"
            DayOfWeek.WEDNESDAY -> "Mié"
            DayOfWeek.THURSDAY -> "Jue"
            DayOfWeek.FRIDAY -> "Vie"
            DayOfWeek.SATURDAY -> "Sáb"
            DayOfWeek.SUNDAY -> "Dom"
        }
    }
}
