package jp.dattastore.granblueautomation.farming.generic

import org.junit.Assert.assertEquals
import org.junit.Test

class GenericStartStateResolverTest {
    @Test
    fun recognizesActiveCombat() {
        val result = resolveGenericStartState(
            GenericStartEvidence(
                attackButtonVisible = true,
                coopStartButtonVisible = false,
                playAgainButtonVisible = false,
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
                attackButtonVisible = false,
                coopStartButtonVisible = true,
                playAgainButtonVisible = false,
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
                attackButtonVisible = false,
                coopStartButtonVisible = false,
                playAgainButtonVisible = true,
            ),
        )

        assertEquals(
            GenericStartResolution.Recognized(GenericEntryPoint.LOOT_RESULTS),
            result,
        )
    }

    @Test
    fun rejectsUnknownScreen() {
        val result = resolveGenericStartState(
            GenericStartEvidence(
                attackButtonVisible = false,
                coopStartButtonVisible = false,
                playAgainButtonVisible = false,
            ),
        )

        assertEquals(GenericStartResolution.Unknown, result)
    }

    @Test
    fun rejectsConflictingDetectionsInsteadOfGuessing() {
        val result = resolveGenericStartState(
            GenericStartEvidence(
                attackButtonVisible = true,
                coopStartButtonVisible = true,
                playAgainButtonVisible = false,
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
}
