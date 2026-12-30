package com.unipilot.app.domain

import com.unipilot.app.domain.model.HpStatus
import com.unipilot.app.domain.rules.AttendanceHpEvaluator
import org.junit.Assert.assertEquals
import org.junit.Test

class AttendanceHpEvaluatorTest {

    @Test
    fun `hp formula classifies green yellow and red accurately`() {
        // 4 allowed, 0 absences -> 100% HEALTHY
        val full = AttendanceHpEvaluator.evaluateCourseHp("mat-1", maxAbsencesAllowed = 4, currentAbsences = 0)
        assertEquals(1.0f, full.hpFraction, 0.001f)
        assertEquals(100, full.hpPercent)
        assertEquals(HpStatus.HEALTHY, full.status)

        // 4 allowed, 1 absence -> 75% HEALTHY (> 50%)
        val threeQuarters = AttendanceHpEvaluator.evaluateCourseHp("mat-1", 4, 1)
        assertEquals(0.75f, threeQuarters.hpFraction, 0.001f)
        assertEquals(HpStatus.HEALTHY, threeQuarters.status)

        // 4 allowed, 2 absences -> 50% WARNING (25% - 50%)
        val half = AttendanceHpEvaluator.evaluateCourseHp("mat-1", 4, 2)
        assertEquals(0.50f, half.hpFraction, 0.001f)
        assertEquals(HpStatus.WARNING, half.status)

        // 4 allowed, 3 absences -> 25% WARNING (25% - 50%)
        val quarter = AttendanceHpEvaluator.evaluateCourseHp("mat-1", 4, 3)
        assertEquals(0.25f, quarter.hpFraction, 0.001f)
        assertEquals(HpStatus.WARNING, quarter.status)

        // 4 allowed, 4 absences -> 0% CRITICAL (< 25%)
        val critical = AttendanceHpEvaluator.evaluateCourseHp("mat-1", 4, 4)
        assertEquals(0.0f, critical.hpFraction, 0.001f)
        assertEquals(HpStatus.CRITICAL, critical.status)
    }

    @Test
    fun `async course with zero max absences returns unlimited without division by zero`() {
        val asyncReport = AttendanceHpEvaluator.evaluateCourseHp("crt-1", maxAbsencesAllowed = 0, currentAbsences = 0)
        assertEquals(1.0f, asyncReport.hpFraction, 0.001f)
        assertEquals(100, asyncReport.hpPercent)
        assertEquals(HpStatus.UNLIMITED, asyncReport.status)
    }
}
