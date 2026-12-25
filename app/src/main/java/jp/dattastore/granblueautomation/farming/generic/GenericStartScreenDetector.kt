package jp.dattastore.granblueautomation.farming.generic

import android.graphics.Bitmap
import jp.dattastore.granblueautomation.capture.CapturedFrame
import jp.dattastore.granblueautomation.vision.OpenCvVisionEngine
import jp.dattastore.granblueautomation.vision.VisionMatchResult
import jp.dattastore.granblueautomation.vision.VisionRegion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class GenericControl(val entryPoint: GenericEntryPoint) {
    ATTACK_BUTTON(GenericEntryPoint.ACTIVE_COMBAT),
    COOP_START_BUTTON(GenericEntryPoint.COOP_ROOM),
    PLAY_AGAIN_BUTTON(GenericEntryPoint.LOOT_RESULTS),
}

data class GenericControlTemplate(
    val bitmap: Bitmap,
    val region: VisionRegion? = null,
    val minConfidence: Double = OpenCvVisionEngine.DEFAULT_MIN_CONFIDENCE,
)

data class GenericScreenRecognition(
    val resolution: GenericStartResolution,
    val controlMatches: Map<GenericControl, VisionMatchResult>,
)

interface GenericScreenDetector {
    suspend fun detect(
        frame: CapturedFrame,
        templates: Map<GenericControl, GenericControlTemplate>,
    ): GenericScreenRecognition
}

class GenericStartScreenDetector(
    private val visionEngine: OpenCvVisionEngine,
) : GenericScreenDetector {
    /**
     * Runs template matching off the main thread. A missing template or matcher failure is
     * UNAVAILABLE, never ABSENT, so a partial scan cannot authorize a farming path.
     */
    override suspend fun detect(
        frame: CapturedFrame,
        templates: Map<GenericControl, GenericControlTemplate>,
    ): GenericScreenRecognition = withContext(Dispatchers.Default) {
        val matches = GenericControl.entries.associateWith { control ->
            val template = templates[control]
            if (template == null) {
                VisionMatchResult.Failure("No template configured for ${control.name}.")
            } else {
                visionEngine.findBestMatch(
                    frame = frame,
                    template = template.bitmap,
                    searchRegion = template.region,
                    minConfidence = template.minConfidence,
                )
            }
        }

        GenericScreenRecognition(
            resolution = resolveGenericControlMatches(matches),
            controlMatches = matches,
        )
    }
}


fun resolveGenericControlMatches(
    matches: Map<GenericControl, VisionMatchResult>,
): GenericStartResolution {
    fun evidence(control: GenericControl): ControlEvidence {
        return when (matches[control]) {
            is VisionMatchResult.Found -> ControlEvidence.PRESENT
            VisionMatchResult.NotFound -> ControlEvidence.ABSENT
            is VisionMatchResult.Failure, null -> ControlEvidence.UNAVAILABLE
        }
    }

    return resolveGenericStartState(
        GenericStartEvidence(
            attackButton = evidence(GenericControl.ATTACK_BUTTON),
            coopStartButton = evidence(GenericControl.COOP_START_BUTTON),
            playAgainButton = evidence(GenericControl.PLAY_AGAIN_BUTTON),
        ),
    )
}
