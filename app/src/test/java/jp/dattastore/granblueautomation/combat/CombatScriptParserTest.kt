package jp.dattastore.granblueautomation.combat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CombatScriptParserTest {
    private val parser = CombatScriptParser()

    @Test
    fun parsesTurnHeadersAndComments() {
        val result = parser.parse(
            """
            # opening turn
            Turn 1: // first turn
            attack # attack now
            wait(2.5)
            """.trimIndent(),
        )

        assertTrue(result is CombatScriptParseResult.Success)
        val commands = (result as CombatScriptParseResult.Success).script.commands
        assertEquals(3, commands.size)
        assertEquals(CombatCommand.Turn(1), commands[0].command)
        assertEquals(3, commands[1].lineNumber)
        assertEquals(CombatCommand.Attack(), commands[1].command)
        assertEquals(CombatCommand.Wait(2.5), commands[2].command)
    }

    @Test
    fun parsesCharacterSkillTargetAndWaitChain() {
        val result = parser.parse("Character2.useskill(4).target(6).wait(1.25)")

        assertTrue(result is CombatScriptParseResult.Success)
        val command = (result as CombatScriptParseResult.Success).script.commands.single().command
        assertEquals(
            CombatCommand.Character(
                slot = 2,
                steps = listOf(
                    CharacterStep.UseSkill(4),
                    CharacterStep.Target(6),
                    CharacterStep.Wait(1.25),
                ),
            ),
            command,
        )
    }

    @Test
    fun parsesSummonWaitThenAttackChain() {
        val result = parser.parse("summon(6).wait(2).attack")

        assertTrue(result is CombatScriptParseResult.Success)
        assertEquals(
            CombatCommand.Summon(
                slot = 6,
                steps = listOf(SummonStep.Wait(2.0), SummonStep.Attack),
            ),
            (result as CombatScriptParseResult.Success).script.commands.single().command,
        )
    }

    @Test
    fun parsesPotionTargetOnlyForCharacterSlotsOneThroughFour() {
        val valid = parser.parse("usegreenpotion.target(4)")
        assertTrue(valid is CombatScriptParseResult.Success)
        assertEquals(
            CombatCommand.UseGreenPotion(4),
            (valid as CombatScriptParseResult.Success).script.commands.single().command,
        )

        val invalid = parser.parse("useclarityherb.target(5)")
        assertTrue(invalid is CombatScriptParseResult.Failure)
    }

    @Test
    fun parsesAttackWaitSuffix() {
        val result = parser.parse("attack.wait(3)")

        assertTrue(result is CombatScriptParseResult.Success)
        assertEquals(
            CombatCommand.Attack(waitAfterSeconds = 3.0),
            (result as CombatScriptParseResult.Success).script.commands.single().command,
        )
    }

    @Test
    fun rejectsSubstringCommandMatches() {
        val result = parser.parse("notattack")

        assertTrue(result is CombatScriptParseResult.Failure)
        val failure = result as CombatScriptParseResult.Failure
        assertTrue(failure.diagnostics.single().message.contains("Unknown command"))
    }

    @Test
    fun rejectsMalformedTurnHeader() {
        val result = parser.parse("Turn 0:")

        assertTrue(result is CombatScriptParseResult.Failure)
        assertTrue(
            (result as CombatScriptParseResult.Failure).diagnostics.single().message
                .contains("positive integer"),
        )
    }

    @Test
    fun rejectsWaitsOutsideConfiguredBounds() {
        for (source in listOf("wait(0)", "wait(-1)", "wait(301)", "wait(NaN)")) {
            assertTrue("$source should be rejected", parser.parse(source) is CombatScriptParseResult.Failure)
        }
    }

    @Test
    fun accumulatesDiagnosticsWithoutExecutingAnyCommand() {
        val result = parser.parse(
            """
            attack
            unknowncommand
            summon(7)
            """.trimIndent(),
        )

        assertTrue(result is CombatScriptParseResult.Failure)
        assertEquals(2, (result as CombatScriptParseResult.Failure).diagnostics.size)
    }

    @Test
    fun rejectsCharacterTargetBeforeSkill() {
        val result = parser.parse("Character1.target(2).useskill(1)")

        assertFalse(result is CombatScriptParseResult.Success)
    }

    @Test
    fun enforcesScriptLineLimit() {
        val limitedParser = CombatScriptParser(CombatScriptLimits(maxLines = 2))
        val result = limitedParser.parse("attack\nback\nreload")

        assertTrue(result is CombatScriptParseResult.Failure)
        assertTrue(
            (result as CombatScriptParseResult.Failure).diagnostics.single().message
                .contains("line limit"),
        )
    }
}
