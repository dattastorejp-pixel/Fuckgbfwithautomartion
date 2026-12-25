package jp.dattastore.granblueautomation.vision

import android.graphics.Bitmap
import jp.dattastore.granblueautomation.capture.CapturedFrame
import jp.dattastore.granblueautomation.input.AccessibilityInputService
import jp.dattastore.granblueautomation.input.InputResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class VisionTemplate(
    val bitmap: Bitmap,
    val region: VisionRegion? = null,
    val minConfidence: Double = OpenCvVisionEngine.DEFAULT_MIN_CONFIDENCE,
)

data class VerifiedVisualActionSpec(
    val target: VisionTemplate,
    val expectedPostcondition: VisionTemplate,
    val frameTimeoutMillis: Long = 1_500L,
    val gestureTimeoutMillis: Long = 1_500L,
    val postconditionTimeoutMillis: Long = 5_000L,
)

sealed interface VerifiedVisualActionResult {
    data object Verified : VerifiedVisualActionResult
    data object TargetNotFound : VerifiedVisualActionResult
    data object InputUnavailable : VerifiedVisualActionResult
    data object GestureCancelled : VerifiedVisualActionResult
    data class TimedOut(val stage: String) : VerifiedVisualActionResult
    data class InputRejected(val reason: String) : VerifiedVisualActionResult
    data class UnknownState(val reason: String) : VerifiedVisualActionResult
}

/**
 * Performs one visual tap and verifies a newer screenshot against an expected postcondition.
 * It never retries and never treats Android gesture completion as proof of game success.
 */
class VerifiedVisualActionExecutor(
    private val awaitFrame: suspend (timeoutMillis: Long) -> CapturedFrame?,
    private val inputService: () -> AccessibilityInputService?,
    private val visionEngine: OpenCvVisionEngine,
) {
    suspend fun tapAndVerify(spec: VerifiedVisualActionSpec): VerifiedVisualActionResult {
        if (spec.frameTimeoutMillis <= 0L ||
            spec.gestureTimeoutMillis <= 0L ||
            spec.postconditionTimeoutMillis <= 0L
        ) {
            return VerifiedVisualActionResult.InputRejected("All action timeouts must be positive.")
        }

        val targetFrame = awaitFrame(spec.frameTimeoutMillis)
            ?: return VerifiedVisualActionResult.TimedOut("target screenshot")
        val targetTimestamp = targetFrame.timestampNanos

        val targetMatch = try {
            withContext(Dispatchers.Default) {
                visionEngine.findBestMatch(
                    frame = targetFrame,
                    template = spec.target.bitmap,
                    searchRegion = spec.target.region,
                    minConfidence = spec.target.minConfidence,
                )
            }
        } finally {
            recycle(targetFrame)
        }

        val match = when (targetMatch) {
            is VisionMatchResult.Found -> targetMatch.match
            VisionMatchResult.NotFound -> return VerifiedVisualActionResult.TargetNotFound
            is VisionMatchResult.Failure -> return VerifiedVisualActionResult.UnknownState(targetMatch.reason)
        }

        val service = inputService() ?: return VerifiedVisualActionResult.InputUnavailable
        when (val input = service.tap(match.toInputTarget(), spec.gestureTimeoutMillis)) {
            InputResult.Completed -> Unit
            InputResult.Cancelled -> return VerifiedVisualActionResult.GestureCancelled
            InputResult.TimedOut -> return VerifiedVisualActionResult.TimedOut("gesture dispatch")
            is InputResult.Rejected -> return VerifiedVisualActionResult.InputRejected(input.reason)
        }

        return withTimeoutOrNull(spec.postconditionTimeoutMillis) {
            while (true) {
                val frame = awaitFrame(spec.frameTimeoutMillis)
                    ?: continue
                try {
                    // Ignore any buffered frame that predates or equals the action's source frame.
                    if (frame.timestampNanos <= targetTimestamp) continue

                    val postcondition = withContext(Dispatchers.Default) {
                        visionEngine.findBestMatch(
                            frame = frame,
                            template = spec.expectedPostcondition.bitmap,
                            searchRegion = spec.expectedPostcondition.region,
                            minConfidence = spec.expectedPostcondition.minConfidence,
                        )
                    }
                    when (postcondition) {
                        is VisionMatchResult.Found -> return@withTimeoutOrNull VerifiedVisualActionResult.Verified
                        VisionMatchResult.NotFound -> Unit
                        is VisionMatchResult.Failure -> {
                            return@withTimeoutOrNull VerifiedVisualActionResult.UnknownState(postcondition.reason)
                        }
                    }
                } finally {
                    recycle(frame)
                }
            }
            @Suppress("UNREACHABLE_CODE")
            VerifiedVisualActionResult.TimedOut("postcondition")
        } ?: VerifiedVisualActionResult.TimedOut("postcondition")
    }

    private fun recycle(frame: CapturedFrame) {
        if (!frame.bitmap.isRecycled) frame.bitmap.recycle()
    }
}
