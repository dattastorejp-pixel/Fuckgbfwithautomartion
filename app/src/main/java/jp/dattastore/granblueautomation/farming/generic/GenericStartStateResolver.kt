package jp.dattastore.granblueautomation.farming.generic

/**
 * Boolean detections are expected to have already passed the vision engine's confidence
 * threshold and frame-freshness checks. This resolver never performs input actions.
 */
data class GenericStartEvidence(
    val attackButtonVisible: Boolean,
    val coopStartButtonVisible: Boolean,
    val playAgainButtonVisible: Boolean,
)

enum class GenericEntryPoint {
    ACTIVE_COMBAT,
    COOP_ROOM,
    LOOT_RESULTS,
}

sealed interface GenericStartResolution {
    data class Recognized(val entryPoint: GenericEntryPoint) : GenericStartResolution
    data class Ambiguous(val candidates: Set<GenericEntryPoint>) : GenericStartResolution
    data object Unknown : GenericStartResolution
}

/**
 * The legacy Generic mode accepts three known starting screens. The new resolver rejects
 * conflicting detections rather than choosing one based on branch order.
 */
fun resolveGenericStartState(evidence: GenericStartEvidence): GenericStartResolution {
    val candidates = buildSet {
        if (evidence.attackButtonVisible) add(GenericEntryPoint.ACTIVE_COMBAT)
        if (evidence.coopStartButtonVisible) add(GenericEntryPoint.COOP_ROOM)
        if (evidence.playAgainButtonVisible) add(GenericEntryPoint.LOOT_RESULTS)
    }

    return when (candidates.size) {
        0 -> GenericStartResolution.Unknown
        1 -> GenericStartResolution.Recognized(candidates.single())
        else -> GenericStartResolution.Ambiguous(candidates)
    }
}
