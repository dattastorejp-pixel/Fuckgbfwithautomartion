package jp.dattastore.granblueautomation.combat

data class CombatValidationContext(
    val allowConsumables: Boolean = false,
    val raidMode: Boolean = false,
    val raidBackupProviderAvailable: Boolean = false,
)

data class CombatValidationIssue(
    val lineNumber: Int,
    val command: CombatCommand,
    val message: String,
)

sealed interface CombatScriptValidationResult {
    data class Valid(val script: CombatScript) : CombatScriptValidationResult
    data class Rejected(val issues: List<CombatValidationIssue>) : CombatScriptValidationResult
}

/**
 * Performs static policy checks only. Current screen state, skill availability, target dialogs,
 * and action postconditions must still be checked by the runtime interpreter.
 */
class CombatScriptValidator {
    fun validate(
        script: CombatScript,
        context: CombatValidationContext = CombatValidationContext(),
    ): CombatScriptValidationResult {
        val issues = buildList {
            script.commands.forEach { parsed ->
                when (val command = parsed.command) {
                    CombatCommand.TweetBackup -> add(
                        CombatValidationIssue(
                            parsed.lineNumber,
                            command,
                            "tweetbackup is unsupported because the Twitter integration is deferred.",
                        ),
                    )

                    CombatCommand.RequestBackup -> {
                        if (!context.raidMode) {
                            add(
                                CombatValidationIssue(
                                    parsed.lineNumber,
                                    command,
                                    "requestbackup is only valid in a Raid workflow.",
                                ),
                            )
                        } else if (!context.raidBackupProviderAvailable) {
                            add(
                                CombatValidationIssue(
                                    parsed.lineNumber,
                                    command,
                                    "No Raid backup provider is configured.",
                                ),
                            )
                        }
                    }

                    CombatCommand.UseBluePotion,
                    CombatCommand.UseFullElixir,
                    CombatCommand.UseSupportPotion,
                    CombatCommand.UseRevivalPotion,
                    is CombatCommand.UseGreenPotion,
                    is CombatCommand.UseClarityHerb -> {
                        if (!context.allowConsumables) {
                            add(
                                CombatValidationIssue(
                                    parsed.lineNumber,
                                    command,
                                    "Consumable use requires explicit user authorization.",
                                ),
                            )
                        }
                    }

                    else -> Unit
                }
            }
        }

        return if (issues.isEmpty()) {
            CombatScriptValidationResult.Valid(script)
        } else {
            CombatScriptValidationResult.Rejected(issues)
        }
    }
}
