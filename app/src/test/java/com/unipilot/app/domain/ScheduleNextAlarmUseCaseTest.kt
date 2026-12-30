package com.unipilot.app.domain

import com.unipilot.app.domain.usecase.ScheduleNextAlarmUseCase
import com.unipilot.app.domain.usecase.ScheduledSessionSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class ScheduleNextAlarmUseCaseTest {

    private val useCase = ScheduleNextAlarmUseCase()
    private val zone = ZoneId.of("America/Lima")

    private val summer2027Slots = listOf(
        ScheduledSessionSlot("mat-1", dayOfWeek = 1, startTime = "08:30", endTime = "11:30"),
        ScheduledSessionSlot("crt-1", dayOfWeek = 2, startTime = "08:30", endTime = "11:30"),
        ScheduledSessionSlot("ivu-1", dayOfWeek = 3, startTime = "11:45", endTime = "14:45"),
        ScheduledSessionSlot("mat-1", dayOfWeek = 4, startTime = "08:30", endTime = "11:30"),
        ScheduledSessionSlot("alg-1", dayOfWeek = 5, startTime = "08:30", endTime = "11:30")
    )

    @Test
    fun `computes alarm 75 minutes before earliest Monday class`() {
        // Sunday 2027-01-03 at 22:00 -> Monday 2027-01-04 08:30 minus 75 min = 07:15
        val sundayNight = ZonedDateTime.of(2027, 1, 3, 22, 0, 0, 0, zone)
        val alarm = useCase.computeNextMorningAlarm(summer2027Slots, wakeUpLeadMinutes = 75, now = sundayNight)

        assertNotNull(alarm)
        assertEquals("mat-1", alarm!!.courseId)
        assertEquals(1, alarm.classDayOfWeek)
        assertEquals(7, alarm.triggerDateTime.hour)
        assertEquals(15, alarm.triggerDateTime.minute)
    }

    @Test
    fun `skips already passed alarm today and schedules Wednesday 10_30`() {
        // Tuesday 2027-01-05 at 08:00 (after Tuesday 07:15 alarm) -> Wednesday 11:45 - 75m = 10:30
        val tuesdayMorning = ZonedDateTime.of(2027, 1, 5, 8, 0, 0, 0, zone)
        val alarm = useCase.computeNextMorningAlarm(summer2027Slots, wakeUpLeadMinutes = 75, now = tuesdayMorning)

        assertNotNull(alarm)
        assertEquals("ivu-1", alarm!!.courseId)
        assertEquals(3, alarm.classDayOfWeek)
        assertEquals(10, alarm.triggerDateTime.hour)
        assertEquals(30, alarm.triggerDateTime.minute)
    }
}
