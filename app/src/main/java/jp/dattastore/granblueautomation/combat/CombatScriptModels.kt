package jp.dattastore.granblueautomation.combat

data class CombatScriptLimits(
    val maxLines: Int = 1_000,
    val maxCommands: Int = 5_000,
    val maxWaitSeconds: Double = 300.0,
) {
    init {
        require(maxLines > 0)
        require(maxCommands > 0)
        require(maxWaitSeconds.isFinite() && maxWaitSeconds > 0.0)
    }
}

data class CombatScript(
    val commands: List<ParsedCombatCommand>,
)

data class ParsedCombatCommand(
    val lineNumber: Int,
    val command: CombatCommand,
)

data class CombatParseDiagnostic(
    val lineNumber: Int,
    val sourceLine: String,
    val message: String,
)

sealed interface CombatScriptParseResult {
    data class Success(val script: CombatScript) : CombatScriptParseResult
    data class Failure(val diagnostics: List<CombatParseDiagnostic>) : CombatScriptParseResult
}

sealed interface CombatCommand {
    data class Turn(val number: Int) : CombatCommand
    data class Character(val slot: Int, val steps: List<CharacterStep>) : CombatCommand
    data class Summon(val slot: Int, val steps: List<SummonStep>) : CombatCommand
    data class TargetEnemy(val target: Int) : CombatCommand
    data class UseGreenPotion(val target: Int) : CombatCommand
    data class UseClarityHerb(val target: Int) : CombatCommand
    data object UseBluePotion : CombatCommand
    data object UseFullElixir : CombatCommand
    data object UseSupportPotion : CombatCommand
    data object UseRevivalPotion : CombatCommand
    data object QuickSummon : CombatCommand
    data object RequestBackup : CombatCommand
    data object TweetBackup : CombatCommand
    data object EnableSemiAuto : CombatCommand
    data object EnableFullAuto : CombatCommand
    data class Attack(val waitAfterSeconds: Double? = null) : CombatCommand
    data object AttackBack : CombatCommand
    data object Back : CombatCommand
    data object Reload : CombatCommand
    data object RepeatManualAttackAndReload : CombatCommand
    data object EndTurn : CombatCommand
    data class Wait(val seconds: Double) : CombatCommand
    data object ExitCombat : CombatCommand
}

sealed interface CharacterStep {
    data class UseSkill(val slot: Int) : CharacterStep
    data class Target(val slot: Int) : CharacterStep
    data class Wait(val seconds: Double) : CharacterStep
    data object Attack : CharacterStep
}

sealed interface SummonStep {
    data class Wait(val seconds: Double) : SummonStep
    data object Attack : SummonStep
}
