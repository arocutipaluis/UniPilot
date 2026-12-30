package com.unipilot.app.domain

import com.unipilot.app.domain.model.AssessmentType
import com.unipilot.app.domain.model.PlayerRank
import com.unipilot.app.domain.rules.XpAndRankCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class XpAndRankCalculatorTest {

    @Test
    fun `rank thresholds follow E through S progression`() {
        assertEquals(PlayerRank.E, XpAndRankCalculator.rankForXp(0))
        assertEquals(PlayerRank.E, XpAndRankCalculator.rankForXp(299))
        assertEquals(PlayerRank.D, XpAndRankCalculator.rankForXp(300))
        assertEquals(PlayerRank.C, XpAndRankCalculator.rankForXp(800))
        assertEquals(PlayerRank.B, XpAndRankCalculator.rankForXp(1600))
        assertEquals(PlayerRank.A, XpAndRankCalculator.rankForXp(2800))
        assertEquals(PlayerRank.S, XpAndRankCalculator.rankForXp(4500))
        assertEquals(PlayerRank.S, XpAndRankCalculator.rankForXp(12000))
    }

    @Test
    fun `applyXpDelta clamps floor at zero and detects rank up`() {
        val clamped = XpAndRankCalculator.applyXpDelta(currentXp = 50, delta = -150)
        assertEquals(0, clamped.newTotalXp)
        assertEquals(PlayerRank.E, clamped.newRank)
        assertFalse(clamped.rankedUp)

        val promoted = XpAndRankCalculator.applyXpDelta(currentXp = 250, delta = 100)
        assertEquals(350, promoted.newTotalXp)
        assertEquals(PlayerRank.D, promoted.newRank)
        assertTrue(promoted.rankedUp)
    }

    @Test
    fun `assessment rewards match Side Quest and Boss Fight specification`() {
        assertEquals(80, XpAndRankCalculator.xpForAssessment(AssessmentType.DELIVERABLE))
        assertEquals(150, XpAndRankCalculator.xpForAssessment(AssessmentType.EXAM))
    }
}
