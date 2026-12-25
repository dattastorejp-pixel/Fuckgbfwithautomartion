package jp.dattastore.granblueautomation.farming.generic

import org.junit.Assert.assertEquals
import org.junit.Test

class GenericFarmingModeTest {
    private val mode = GenericFarmingMode()

    @Test
    fun activeCombatRunsCombatAndCollectsLoot() = runModeTest {
        val port = FakePort()
        assertEquals(GenericModeResult.Completed, mode.run(GenericEntryPoint.ACTIVE_COMBAT, port))
        assertEquals(listOf("runCombat", "collectLoot"), port.calls)
    }

    @Test
    fun coopReturnsToRoomOnlyAfterVerifiedVictoryAndLoot() = runModeTest {
        val port = FakePort()
        assertEquals(GenericModeResult.Completed, mode.run(GenericEntryPoint.COOP_ROOM, port))
        assertEquals(
            listOf(
                "startCoopMission",
                "runCombat",
                "collectLoot",
                "returnToCoopRoom",
                "closeCoopDailyPopupIfPresent",
            ),
            port.calls,
        )
    }

    @Test
    fun coopDoesNotReturnToRoomAfterWipe() = runModeTest {
        val port = FakePort(combatResult = GenericCombatResult.Wiped)
        assertEquals(GenericModeResult.Wiped, mode.run(GenericEntryPoint.COOP_ROOM, port))
        assertEquals(listOf("startCoopMission", "runCombat"), port.calls)
    }

    @Test
    fun lootResultsStopsWhenApIsUnavailable() = runModeTest {
        val port = FakePort(apEligibility = ApEligibility.UNAVAILABLE)
        assertEquals(GenericModeResult.ApUnavailable, mode.run(GenericEntryPoint.LOOT_RESULTS, port))
        assertEquals(listOf("playAgain", "handleKnownPopups", "checkApEligibility"), port.calls)
    }

    @Test
    fun lootResultsStopsWhenApEligibilityIsUnknown() = runModeTest {
        val port = FakePort(apEligibility = ApEligibility.UNKNOWN)
        assertEquals(
            GenericModeResult.UnknownState("check AP", "AP eligibility could not be determined."),
            mode.run(GenericEntryPoint.LOOT_RESULTS, port),
        )
        assertEquals(listOf("playAgain", "handleKnownPopups", "checkApEligibility"), port.calls)
    }

    @Test
    fun lootResultsRunsTheVerifiedMissionPath() = runModeTest {
        val port = FakePort()
        assertEquals(GenericModeResult.Completed, mode.run(GenericEntryPoint.LOOT_RESULTS, port))
        assertEquals(
            listOf(
                "playAgain",
                "handleKnownPopups",
                "checkApEligibility",
                "selectConfiguredSummon",
                "startMission",
                "runCombat",
                "collectLoot",
            ),
            port.calls,
        )
    }

    @Test
    fun stopsAtFirstFailedTransition() = runModeTest {
        val port = FakePort(
            stepFailures = mapOf(
                "startMission" to GenericStepResult.UnknownState("Summon screen was not recognized."),
            ),
        )
        assertEquals(
            GenericModeResult.UnknownState("start mission", "Summon screen was not recognized."),
            mode.run(GenericEntryPoint.LOOT_RESULTS, port),
        )
        assertEquals(
            listOf(
                "playAgain",
                "handleKnownPopups",
                "checkApEligibility",
                "selectConfiguredSummon",
                "startMission",
            ),
            port.calls,
        )
    }

    private fun runModeTest(block: suspend () -> Unit) = kotlinx.coroutines.runBlocking { block() }

    private class FakePort(
        private val apEligibility: ApEligibility = ApEligibility.AVAILABLE,
        private val combatResult: GenericCombatResult = GenericCombatResult.Victory,
        private val stepFailures: Map<String, GenericStepResult> = emptyMap(),
    ) : GenericModePort {
        val calls = mutableListOf<String>()

        private fun step(name: String): GenericStepResult {
            calls += name
            return stepFailures[name] ?: GenericStepResult.Verified
        }

        override suspend fun startCoopMission() = step("startCoopMission")
        override suspend fun playAgain() = step("playAgain")
        override suspend fun handleKnownPopups() = step("handleKnownPopups")

        override suspend fun checkApEligibility(): ApEligibility {
            calls += "checkApEligibility"
            return apEligibility
        }

        override suspend fun selectConfiguredSummon() = step("selectConfiguredSummon")
        override suspend fun startMission() = step("startMission")

        override suspend fun runCombat(): GenericCombatResult {
            calls += "runCombat"
            return combatResult
        }

        override suspend fun collectLoot() = step("collectLoot")
        override suspend fun returnToCoopRoom() = step("returnToCoopRoom")
        override suspend fun closeCoopDailyPopupIfPresent() = step("closeCoopDailyPopupIfPresent")
    }
}
