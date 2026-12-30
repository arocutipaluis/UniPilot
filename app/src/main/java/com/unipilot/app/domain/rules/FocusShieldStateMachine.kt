package com.unipilot.app.domain.rules

enum class FocusRaidPhase {
    ACTIVE,
    TACTICAL_PAUSE,
    PHOTO_MODE,
    SHIELD_BREAK,
    COMPLETED,
    ABANDONED
}

data class FocusRaidState(
    val focusSessionId: Long,
    val courseId: String,
    val courseName: String,
    val startedAtEpochMs: Long,
    val endsAtEpochMs: Long,
    val initialShields: Int = FocusShieldStateMachine.INITIAL_SHIELDS,
    val remainingShields: Int = FocusShieldStateMachine.INITIAL_SHIELDS,
    val tacticalPausesUsed: Int = 0,
    val maxTacticalPauses: Int = FocusShieldStateMachine.MAX_TACTICAL_PAUSES,
    val phase: FocusRaidPhase = FocusRaidPhase.ACTIVE,
    val unlockedSinceEpochMs: Long? = null,
    val suspensionEndsAtEpochMs: Long? = null,
    val shieldBreakTriggered: Boolean = false,
    val accumulatedXpDelta: Int = 0,
    val blockedNotificationsCount: Int = 0,
    val lastUpdatedEpochMs: Long = startedAtEpochMs
) {
    val isFinished: Boolean
        get() = phase == FocusRaidPhase.COMPLETED || phase == FocusRaidPhase.ABANDONED

    val isShieldBroken: Boolean
        get() = phase == FocusRaidPhase.SHIELD_BREAK

    val tacticalPausesRemaining: Int
        get() = (maxTacticalPauses - tacticalPausesUsed).coerceAtLeast(0)

    val canUseTacticalPause: Boolean
        get() = phase == FocusRaidPhase.ACTIVE && tacticalPausesRemaining > 0

    val canUsePhotoMode: Boolean
        get() = phase == FocusRaidPhase.ACTIVE || phase == FocusRaidPhase.SHIELD_BREAK

    fun remainingRaidMillis(nowEpochMs: Long = lastUpdatedEpochMs): Long =
        (endsAtEpochMs - nowEpochMs).coerceAtLeast(0L)

    fun remainingSuspensionMillis(nowEpochMs: Long = lastUpdatedEpochMs): Long =
        suspensionEndsAtEpochMs?.let { (it - nowEpochMs).coerceAtLeast(0L) } ?: 0L

    fun continuousUnlockMillis(nowEpochMs: Long = lastUpdatedEpochMs): Long =
        if (phase == FocusRaidPhase.ACTIVE && unlockedSinceEpochMs != null) {
            (nowEpochMs - unlockedSinceEpochMs).coerceAtLeast(0L)
        } else {
            0L
        }
}

sealed interface FocusRaidEvent {
    data class ScreenUnlocked(val atEpochMs: Long) : FocusRaidEvent
    data class ScreenLocked(val atEpochMs: Long) : FocusRaidEvent
    data class Tick(val nowEpochMs: Long) : FocusRaidEvent
    data class RequestTacticalPause(val nowEpochMs: Long) : FocusRaidEvent
    data class RequestPhotoMode(val nowEpochMs: Long) : FocusRaidEvent
    data class EndSuspensionEarly(val nowEpochMs: Long) : FocusRaidEvent
    data class AbandonRaidConfirmed(val heldDurationMs: Long, val nowEpochMs: Long) : FocusRaidEvent
    data class NotificationBlocked(val newTotalBlocked: Int) : FocusRaidEvent
}

sealed interface FocusRaidEffect {
    data class ShieldDamaged(val remainingShields: Int, val xpPenalty: Int) : FocusRaidEffect
    data object TriggerShieldBreak : FocusRaidEffect
    data class TacticalPauseStarted(val endsAtEpochMs: Long, val pausesUsed: Int) : FocusRaidEffect
    data class PhotoModeStarted(val endsAtEpochMs: Long) : FocusRaidEffect
    data class SuspensionEnded(val resumedPhase: FocusRaidPhase) : FocusRaidEffect
    data class CompleteRaid(
        val xpBonus: Int,
        val grantAttendancePresent: Boolean,
        val releasePostClassInbox: Boolean
    ) : FocusRaidEffect

    data class AbandonRaid(
        val xpPenalty: Int,
        val resetDailyStreak: Boolean,
        val releasePostClassInbox: Boolean
    ) : FocusRaidEffect
}

data class FocusTransitionResult(
    val state: FocusRaidState,
    val effects: List<FocusRaidEffect> = emptyList()
)

object FocusShieldStateMachine {
    const val INITIAL_SHIELDS = 3
    const val MAX_TACTICAL_PAUSES = 2
    const val TACTICAL_PAUSE_DURATION_MS = 5 * 60 * 1000L
    const val PHOTO_MODE_DURATION_MS = 3 * 60 * 1000L
    const val UNLOCK_GRACE_THRESHOLD_MS = 15 * 1000L
    const val ABANDON_HOLD_DURATION_MS = 10 * 1000L

    fun createInitialState(
        focusSessionId: Long,
        courseId: String,
        courseName: String,
        startedAtEpochMs: Long,
        endsAtEpochMs: Long
    ): FocusRaidState {
        require(endsAtEpochMs > startedAtEpochMs) { "Focus raid end time must be after start time." }
        return FocusRaidState(
            focusSessionId = focusSessionId,
            courseId = courseId,
            courseName = courseName,
            startedAtEpochMs = startedAtEpochMs,
            endsAtEpochMs = endsAtEpochMs,
            initialShields = INITIAL_SHIELDS,
            remainingShields = INITIAL_SHIELDS,
            tacticalPausesUsed = 0,
            maxTacticalPauses = MAX_TACTICAL_PAUSES,
            phase = FocusRaidPhase.ACTIVE,
            lastUpdatedEpochMs = startedAtEpochMs
        )
    }

    fun reduce(state: FocusRaidState, event: FocusRaidEvent): FocusTransitionResult {
        if (state.isFinished) {
            return FocusTransitionResult(state)
        }

        return when (event) {
            is FocusRaidEvent.NotificationBlocked -> FocusTransitionResult(
                state = state.copy(blockedNotificationsCount = event.newTotalBlocked)
            )

            is FocusRaidEvent.ScreenUnlocked -> handleScreenUnlocked(state, event.atEpochMs)

            is FocusRaidEvent.ScreenLocked -> FocusTransitionResult(
                state = state.copy(
                    unlockedSinceEpochMs = null,
                    lastUpdatedEpochMs = maxOf(state.lastUpdatedEpochMs, event.atEpochMs)
                )
            )

            is FocusRaidEvent.RequestTacticalPause -> handleTacticalPause(state, event.nowEpochMs)

            is FocusRaidEvent.RequestPhotoMode -> handlePhotoMode(state, event.nowEpochMs)

            is FocusRaidEvent.EndSuspensionEarly -> handleEndSuspension(state, event.nowEpochMs)

            is FocusRaidEvent.AbandonRaidConfirmed -> handleAbandonRaid(state, event)

            is FocusRaidEvent.Tick -> handleTick(state, event.nowEpochMs)
        }
    }

    private fun handleScreenUnlocked(
        state: FocusRaidState,
        atEpochMs: Long
    ): FocusTransitionResult {
        if (state.phase != FocusRaidPhase.ACTIVE) {
            return FocusTransitionResult(
                state.copy(lastUpdatedEpochMs = maxOf(state.lastUpdatedEpochMs, atEpochMs))
            )
        }
        val unlockStart = state.unlockedSinceEpochMs ?: atEpochMs
        return FocusTransitionResult(
            state = state.copy(
                unlockedSinceEpochMs = unlockStart,
                lastUpdatedEpochMs = maxOf(state.lastUpdatedEpochMs, atEpochMs)
            )
        )
    }

    private fun handleTacticalPause(
        state: FocusRaidState,
        nowEpochMs: Long
    ): FocusTransitionResult {
        if (!state.canUseTacticalPause) {
            return FocusTransitionResult(state)
        }
        val pauseEndsAt = minOf(nowEpochMs + TACTICAL_PAUSE_DURATION_MS, state.endsAtEpochMs)
        val nextUsed = state.tacticalPausesUsed + 1
        val nextState = state.copy(
            phase = FocusRaidPhase.TACTICAL_PAUSE,
            tacticalPausesUsed = nextUsed,
            unlockedSinceEpochMs = null,
            suspensionEndsAtEpochMs = pauseEndsAt,
            lastUpdatedEpochMs = maxOf(state.lastUpdatedEpochMs, nowEpochMs)
        )
        return FocusTransitionResult(
            state = nextState,
            effects = listOf(FocusRaidEffect.TacticalPauseStarted(pauseEndsAt, nextUsed))
        )
    }

    private fun handlePhotoMode(
        state: FocusRaidState,
        nowEpochMs: Long
    ): FocusTransitionResult {
        if (!state.canUsePhotoMode) {
            return FocusTransitionResult(state)
        }
        val photoEndsAt = minOf(nowEpochMs + PHOTO_MODE_DURATION_MS, state.endsAtEpochMs)
        val nextState = state.copy(
            phase = FocusRaidPhase.PHOTO_MODE,
            unlockedSinceEpochMs = null,
            suspensionEndsAtEpochMs = photoEndsAt,
            lastUpdatedEpochMs = maxOf(state.lastUpdatedEpochMs, nowEpochMs)
        )
        return FocusTransitionResult(
            state = nextState,
            effects = listOf(FocusRaidEffect.PhotoModeStarted(photoEndsAt))
        )
    }

    private fun handleEndSuspension(
        state: FocusRaidState,
        nowEpochMs: Long
    ): FocusTransitionResult {
        if (state.phase != FocusRaidPhase.TACTICAL_PAUSE && state.phase != FocusRaidPhase.PHOTO_MODE) {
            return FocusTransitionResult(state)
        }
        val resumedPhase = if (state.remainingShields <= 0) {
            FocusRaidPhase.SHIELD_BREAK
        } else {
            FocusRaidPhase.ACTIVE
        }
        val effects = mutableListOf<FocusRaidEffect>(FocusRaidEffect.SuspensionEnded(resumedPhase))
        if (resumedPhase == FocusRaidPhase.SHIELD_BREAK) {
            effects += FocusRaidEffect.TriggerShieldBreak
        }
        return FocusTransitionResult(
            state = state.copy(
                phase = resumedPhase,
                suspensionEndsAtEpochMs = null,
                unlockedSinceEpochMs = null,
                lastUpdatedEpochMs = maxOf(state.lastUpdatedEpochMs, nowEpochMs)
            ),
            effects = effects
        )
    }

    private fun handleAbandonRaid(
        state: FocusRaidState,
        event: FocusRaidEvent.AbandonRaidConfirmed
    ): FocusTransitionResult {
        if (event.heldDurationMs < ABANDON_HOLD_DURATION_MS) {
            return FocusTransitionResult(state)
        }
        val penalty = XpAndRankCalculator.ABANDON_RAID_PENALTY_XP
        val nextState = state.copy(
            phase = FocusRaidPhase.ABANDONED,
            unlockedSinceEpochMs = null,
            suspensionEndsAtEpochMs = null,
            accumulatedXpDelta = state.accumulatedXpDelta + penalty,
            lastUpdatedEpochMs = maxOf(state.lastUpdatedEpochMs, event.nowEpochMs)
        )
        return FocusTransitionResult(
            state = nextState,
            effects = listOf(
                FocusRaidEffect.AbandonRaid(
                    xpPenalty = penalty,
                    resetDailyStreak = true,
                    releasePostClassInbox = true
                )
            )
        )
    }

    private fun handleTick(
        state: FocusRaidState,
        nowEpochMs: Long
    ): FocusTransitionResult {
        val currentNow = maxOf(state.lastUpdatedEpochMs, nowEpochMs)

        // 1. Check end of class block (00:00)
        if (currentNow >= state.endsAtEpochMs) {
            val bonusXp = if (state.remainingShields >= 1) {
                XpAndRankCalculator.FOCUS_RAID_SUCCESS_XP
            } else {
                0
            }
            val completedState = state.copy(
                phase = FocusRaidPhase.COMPLETED,
                unlockedSinceEpochMs = null,
                suspensionEndsAtEpochMs = null,
                accumulatedXpDelta = state.accumulatedXpDelta + bonusXp,
                lastUpdatedEpochMs = currentNow
            )
            return FocusTransitionResult(
                state = completedState,
                effects = listOf(
                    FocusRaidEffect.CompleteRaid(
                        xpBonus = bonusXp,
                        grantAttendancePresent = true,
                        releasePostClassInbox = true
                    )
                )
            )
        }

        // 2. Check expiration of Tactical Pause or Photo Mode
        if (state.phase == FocusRaidPhase.TACTICAL_PAUSE || state.phase == FocusRaidPhase.PHOTO_MODE) {
            val suspensionEnd = state.suspensionEndsAtEpochMs
            if (suspensionEnd != null && currentNow >= suspensionEnd) {
                return handleEndSuspension(state, currentNow)
            }
            return FocusTransitionResult(state.copy(lastUpdatedEpochMs = currentNow))
        }

        // 3. Evaluate continuous unlock threshold (> 15s) during ACTIVE shield phase
        if (state.phase == FocusRaidPhase.ACTIVE && state.unlockedSinceEpochMs != null) {
            val unlockedDuration = currentNow - state.unlockedSinceEpochMs
            if (unlockedDuration > UNLOCK_GRACE_THRESHOLD_MS) {
                val nextShields = (state.remainingShields - 1).coerceAtLeast(0)
                val penalty = XpAndRankCalculator.SHIELD_LOST_PENALTY_XP
                val shieldBroken = nextShields == 0
                val effects = mutableListOf<FocusRaidEffect>(
                    FocusRaidEffect.ShieldDamaged(
                        remainingShields = nextShields,
                        xpPenalty = penalty
                    )
                )
                if (shieldBroken) {
                    effects += FocusRaidEffect.TriggerShieldBreak
                }
                val nextState = state.copy(
                    remainingShields = nextShields,
                    phase = if (shieldBroken) FocusRaidPhase.SHIELD_BREAK else FocusRaidPhase.ACTIVE,
                    shieldBreakTriggered = state.shieldBreakTriggered || shieldBroken,
                    unlockedSinceEpochMs = if (shieldBroken) null else currentNow,
                    accumulatedXpDelta = state.accumulatedXpDelta + penalty,
                    lastUpdatedEpochMs = currentNow
                )
                return FocusTransitionResult(state = nextState, effects = effects)
            }
        }

        return FocusTransitionResult(state.copy(lastUpdatedEpochMs = currentNow))
    }
}
