package jp.dattastore.granblueautomation.farming.generic

sealed interface GenericStepResult {
    data object Verified : GenericStepResult
    data object UserStopped : GenericStepResult
    data class TimedOut(val reason: String) : GenericStepResult
    data class RecoverableFailure(val reason: String) : GenericStepResult
    data class FatalFailure(val reason: String) : GenericStepResult
    data class UnknownState(val reason: String) : GenericStepResult
}

enum class ApEligibility {
    AVAILABLE,
    UNAVAILABLE,
    UNKNOWN,
}

sealed interface GenericCombatResult {
    data object Victory : GenericCombatResult
    data object NoLoot : GenericCombatResult
    data object Wiped : GenericCombatResult
    data object TimedOut : GenericCombatResult
    data object UserStopped : GenericCombatResult
    data class UnknownState(val reason: String) : GenericCombatResult
    data class Failed(val reason: String) : GenericCombatResult
}

/**
 * The Android implementation must return Verified only after the expected next screen is
 * recognized. A dispatched gesture without a matching postcondition is not success.
 */
interface GenericModePort {
    suspend fun startCoopMission(): GenericStepResult
    suspend fun playAgain(): GenericStepResult
    suspend fun handleKnownPopups(): GenericStepResult
    suspend fun checkApEligibility(): ApEligibility
    suspend fun selectConfiguredSummon(): GenericStepResult
    suspend fun startMission(): GenericStepResult
    suspend fun runCombat(): GenericCombatResult
    suspend fun collectLoot(): GenericStepResult
    suspend fun returnToCoopRoom(): GenericStepResult
    suspend fun closeCoopDailyPopupIfPresent(): GenericStepResult
}

sealed interface GenericModeResult {
    data object Completed : GenericModeResult
    data object ApUnavailable : GenericModeResult
    data object NoLoot : GenericModeResult
    data object Wiped : GenericModeResult
    data object UserStopped : GenericModeResult
    data class TimedOut(val step: String, val reason: String) : GenericModeResult
    data class RecoverableFailure(val step: String, val reason: String) : GenericModeResult
    data class FatalFailure(val step: String, val reason: String) : GenericModeResult
    data class UnknownState(val step: String, val reason: String) : GenericModeResult
}

/**
 * Executes exactly one Generic mode cycle. Run counts and target progress remain owned by the
 * outer farming job. This state machine contains no loops, retries, or direct Android input.
 */
class GenericFarmingMode {
    suspend fun run(
        entryPoint: GenericEntryPoint,
        port: GenericModePort,
    ): GenericModeResult {
        when (entryPoint) {
            GenericEntryPoint.ACTIVE_COMBAT -> return runCombatAndLoot(port)

            GenericEntryPoint.COOP_ROOM -> {
                port.startCoopMission().toModeResult("start Coop mission")?.let { return it }

                when (val battle = runCombatAndLoot(port)) {
                    GenericModeResult.Completed -> Unit
                    else -> return battle
                }

                port.returnToCoopRoom().toModeResult("return to Coop room")?.let { return it }
                port.closeCoopDailyPopupIfPresent()
                    .toModeResult("close Coop daily popup")?.let { return it }
                return GenericModeResult.Completed
            }

            GenericEntryPoint.LOOT_RESULTS -> {
                port.playAgain().toModeResult("select Play Again")?.let { return it }
                port.handleKnownPopups().toModeResult("handle known popups")?.let { return it }

                when (port.checkApEligibility()) {
                    ApEligibility.AVAILABLE -> Unit
                    ApEligibility.UNAVAILABLE -> return GenericModeResult.ApUnavailable
                    ApEligibility.UNKNOWN -> {
                        return GenericModeResult.UnknownState(
                            step = "check AP",
                            reason = "AP eligibility could not be determined.",
                        )
                    }
                }

                port.selectConfiguredSummon().toModeResult("select configured summon")?.let { return it }
                port.startMission().toModeResult("start mission")?.let { return it }
                return runCombatAndLoot(port)
            }
        }
    }

    private suspend fun runCombatAndLoot(port: GenericModePort): GenericModeResult {
        return when (val combat = port.runCombat()) {
            GenericCombatResult.Victory -> {
                port.collectLoot().toModeResult("collect loot") ?: GenericModeResult.Completed
            }
            GenericCombatResult.NoLoot -> GenericModeResult.NoLoot
            GenericCombatResult.Wiped -> GenericModeResult.Wiped
            GenericCombatResult.TimedOut -> {
                GenericModeResult.TimedOut("combat", "Combat did not reach a terminal state.")
            }
            GenericCombatResult.UserStopped -> GenericModeResult.UserStopped
            is GenericCombatResult.UnknownState -> {
                GenericModeResult.UnknownState("combat", combat.reason)
            }
            is GenericCombatResult.Failed -> {
                GenericModeResult.RecoverableFailure("combat", combat.reason)
            }
        }
    }

    private fun GenericStepResult.toModeResult(step: String): GenericModeResult? {
        return when (this) {
            GenericStepResult.Verified -> null
            GenericStepResult.UserStopped -> GenericModeResult.UserStopped
            is GenericStepResult.TimedOut -> GenericModeResult.TimedOut(step, reason)
            is GenericStepResult.RecoverableFailure -> GenericModeResult.RecoverableFailure(step, reason)
            is GenericStepResult.FatalFailure -> GenericModeResult.FatalFailure(step, reason)
            is GenericStepResult.UnknownState -> GenericModeResult.UnknownState(step, reason)
        }
    }
}
