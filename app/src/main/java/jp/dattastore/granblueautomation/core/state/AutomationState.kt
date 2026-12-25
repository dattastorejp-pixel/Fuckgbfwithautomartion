package jp.dattastore.granblueautomation.core.state

enum class AutomationPhase {
    IDLE,
    INITIALIZING,
    NAVIGATING,
    PREPARING,
    COMBAT,
    RESULTS,
    RECOVERING,
    PAUSED,
    STOPPED,
    FAILED,
}

data class AutomationState(
    val phase: AutomationPhase = AutomationPhase.IDLE,
    val pausedFrom: AutomationPhase? = null,
    val recoveryReturnTo: AutomationPhase? = null,
)

sealed interface AutomationEvent {
    data object Start : AutomationEvent
    data object Initialized : AutomationEvent
    data object NavigationComplete : AutomationEvent
    data object CombatStarted : AutomationEvent
    data object CombatFinished : AutomationEvent
    data object ResultsCollected : AutomationEvent
    data object GoalReached : AutomationEvent
    data object RecoveryRequired : AutomationEvent
    data object RecoverySucceeded : AutomationEvent
    data object Pause : AutomationEvent
    data object Resume : AutomationEvent
    data object Stop : AutomationEvent
    data object Fail : AutomationEvent
}

/**
 * Pure lifecycle reducer. A null result means the event is invalid for the current state.
 * This keeps state transitions testable without Android services or game access.
 */
fun reduceAutomationState(
    state: AutomationState,
    event: AutomationEvent,
): AutomationState? {
    val phase = state.phase

    return when (event) {
        AutomationEvent.Start -> {
            if (phase == AutomationPhase.IDLE || phase == AutomationPhase.STOPPED) {
                AutomationState(phase = AutomationPhase.INITIALIZING)
            } else {
                null
            }
        }

        AutomationEvent.Initialized ->
            if (phase == AutomationPhase.INITIALIZING) AutomationState(AutomationPhase.NAVIGATING) else null

        AutomationEvent.NavigationComplete ->
            if (phase == AutomationPhase.NAVIGATING) AutomationState(AutomationPhase.PREPARING) else null

        AutomationEvent.CombatStarted ->
            if (phase == AutomationPhase.PREPARING) AutomationState(AutomationPhase.COMBAT) else null

        AutomationEvent.CombatFinished ->
            if (phase == AutomationPhase.COMBAT) AutomationState(AutomationPhase.RESULTS) else null

        AutomationEvent.ResultsCollected ->
            if (phase == AutomationPhase.RESULTS) AutomationState(AutomationPhase.NAVIGATING) else null

        AutomationEvent.GoalReached ->
            if (phase == AutomationPhase.RESULTS) AutomationState(AutomationPhase.IDLE) else null

        AutomationEvent.RecoveryRequired ->
            if (phase in setOf(
                    AutomationPhase.INITIALIZING,
                    AutomationPhase.NAVIGATING,
                    AutomationPhase.PREPARING,
                    AutomationPhase.COMBAT,
                    AutomationPhase.RESULTS,
                )
            ) {
                AutomationState(
                    phase = AutomationPhase.RECOVERING,
                    recoveryReturnTo = phase,
                )
            } else {
                null
            }

        AutomationEvent.RecoverySucceeded -> {
            val returnTo = state.recoveryReturnTo
            if (phase == AutomationPhase.RECOVERING && returnTo != null) {
                AutomationState(phase = returnTo)
            } else {
                null
            }
        }

        AutomationEvent.Pause ->
            if (phase in setOf(
                    AutomationPhase.INITIALIZING,
                    AutomationPhase.NAVIGATING,
                    AutomationPhase.PREPARING,
                    AutomationPhase.COMBAT,
                    AutomationPhase.RESULTS,
                    AutomationPhase.RECOVERING,
                )
            ) {
                AutomationState(
                    phase = AutomationPhase.PAUSED,
                    pausedFrom = phase,
                    recoveryReturnTo = state.recoveryReturnTo,
                )
            } else {
                null
            }

        AutomationEvent.Resume -> {
            val returnTo = state.pausedFrom
            if (phase == AutomationPhase.PAUSED && returnTo != null) {
                AutomationState(
                    phase = returnTo,
                    recoveryReturnTo = state.recoveryReturnTo,
                )
            } else {
                null
            }
        }

        AutomationEvent.Stop ->
            if (phase != AutomationPhase.IDLE && phase != AutomationPhase.STOPPED) {
                AutomationState(phase = AutomationPhase.STOPPED)
            } else {
                null
            }

        AutomationEvent.Fail ->
            if (phase != AutomationPhase.IDLE && phase != AutomationPhase.STOPPED) {
                AutomationState(phase = AutomationPhase.FAILED)
            } else {
                null
            }
    }
}
