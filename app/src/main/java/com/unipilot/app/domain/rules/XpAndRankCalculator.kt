package com.unipilot.app.domain.rules

import com.unipilot.app.domain.model.AssessmentType
import com.unipilot.app.domain.model.PlayerRank

data class XpUpdateResult(
    val previousXp: Int,
    val newTotalXp: Int,
    val appliedDelta: Int,
    val previousRank: PlayerRank,
    val newRank: PlayerRank,
    val rankedUp: Boolean
)

object XpAndRankCalculator {
    const val MORNING_ROUTINE_BONUS_XP = 50
    const val FOCUS_RAID_SUCCESS_XP = 100
    const val SHIELD_LOST_PENALTY_XP = -15
    const val ABANDON_RAID_PENALTY_XP = -150
    const val SIDE_QUEST_XP = 80
    const val BOSS_FIGHT_XP = 150

    fun xpForAssessment(type: AssessmentType): Int = when (type) {
        AssessmentType.DELIVERABLE -> SIDE_QUEST_XP
        AssessmentType.EXAM -> BOSS_FIGHT_XP
    }

    fun rankForXp(totalXp: Int): PlayerRank {
        val safeXp = totalXp.coerceAtLeast(0)
        return PlayerRank.entries.lastOrNull { safeXp >= it.minXp } ?: PlayerRank.E
    }

    fun applyXpDelta(currentXp: Int, delta: Int): XpUpdateResult {
        val safeCurrent = currentXp.coerceAtLeast(0)
        val newXp = (safeCurrent + delta).coerceAtLeast(0)
        val prevRank = rankForXp(safeCurrent)
        val nextRank = rankForXp(newXp)
        return XpUpdateResult(
            previousXp = safeCurrent,
            newTotalXp = newXp,
            appliedDelta = newXp - safeCurrent,
            previousRank = prevRank,
            newRank = nextRank,
            rankedUp = nextRank.ordinal > prevRank.ordinal
        )
    }

    fun progressToNextRank(totalXp: Int): Float {
        val safeXp = totalXp.coerceAtLeast(0)
        val current = rankForXp(safeXp)
        val next = current.nextRank() ?: return 1f
        val span = (next.minXp - current.minXp).coerceAtLeast(1)
        return ((safeXp - current.minXp).toFloat() / span.toFloat()).coerceIn(0f, 1f)
    }

    fun xpRemainingForNextRank(totalXp: Int): Int {
        val safeXp = totalXp.coerceAtLeast(0)
        val next = rankForXp(safeXp).nextRank() ?: return 0
        return (next.minXp - safeXp).coerceAtLeast(0)
    }
}
