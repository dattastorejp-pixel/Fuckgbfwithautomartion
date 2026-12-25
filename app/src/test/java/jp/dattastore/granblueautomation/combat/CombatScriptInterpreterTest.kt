package jp.dattastore.granblueautomation.combat

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CombatScriptInterpreterTest {
    @Test
    fun validatesWholeScriptBeforeCallingExecutionPort() = runBlocking {
        val port = FakePort()
        val result = interpreter().execute(
            script = parsed("usefullelixir"),
            port = port,
            gate = FakeGate(),
        )

        assertTrue(result is CombatScriptExecutionResult.ValidationRejected)
        assertTrue(port.executedCommands.isEmpty())
    }

    @Test
    fun executesCommandsInOrderAndRoutesTurnAndWaitSeparately() = runBlocking {
        val port = FakePort()
        val gate = FakeGate()
        val script = parsed(
            """
            Turn 1:
            attack
            wait(0.5)
            back
            """.trimIndent(),
        )

        val result = interpreter().execute(script, port, gate)

        assertEquals(CombatScriptExecutionResult.Completed, result)
        assertEquals(listOf(1), port.awaitedTurns)
        assertEquals(
            listOf(CombatCommand.Attack(), CombatCommand.Back),
            port.executedCommands,
        )
        assertEquals(listOf(0.5), gate.waitedSeconds)
    }

    @Test
    fun stopsImmediatelyWhenPortReportsTimeout() = runBlocking {
        val port = FakePort(
            results = ArrayDeque(
                listOf(CombatPortResult.TimedOut("Attack control did not return.")),
            ),
        )

        val result = interpreter().execute(
            parsed("attack\nback"),
            port,
            FakeGate(),
        )

        assertEquals(
            CombatScriptExecutionResult.TimedOut(1, "Attack control did not return."),
            result,
        )
        assertEquals(listOf(CombatCommand.Attack()), port.executedCommands)
    }

    @Test
    fun unknownScreenStateStopsWithoutRunningLaterCommands() = runBlocking {
        val port = FakePort(
            results = ArrayDeque(
                listOf(CombatPortResult.UnknownState("Screen could not be classified.")),
            ),
        )

        val result = interpreter().execute(
            parsed("attack\nback"),
            port,
            FakeGate(),
        )

        assertEquals(
            CombatScriptExecutionResult.UnknownState(1, "Screen could not be classified."),
            result,
        )
        assertEquals(listOf(CombatCommand.Attack()), port.executedCommands)
    }

    @Test
    fun gateCanStopBeforeAnyCommandIsDispatched() = runBlocking {
        val port = FakePort()
        val result = interpreter().execute(
            parsed("attack"),
            port,
            FakeGate(allowContinue = false),
        )

        assertEquals(CombatScriptExecutionResult.Stopped(1), result)
        assertTrue(port.executedCommands.isEmpty())
    }

    @Test
    fun waitCanBeInterruptedByStop() = runBlocking {
        val port = FakePort()
        val gate = FakeGate(allowWait = false)

        val result = interpreter().execute(
            parsed("wait(2)\nattack"),
            port,
            gate,
        )

        assertEquals(CombatScriptExecutionResult.Stopped(1), result)
        assertTrue(port.executedCommands.isEmpty())
    }

    private fun interpreter() = CombatScriptInterpreter()

    private fun parsed(source: String): CombatScript {
        val result = CombatScriptParser().parse(source)
        assertTrue(result is CombatScriptParseResult.Success)
        return (result as CombatScriptParseResult.Success).script
    }

    private class FakePort(
        private val results: ArrayDeque<CombatPortResult> = ArrayDeque(),
    ) : CombatExecutionPort {
        val executedCommands = mutableListOf<CombatCommand>()
        val awaitedTurns = mutableListOf<Int>()

        override suspend fun awaitTurn(turn: Int, timeoutMillis: Long): CombatPortResult {
            awaitedTurns += turn
            return if (results.isEmpty()) CombatPortResult.Verified else results.removeFirst()
        }

        override suspend fun execute(
            command: CombatCommand,
            lineNumber: Int,
        ): CombatPortResult {
            executedCommands += command
            return if (results.isEmpty()) CombatPortResult.Verified else results.removeFirst()
        }
    }

    private class FakeGate(
        private val allowContinue: Boolean = true,
        private val allowWait: Boolean = true,
    ) : CombatExecutionGate {
        val waitedSeconds = mutableListOf<Double>()

        override suspend fun awaitPermissionToContinue(): Boolean = allowContinue

        override suspend fun waitInterruptibly(seconds: Double): Boolean {
            waitedSeconds += seconds
            return allowWait
        }
    }
}
