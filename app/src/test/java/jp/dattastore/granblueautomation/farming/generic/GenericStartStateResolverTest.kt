package jp.dattastore.granblueautomation.farming.generic

import org.junit.Assert.assertEquals
import org.junit.Test

class GenericStartStateResolverTest {
    @Test
    fun recognizesActiveCombat() {
        val result = resolveGenericStartState(
            GenericStartEvidence(
                attackButton = ControlEvidence.PRESENT,
                coopStartButton = ControlEvidence.ABSENT,
                playAgainButton = ControlEvidence.ABSENT,
            ),
        )

        assertEquals(
            GenericStartResolution.Recognized(GenericEntryPoint.ACTIVE_COMBAT),
            result,
        )
    }

    @Test
    fun recognizesCoopRoom() {
        val result = resolveGenericStartState(
            GenericStartEvidence(
                attackButton = ControlEvidence.ABSENT,
                coopStartButton = ControlEvidence.PRESENT,
                playAgainButton = ControlEvidence.ABSENT,
            ),
        )

        assertEquals(
            GenericStartResolution.Recognized(GenericEntryPoint.COOP_ROOM),
            result,
        )
    }

    @Test
    fun recognizesLootResults() {
        val result = resolveGenericStartState(
            GenericStartEvidence(
                attackButton = ControlEvidence.ABSENT,
                coopStartButton = ControlEvidence.ABSENT,
                playAgainButton = ControlEvidence.PRESENT,
            ),
        )

        assertEquals(
            GenericStartResolution.Recognized(GenericEntryPoint.LOOT_RESULTS),
            result,
        )
    }

    @Test
    fun rejectsUnknownScreenWhenAllDetectorsReportAbsent() {
        val result = resolveGenericStartState(
            GenericStartEvidence(
                attackButton = ControlEvidence.ABSENT,
                coopStartButton = ControlEvidence.ABSENT,
                playAgainButton = ControlEvidence.ABSENT,
            ),
        )

        assertEquals(GenericStartResolution.Unknown, result)
    }

    @Test
    fun rejectsConflictingDetectionsInsteadOfGuessing() {
        val result = resolveGenericStartState(
            GenericStartEvidence(
                attackButton = ControlEvidence.PRESENT,
                coopStartButton = ControlEvidence.PRESENT,
                playAgainButton = ControlEvidence.ABSENT,
            ),
        )

        assertEquals(
            GenericStartResolution.Ambiguous(
                setOf(
                    GenericEntryPoint.ACTIVE_COMBAT,
                    GenericEntryPoint.COOP_ROOM,
                ),
            ),
            result,
        )
    }

    @Test
    fun refusesToClassifyWhenAnyDetectorIsUnavailable() {
        val result = resolveGenericStartState(
            GenericStartEvidence(
                attackButton = ControlEvidence.ABSENT,
                coopStartButton = ControlEvidence.UNAVAILABLE,
                playAgainButton = ControlEvidence.ABSENT,
            ),
        )

        assertEquals(
            GenericStartResolution.Incomplete(
                unavailableControls = setOf(GenericEntryPoint.COOP_ROOM),
                detectedCandidates = emptySet(),
            ),
            result,
        )
    }

    @Test
    fun detectorFailureCannotBeMistakenForAValidAlternativeScreen() {
        val result = resolveGenericStartState(
            GenericStartEvidence(
                attackButton = ControlEvidence.PRESENT,
                coopStartButton = ControlEvidence.UNAVAILABLE,
                playAgainButton = ControlEvidence.ABSENT,
            ),
        )

        assertEquals(
            GenericStartResolution.Incomplete(
                unavailableControls = setOf(GenericEntryPoint.COOP_ROOM),
                detectedCandidates = setOf(GenericEntryPoint.ACTIVE_COMBAT),
            ),
            result,
        )
    }
}
