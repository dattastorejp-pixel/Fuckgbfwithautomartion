package jp.dattastore.granblueautomation.core.state

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AutomationStateTest {
    @Test
    fun normalRunCanReachResultsAndFinish() {
        var state = AutomationState()

        state = reduceAutomationState(state, AutomationEvent.Start)!!
        assertEquals(AutomationPhase.INITIALIZING, state.phase)

        state = reduceAutomationState(state, AutomationEvent.Initialized)!!
        assertEquals(AutomationPhase.NAVIGATING, state.phase)

        state = reduceAutomationState(state, AutomationEvent.NavigationComplete)!!
        assertEquals(AutomationPhase.PREPARING, state.phase)

        state = reduceAutomationState(state, AutomationEvent.CombatStarted)!!
        assertEquals(AutomationPhase.COMBAT, state.phase)

        state = reduceAutomationState(state, AutomationEvent.CombatFinished)!!
        assertEquals(AutomationPhase.RESULTS, state.phase)

        state = reduceAutomationState(state, AutomationEvent.GoalReached)!!
        assertEquals(AutomationPhase.IDLE, state.phase)
    }

    @Test
    fun recoveryReturnsToInterruptedPhase() {
        var state = AutomationState(phase = AutomationPhase.COMBAT)

        state = reduceAutomationState(state, AutomationEvent.RecoveryRequired)!!
        assertEquals(AutomationPhase.RECOVERING, state.phase)
        assertEquals(AutomationPhase.COMBAT, state.recoveryReturnTo)

        state = reduceAutomationState(state, AutomationEvent.RecoverySucceeded)!!
        assertEquals(AutomationPhase.COMBAT, state.phase)
        assertNull(state.recoveryReturnTo)
    }

    @Test
    fun pauseAndResumePreservePhase() {
        var state = AutomationState(phase = AutomationPhase.NAVIGATING)

        state = reduceAutomationState(state, AutomationEvent.Pause)!!
        assertEquals(AutomationPhase.PAUSED, state.phase)
        assertEquals(AutomationPhase.NAVIGATING, state.pausedFrom)

        state = reduceAutomationState(state, AutomationEvent.Resume)!!
        assertEquals(AutomationPhase.NAVIGATING, state.phase)
        assertNull(state.pausedFrom)
    }

    @Test
    fun pauseDuringRecoveryResumesRecoveryBeforeReturningToWork() {
        var state = AutomationState(phase = AutomationPhase.COMBAT)

        state = reduceAutomationState(state, AutomationEvent.RecoveryRequired)!!
        state = reduceAutomationState(state, AutomationEvent.Pause)!!
        assertEquals(AutomationPhase.PAUSED, state.phase)
        assertEquals(AutomationPhase.COMBAT, state.recoveryReturnTo)

        state = reduceAutomationState(state, AutomationEvent.Resume)!!
        assertEquals(AutomationPhase.RECOVERING, state.phase)

        state = reduceAutomationState(state, AutomationEvent.RecoverySucceeded)!!
        assertEquals(AutomationPhase.COMBAT, state.phase)
    }

    @Test
    fun invalidTransitionIsRejected() {
        val state = AutomationState(phase = AutomationPhase.IDLE)

        assertNull(reduceAutomationState(state, AutomationEvent.CombatStarted))
        assertNull(reduceAutomationState(state, AutomationEvent.ResultsCollected))
    }
}
