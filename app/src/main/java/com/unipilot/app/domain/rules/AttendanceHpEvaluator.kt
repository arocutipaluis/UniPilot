package com.unipilot.app.domain.rules

import com.unipilot.app.domain.model.CourseHpReport
import com.unipilot.app.domain.model.HpStatus
import kotlin.math.roundToInt

object AttendanceHpEvaluator {

    /**
     * Evaluates course attendance HP strictly following:
     * HP = (maxAbsencesAllowed - currentAbsences) / maxAbsencesAllowed
     *
     * Color bands:
     * - HEALTHY (Green): HP > 50%
     * - WARNING (Yellow): 25% <= HP <= 50%
     * - CRITICAL (Red): HP < 25%
     * - UNLIMITED: Asynchronous courses with maxAbsencesAllowed <= 0
     */
    fun evaluateCourseHp(
        courseId: String,
        maxAbsencesAllowed: Int,
        currentAbsences: Int
    ): CourseHpReport {
        if (maxAbsencesAllowed <= 0) {
            return CourseHpReport(
                courseId = courseId,
                hpFraction = 1f,
                hpPercent = 100,
                remainingAbsences = 0,
                status = HpStatus.UNLIMITED
            )
        }

        val safeCurrent = currentAbsences.coerceAtLeast(0)
        val remaining = (maxAbsencesAllowed - safeCurrent).coerceAtLeast(0)
        val fraction = (remaining.toFloat() / maxAbsencesAllowed.toFloat()).coerceIn(0f, 1f)
        val status = when {
            fraction > 0.50f -> HpStatus.HEALTHY
            fraction >= 0.25f -> HpStatus.WARNING
            else -> HpStatus.CRITICAL
        }

        return CourseHpReport(
            courseId = courseId,
            hpFraction = fraction,
            hpPercent = (fraction * 100f).roundToInt(),
            remainingAbsences = remaining,
            status = status
        )
    }

    fun evaluateOverallAttendancePercent(presentCount: Int, totalCount: Int): Float {
        if (totalCount <= 0) return 100f
        return ((presentCount.coerceAtLeast(0).toFloat() / totalCount.toFloat()) * 100f)
            .coerceIn(0f, 100f)
    }
}
