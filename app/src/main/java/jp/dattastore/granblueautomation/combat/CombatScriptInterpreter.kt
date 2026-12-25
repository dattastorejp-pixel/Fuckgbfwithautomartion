package jp.dattastore.granblueautomation.combat

sealed interface CombatPortResult {
    data object Verified : CombatPortResult
    data object Stopped : CombatPortResult
    data class TimedOut(val reason: String) : CombatPortResult
    data class RecoverableFailure(val reason: String) : CombatPortResult
    data class FatalFailure(val reason: String) : CombatPortResult
    data class UnknownState(val reason: String) : CombatPortResult
}

/**
 * A future Android implementation must verify the expected postcondition before returning
 * Verified. Gesture dispatch completion alone is not a verified game action.
 */
interface CombatExecutionPort {
    suspend fun awaitTurn(turn: Int, timeoutMillis: Long): CombatPortResult

    suspend fun execute(
        command: CombatCommand,
        lineNumber: Int,
    ): CombatPortResult
}

/**
 * Implementations must block while paused and return false when stop is requested.
 */
interface CombatExecutionGate {
    suspend fun awaitPermissionToContinue(): Boolean

    suspend fun waitInterruptibly(seconds: Double): Boolean
}

sealed interface CombatScriptExecutionResult {
    data object Completed : CombatScriptExecutionResult
    data class ValidationRejected(val issues: List<CombatValidationIssue>) : CombatScriptExecutionResult
    data class Stopped(val lineNumber: Int?) : CombatScriptExecutionResult
    data class TimedOut(val lineNumber: Int, val reason: String) : CombatScriptExecutionResult
    data class RecoverableFailure(val lineNumber: Int, val reason: String) : CombatScriptExecutionResult
    data class FatalFailure(val lineNumber: Int, val reason: String) : CombatScriptExecutionResult
    data class UnknownState(val lineNumber: Int, val reason: String) : CombatScriptExecutionResult
}

class CombatScriptInterpreter(
    private val validator: CombatScriptValidator = CombatScriptValidator(),
    private val turnTimeoutMillis: Long = DEFAULT_TURN_TIMEOUT_MS,
) {
    init {
        require(turnTimeoutMillis > 0L)
    }

    suspend fun execute(
        script: CombatScript,
        port: CombatExecutionPort,
        gate: CombatExecutionGate,
        validationContext: CombatValidationContext = CombatValidationContext(),
    ): CombatScriptExecutionResult {
        when (val validation = validator.validate(script, validationContext)) {
            is CombatScriptValidationResult.Rejected -> {
                return CombatScriptExecutionResult.ValidationRejected(validation.issues)
            }
            is CombatScriptValidationResult.Valid -> Unit
        }

        for (parsed in script.commands) {
            if (!gate.awaitPermissionToContinue()) {
                return CombatScriptExecutionResult.Stopped(parsed.lineNumber)
            }

            val result = when (val command = parsed.command) {
                is CombatCommand.Turn -> port.awaitTurn(command.number, turnTimeoutMillis)
                is CombatCommand.Wait -> {
                    if (gate.waitInterruptibly(command.seconds)) {
                        CombatPortResult.Verified
                    } else {
                        CombatPortResult.Stopped
                    }
                }
                else -> port.execute(command, parsed.lineNumber)
            }

            when (result) {
                CombatPortResult.Verified -> Unit
                CombatPortResult.Stopped -> return CombatScriptExecutionResult.Stopped(parsed.lineNumber)
                is CombatPortResult.TimedOut -> {
                    return CombatScriptExecutionResult.TimedOut(parsed.lineNumber, result.reason)
                }
                is CombatPortResult.RecoverableFailure -> {
                    return CombatScriptExecutionResult.RecoverableFailure(parsed.lineNumber, result.reason)
                }
                is CombatPortResult.FatalFailure -> {
                    return CombatScriptExecutionResult.FatalFailure(parsed.lineNumber, result.reason)
                }
                is CombatPortResult.UnknownState -> {
                    return CombatScriptExecutionResult.UnknownState(parsed.lineNumber, result.reason)
                }
            }
        }

        return CombatScriptExecutionResult.Completed
    }

    companion object {
        const val DEFAULT_TURN_TIMEOUT_MS = 30_000L
    }
}
