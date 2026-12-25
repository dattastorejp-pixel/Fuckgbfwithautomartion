package jp.dattastore.granblueautomation.combat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CombatScriptValidatorTest {
    private val validator = CombatScriptValidator()

    @Test
    fun blocksConsumablesWithoutExplicitAuthorization() {
        val script = parsed("usegreenpotion.target(1)\nusefulllelixir")
        val result = validator.validate(script)

        assertTrue(result is CombatScriptValidationResult.Rejected)
        val issues = (result as CombatScriptValidationResult.Rejected).issues
        assertEquals(2, issues.size)
        assertTrue(issues.all { it.message.contains("explicit user authorization") })
    }

    @Test
    fun allowsConsumablesOnlyWhenExplicitlyAuthorized() {
        val script = parsed("usegreenpotion.target(1)\nusefulllelixir")
        val result = validator.validate(
            script,
            CombatValidationContext(allowConsumables = true),
        )

        assertEquals(CombatScriptValidationResult.Valid(script), result)
    }

    @Test
    fun blocksTwitterBackupIntegration() {
        val result = validator.validate(parsed("tweetbackup"))

        assertTrue(result is CombatScriptValidationResult.Rejected)
        assertTrue(
            (result as CombatScriptValidationResult.Rejected).issues.single().message
                .contains("Twitter integration is deferred"),
        )
    }

    @Test
    fun restrictsRaidBackupToConfiguredRaidWorkflows() {
        val script = parsed("requestbackup")

        assertTrue(validator.validate(script) is CombatScriptValidationResult.Rejected)
        assertTrue(
            validator.validate(
                script,
                CombatValidationContext(raidMode = true),
            ) is CombatScriptValidationResult.Rejected,
        )
        assertEquals(
            CombatScriptValidationResult.Valid(script),
            validator.validate(
                script,
                CombatValidationContext(
                    raidMode = true,
                    raidBackupProviderAvailable = true,
                ),
            ),
        )
    }

    private fun parsed(source: String): CombatScript {
        val result = CombatScriptParser().parse(source)
        assertTrue(result is CombatScriptParseResult.Success)
        return (result as CombatScriptParseResult.Success).script
    }
}
