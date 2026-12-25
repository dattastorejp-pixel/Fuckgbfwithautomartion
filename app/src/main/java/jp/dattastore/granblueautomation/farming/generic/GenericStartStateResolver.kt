package jp.dattastore.granblueautomation.farming.generic

/**
 * A detector must distinguish a negative match from a failed/unavailable detector.
 * Treating a failure as "not visible" could incorrectly authorize another entry path.
 */
enum class ControlEvidence {
    PRESENT,
    ABSENT,
    UNAVAILABLE,
}

data class GenericStartEvidence(
    val attackButton: ControlEvidence,
    val coopStartButton: ControlEvidence,
    val playAgainButton: ControlEvidence,
)

enum class GenericEntryPoint {
    ACTIVE_COMBAT,
    COOP_ROOM,
    LOOT_RESULTS,
}

sealed interface GenericStartResolution {
    data class Recognized(val entryPoint: GenericEntryPoint) : GenericStartResolution
    data class Ambiguous(val candidates: Set<GenericEntryPoint>) : GenericStartResolution
    data class Incomplete(
        val unavailableControls: Set<GenericEntryPoint>,
        val detectedCandidates: Set<GenericEntryPoint>,
    ) : GenericStartResolution
    data object Unknown : GenericStartResolution
}

/**
 * The resolver never performs input actions. It refuses to classify when any required
 * detector was unavailable, and refuses conflicting positive detections.
 */
fun resolveGenericStartState(evidence: GenericStartEvidence): GenericStartResolution {
    val candidates = buildSet {
        if (evidence.attackButton == ControlEvidence.PRESENT) add(GenericEntryPoint.ACTIVE_COMBAT)
        if (evidence.coopStartButton == ControlEvidence.PRESENT) add(GenericEntryPoint.COOP_ROOM)
        if (evidence.playAgainButton == ControlEvidence.PRESENT) add(GenericEntryPoint.LOOT_RESULTS)
    }
    val unavailable = buildSet {
        if (evidence.attackButton == ControlEvidence.UNAVAILABLE) add(GenericEntryPoint.ACTIVE_COMBAT)
        if (evidence.coopStartButton == ControlEvidence.UNAVAILABLE) add(GenericEntryPoint.COOP_ROOM)
        if (evidence.playAgainButton == ControlEvidence.UNAVAILABLE) add(GenericEntryPoint.LOOT_RESULTS)
    }

    if (unavailable.isNotEmpty()) {
        return GenericStartResolution.Incomplete(
            unavailableControls = unavailable,
            detectedCandidates = candidates,
        )
    }

    return when (candidates.size) {
        0 -> GenericStartResolution.Unknown
        1 -> GenericStartResolution.Recognized(candidates.single())
        else -> GenericStartResolution.Ambiguous(candidates)
    }
}
