package jp.dattastore.granblueautomation.combat

class CombatScriptParser(
    private val limits: CombatScriptLimits = CombatScriptLimits(),
) {
    @Synchronized
    fun parse(source: String): CombatScriptParseResult {
        val lines = source.lines()
        val diagnostics = mutableListOf<CombatParseDiagnostic>()
        val commands = mutableListOf<ParsedCombatCommand>()

        if (lines.size > limits.maxLines) {
            return CombatScriptParseResult.Failure(
                listOf(
                    CombatParseDiagnostic(
                        lineNumber = limits.maxLines + 1,
                        sourceLine = "",
                        message = "Script exceeds the ${limits.maxLines}-line limit.",
                    ),
                ),
            )
        }

        lines.forEachIndexed { index, originalLine ->
            val lineNumber = index + 1
            val line = stripComment(originalLine).trim()
            if (line.isEmpty()) return@forEachIndexed

            if (commands.size >= limits.maxCommands) {
                diagnostics += CombatParseDiagnostic(
                    lineNumber = lineNumber,
                    sourceLine = originalLine,
                    message = "Script exceeds the ${limits.maxCommands}-command limit.",
                )
                return@forEachIndexed
            }

            val command = parseLine(line)
            if (command == null) {
                diagnostics += CombatParseDiagnostic(
                    lineNumber = lineNumber,
                    sourceLine = originalLine,
                    message = lastError ?: "Invalid command.",
                )
            } else {
                commands += ParsedCombatCommand(lineNumber, command)
            }
        }

        if (commands.isEmpty() && diagnostics.isEmpty()) {
            diagnostics += CombatParseDiagnostic(
                lineNumber = 1,
                sourceLine = "",
                message = "Script contains no commands.",
            )
        }

        return if (diagnostics.isEmpty()) {
            CombatScriptParseResult.Success(CombatScript(commands))
        } else {
            CombatScriptParseResult.Failure(diagnostics)
        }
    }

    private var lastError: String? = null

    private fun parseLine(line: String): CombatCommand? {
        lastError = null
        TURN_HEADER.matchEntire(line)?.let { match ->
            val number = match.groupValues[1].toIntOrNull()
            if (number == null || number <= 0) {
                return invalid("Turn number must be a positive integer.")
            }
            return CombatCommand.Turn(number)
        }
        if (line.startsWith("turn", ignoreCase = true)) {
            return invalid("Malformed turn header; expected 'Turn N:'.")
        }

        val segments = splitSegments(line)
        val first = segments.first()

        CHARACTER_SLOT.matchEntire(first)?.let { match ->
            val character = match.groupValues[1].toInt()
            if (segments.size == 1) {
                return invalid("Character command requires at least one skill/action suffix.")
            }
            return parseCharacter(character, segments.drop(1))
        }

        SUMMON_SLOT.matchEntire(first)?.let { match ->
            val slot = match.groupValues[1].toInt()
            return parseSummon(slot, segments.drop(1))
        }

        TARGET_ENEMY.matchEntire(line)?.let {
            return CombatCommand.TargetEnemy(it.groupValues[1].toInt())
        }

        if (segments.size > 1) {
            return when (first.lowercase()) {
                "usegreenpotion" -> parsePotionTarget(segments, clarity = false)
                "useclarityherb" -> parsePotionTarget(segments, clarity = true)
                "attack" -> {
                    if (segments.size != 2) return invalid("Attack supports only one '.wait(seconds)' suffix.")
                    val wait = parseWaitSegment(segments[1]) ?: return null
                    CombatCommand.Attack(waitAfterSeconds = wait)
                }
                else -> invalid("Unsupported command chain.")
            }
        }

        return when (line.lowercase()) {
            "quicksummon" -> CombatCommand.QuickSummon
            "requestbackup" -> CombatCommand.RequestBackup
            "tweetbackup" -> CombatCommand.TweetBackup
            "enablesemiauto" -> CombatCommand.EnableSemiAuto
            "enablefullauto" -> CombatCommand.EnableFullAuto
            "attack" -> CombatCommand.Attack()
            "attackback" -> CombatCommand.AttackBack
            "back" -> CombatCommand.Back
            "reload" -> CombatCommand.Reload
            "repeatmanualattackandreload" -> CombatCommand.RepeatManualAttackAndReload
            "end" -> CombatCommand.EndTurn
            "usebluepotion" -> CombatCommand.UseBluePotion
            "usefullelixir" -> CombatCommand.UseFullElixir
            "usesupportpotion" -> CombatCommand.UseSupportPotion
            "userevivalpotion" -> CombatCommand.UseRevivalPotion
            "exit" -> CombatCommand.ExitCombat
            else -> {
                WAIT_COMMAND.matchEntire(line)?.let { match ->
                    val seconds = parseSeconds(match.groupValues[1]) ?: return null
                    return CombatCommand.Wait(seconds)
                }
                invalid("Unknown command.")
            }
        }
    }

    private fun parseCharacter(slot: Int, segments: List<String>): CombatCommand? {
        val steps = mutableListOf<CharacterStep>()
        var skillSeen = false
        var targetSeen = false
        var attackSeen = false
        var waitSeen = false

        for ((index, segment) in segments.withIndex()) {
            val normalized = segment.lowercase()
            when {
                USE_SKILL.matchEntire(normalized) != null -> {
                    if (attackSeen || waitSeen) return invalid("No skill may follow wait or attack.")
                    skillSeen = true
                    steps += CharacterStep.UseSkill(USE_SKILL.matchEntire(normalized)!!.groupValues[1].toInt())
                }
                TARGET_SLOT.matchEntire(normalized) != null -> {
                    if (!skillSeen) return invalid("Character target must follow a skill command.")
                    if (targetSeen || attackSeen || waitSeen) return invalid("Invalid or repeated character target suffix.")
                    targetSeen = true
                    steps += CharacterStep.Target(TARGET_SLOT.matchEntire(normalized)!!.groupValues[1].toInt())
                }
                WAIT_COMMAND.matchEntire(normalized) != null -> {
                    if (waitSeen || attackSeen || index != segments.lastIndex) {
                        return invalid("Wait must appear once at the end of a character command.")
                    }
                    val seconds = parseSeconds(WAIT_COMMAND.matchEntire(normalized)!!.groupValues[1]) ?: return null
                    waitSeen = true
                    steps += CharacterStep.Wait(seconds)
                }
                normalized == "attack" -> {
                    if (attackSeen || index != segments.lastIndex) return invalid("Attack must appear once at the end of a character command.")
                    attackSeen = true
                    steps += CharacterStep.Attack
                }
                else -> return invalid("Unsupported character action suffix '$segment'.")
            }
        }

        if (!skillSeen) return invalid("Character command must include at least one useskill(N).")
        return CombatCommand.Character(slot, steps)
    }

    private fun parseSummon(slot: Int, segments: List<String>): CombatCommand? {
        val steps = mutableListOf<SummonStep>()
        var waitSeen = false
        var attackSeen = false

        for ((index, segment) in segments.withIndex()) {
            val normalized = segment.lowercase()
            when {
                WAIT_COMMAND.matchEntire(normalized) != null -> {
                    val followedByAttack = segments.getOrNull(index + 1)?.equals("attack", ignoreCase = true) == true
                    if (waitSeen || attackSeen || (index != segments.lastIndex && !followedByAttack)) {
                        return invalid("Summon wait must appear once at the end, or immediately before attack.")
                    }
                    val seconds = parseSeconds(WAIT_COMMAND.matchEntire(normalized)!!.groupValues[1]) ?: return null
                    waitSeen = true
                    steps += SummonStep.Wait(seconds)
                }
                normalized == "attack" -> {
                    if (attackSeen || index != segments.lastIndex) return invalid("Summon attack must appear once at the end.")
                    attackSeen = true
                    steps += SummonStep.Attack
                }
                else -> return invalid("Unsupported summon suffix '$segment'.")
            }
        }
        return CombatCommand.Summon(slot, steps)
    }

    private fun parsePotionTarget(segments: List<String>, clarity: Boolean): CombatCommand? {
        if (segments.size != 2) return invalid("Potion target syntax must be '.target(N)'.")
        val targetMatch = POTION_TARGET_SLOT.matchEntire(segments[1].lowercase())
            ?: return invalid("Potion target must be character slot 1 through 4.")
        val target = targetMatch.groupValues[1].toInt()
        return if (clarity) {
            CombatCommand.UseClarityHerb(target)
        } else {
            CombatCommand.UseGreenPotion(target)
        }
    }

    private fun parseWaitSegment(segment: String): Double? {
        val match = WAIT_COMMAND.matchEntire(segment.lowercase())
            ?: return invalid("Expected '.wait(seconds)'.")
        return parseSeconds(match.groupValues[1])
    }

    private fun parseSeconds(value: String): Double? {
        val seconds = value.toDoubleOrNull()
        if (seconds == null || !seconds.isFinite() || seconds <= 0.0) {
            return invalid("Wait duration must be a positive finite number.")
        }
        if (seconds > limits.maxWaitSeconds) {
            return invalid("Wait duration exceeds the ${limits.maxWaitSeconds}-second limit.")
        }
        return seconds
    }

    private fun splitSegments(line: String): List<String> {
        val segments = mutableListOf<String>()
        var depth = 0
        var segmentStart = 0

        line.forEachIndexed { index, character ->
            when (character) {
                '(' -> depth++
                ')' -> if (depth > 0) depth--
                '.' -> if (depth == 0) {
                    segments += line.substring(segmentStart, index).trim()
                    segmentStart = index + 1
                }
            }
        }
        segments += line.substring(segmentStart).trim()
        return segments
    }

    private fun stripComment(line: String): String {
        val slash = line.indexOf('/')
        val hash = line.indexOf('#')
        val commentStart = listOf(slash, hash).filter { it >= 0 }.minOrNull() ?: return line
        return line.substring(0, commentStart)
    }

    private fun invalid(message: String): Nothing? {
        lastError = message
        return null
    }

    companion object {
        private val TURN_HEADER = Regex("^turn\\s+(\\d+)\\s*:$", RegexOption.IGNORE_CASE)
        private val CHARACTER_SLOT = Regex("^character([1-4])$", RegexOption.IGNORE_CASE)
        private val SUMMON_SLOT = Regex("^summon\\(([1-6])\\)$", RegexOption.IGNORE_CASE)
        private val USE_SKILL = Regex("^useskill\\(([1-4])\\)$")
        private val TARGET_SLOT = Regex("^target\\(([1-6])\\)$")
        private val POTION_TARGET_SLOT = Regex("^target\\(([1-4])\\)$")
        private val TARGET_ENEMY = Regex("^targetenemy\\(([1-3])\\)$", RegexOption.IGNORE_CASE)
        private val WAIT_COMMAND = Regex("^wait\\(([0-9]+(?:\\.[0-9]+)?)\\)$")
    }
}
