package com.unipilot.app.domain

import com.unipilot.app.domain.rules.FocusRaidEffect
import com.unipilot.app.domain.rules.FocusRaidEvent
import com.unipilot.app.domain.rules.FocusRaidPhase
import com.unipilot.app.domain.rules.FocusShieldStateMachine
import com.unipilot.app.domain.rules.XpAndRankCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusShieldStateMachineTest {

    @Test
    fun `unlock over 15s drains shields one by one and triggers shield break at zero`() {
        val start = 1_000_000L
        val end = start + 60 * 60 * 1000L
        var state = FocusShieldStateMachine.createInitialState(1L, "mat-1", "Matemática I", start, end)

        state = FocusShieldStateMachine.reduce(state, FocusRaidEvent.ScreenUnlocked(start + 1_000L)).state

        // 15 seconds exact is still within grace
        val at15s = FocusShieldStateMachine.reduce(state, FocusRaidEvent.Tick(start + 16_000L))
        assertEquals(3, at15s.state.remainingShields)
        assertTrue(at15s.effects.isEmpty())

        // 16 seconds -> shield 1 lost (-15 XP)
        val loss1 = FocusShieldStateMachine.reduce(at15s.state, FocusRaidEvent.Tick(start + 17_000L))
        assertEquals(2, loss1.state.remainingShields)
        assertEquals(FocusRaidPhase.ACTIVE, loss1.state.phase)
        assertTrue(loss1.effects.any { it is FocusRaidEffect.ShieldDamaged && it.xpPenalty == -15 })

        // Another 16 seconds unlocked -> shield 2 lost
        val loss2 = FocusShieldStateMachine.reduce(loss1.state, FocusRaidEvent.Tick(start + 33_000L))
        assertEquals(1, loss2.state.remainingShields)
        assertEquals(FocusRaidPhase.ACTIVE, loss2.state.phase)

        // Another 16 seconds unlocked -> shield 3 lost -> SHIELD_BREAK
        val loss3 = FocusShieldStateMachine.reduce(loss2.state, FocusRaidEvent.Tick(start + 49_000L))
        assertEquals(0, loss3.state.remainingShields)
        assertEquals(FocusRaidPhase.SHIELD_BREAK, loss3.state.phase)
        assertTrue(loss3.state.shieldBreakTriggered)
        assertTrue(loss3.effects.any { it is FocusRaidEffect.TriggerShieldBreak })
    }

    @Test
    fun `tactical pauses allow max 2 of 5 minutes and freeze penalties`() {
        val start = 1_000_000L
        val end = start + 60 * 60 * 1000L
        var state = FocusShieldStateMachine.createInitialState(1L, "alg-1", "Principios de Algoritmos", start, end)

        // Pause 1
        val pause1 = FocusShieldStateMachine.reduce(state, FocusRaidEvent.RequestTacticalPause(start + 5_000L))
        assertEquals(FocusRaidPhase.TACTICAL_PAUSE, pause1.state.phase)
        assertEquals(1, pause1.state.tacticalPausesUsed)

        // Unlocking during pause must not drain shields
        val unlockedInPause = FocusShieldStateMachine.reduce(pause1.state, FocusRaidEvent.ScreenUnlocked(start + 10_000L)).state
        val tickInPause = FocusShieldStateMachine.reduce(unlockedInPause, FocusRaidEvent.Tick(start + 120_000L))
        assertEquals(3, tickInPause.state.remainingShields)

        // Expire pause 1 after 5 minutes
        val resumed1 = FocusShieldStateMachine.reduce(tickInPause.state, FocusRaidEvent.Tick(start + 5_000L + 300_000L))
        assertEquals(FocusRaidPhase.ACTIVE, resumed1.state.phase)

        // Pause 2
        val pause2 = FocusShieldStateMachine.reduce(resumed1.state, FocusRaidEvent.RequestTacticalPause(start + 310_000L))
        assertEquals(2, pause2.state.tacticalPausesUsed)
        val resumed2 = FocusShieldStateMachine.reduce(pause2.state, FocusRaidEvent.EndSuspensionEarly(start + 320_000L)).state
        assertFalse(resumed2.canUseTacticalPause)

        // Pause 3 must be ignored
        val pause3 = FocusShieldStateMachine.reduce(resumed2, FocusRaidEvent.RequestTacticalPause(start + 330_000L))
        assertEquals(FocusRaidPhase.ACTIVE, pause3.state.phase)
        assertEquals(2, pause3.state.tacticalPausesUsed)
    }

    @Test
    fun `photo mode during shield break resumes shield break after 3 minutes`() {
        val start = 1_000_000L
        val end = start + 60 * 60 * 1000L
        val broken = FocusShieldStateMachine.createInitialState(1L, "ivu-1", "IVU", start, end)
            .copy(remainingShields = 0, phase = FocusRaidPhase.SHIELD_BREAK, shieldBreakTriggered = true)

        val photo = FocusShieldStateMachine.reduce(broken, FocusRaidEvent.RequestPhotoMode(start + 10_000L))
        assertEquals(FocusRaidPhase.PHOTO_MODE, photo.state.phase)

        val after3Min = FocusShieldStateMachine.reduce(photo.state, FocusRaidEvent.Tick(start + 10_000L + 180_000L))
        assertEquals(FocusRaidPhase.SHIELD_BREAK, after3Min.state.phase)
        assertTrue(after3Min.effects.any { it is FocusRaidEffect.TriggerShieldBreak })
    }

    @Test
    fun `abandon raid requires 10 continuous seconds and completion awards 100 xp when shield intact`() {
        val start = 1_000_000L
        val end = start + 60_000L
        val initial = FocusShieldStateMachine.createInitialState(1L, "mat-1", "Matemática I", start, end)

        // Short hold rejected
        val shortHold = FocusShieldStateMachine.reduce(
            initial,
            FocusRaidEvent.AbandonRaidConfirmed(heldDurationMs = 9_500L, nowEpochMs = start + 10_000L)
        )
        assertEquals(FocusRaidPhase.ACTIVE, shortHold.state.phase)

        // 10s hold accepted
        val abandoned = FocusShieldStateMachine.reduce(
            initial,
            FocusRaidEvent.AbandonRaidConfirmed(heldDurationMs = 10_000L, nowEpochMs = start + 20_000L)
        )
        assertEquals(FocusRaidPhase.ABANDONED, abandoned.state.phase)
        val abandonEffect = abandoned.effects.filterIsInstance<FocusRaidEffect.AbandonRaid>().single()
        assertEquals(XpAndRankCalculator.ABANDON_RAID_PENALTY_XP, abandonEffect.xpPenalty)
        assertTrue(abandonEffect.resetDailyStreak)

        // Completion with intact shields awards +100 XP & attendance PRESENT
        val completed = FocusShieldStateMachine.reduce(initial, FocusRaidEvent.Tick(end))
        assertEquals(FocusRaidPhase.COMPLETED, completed.state.phase)
        val completeEffect = completed.effects.filterIsInstance<FocusRaidEffect.CompleteRaid>().single()
        assertEquals(100, completeEffect.xpBonus)
        assertTrue(completeEffect.grantAttendancePresent)
        assertTrue(completeEffect.releasePostClassInbox)
    }
}
