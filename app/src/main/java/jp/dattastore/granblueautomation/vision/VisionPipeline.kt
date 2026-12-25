package jp.dattastore.granblueautomation.vision

import android.graphics.Bitmap
import jp.dattastore.granblueautomation.capture.CapturedFrame
import jp.dattastore.granblueautomation.farming.generic.GenericControl
import jp.dattastore.granblueautomation.farming.generic.GenericControlTemplate
import jp.dattastore.granblueautomation.farming.generic.GenericScreenDetector
import jp.dattastore.granblueautomation.farming.generic.GenericScreenRecognition
import jp.dattastore.granblueautomation.farming.generic.GenericStartResolution
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

data class VisionObservation(
    val frameTimestampNanos: Long,
    val frameWidth: Int,
    val frameHeight: Int,
    val frameRotation: Int,
    val genericScreen: GenericScreenRecognition,
    val ocr: OcrResult,
)

class VisionPipeline(
    private val awaitFrame: suspend (timeoutMillis: Long) -> CapturedFrame?,
    private val genericDetector: GenericScreenDetector,
    private val templates: Map<GenericControl, GenericControlTemplate>,
    private val ocrEngine: OcrEngine,
    private val onObservation: suspend (VisionObservation) -> Unit,
    private val frameTimeoutMillis: Long = DEFAULT_FRAME_TIMEOUT_MS,
    private val minimumFrameIntervalMillis: Long = DEFAULT_MINIMUM_FRAME_INTERVAL_MS,
) {
    init {
        require(frameTimeoutMillis > 0L) { "Frame timeout must be positive." }
        require(minimumFrameIntervalMillis >= 0L) { "Minimum frame interval cannot be negative." }
    }

    /**
     * Consumes latest frames until the caller cancels this coroutine.
     *
     * The capture source transfers Bitmap ownership to this pipeline. Every received frame is
     * recycled after both recognition engines finish, including cancellation and error paths.
     * The caller should provide a conflated/latest-frame source to prevent an unbounded backlog.
     */
    suspend fun run() {
        try {
            while (currentCoroutineContext().isActive) {
                val frame = awaitFrame(frameTimeoutMillis) ?: continue
                try {
                    val genericResult = try {
                        genericDetector.detect(frame, templates)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        GenericScreenRecognition(
                            resolution = GenericStartResolution.Incomplete(
                                unavailableControls = GenericControl.entries
                                    .map { it.entryPoint }
                                    .toSet(),
                                detectedCandidates = emptySet(),
                            ),
                            controlMatches = GenericControl.entries.associateWith {
                                VisionMatchResult.Failure(
                                    "Generic detector failed: ${error.javaClass.simpleName}",
                                )
                            },
                        )
                    }

                    val ocrResult = try {
                        ocrEngine.recognize(frame)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        OcrResult.Failure("OCR pipeline failed: ${error.javaClass.simpleName}")
                    }

                    onObservation(
                        VisionObservation(
                            frameTimestampNanos = frame.timestampNanos,
                            frameWidth = frame.width,
                            frameHeight = frame.height,
                            frameRotation = frame.displayRotation,
                            genericScreen = genericResult,
                            ocr = ocrResult,
                        ),
                    )
                } finally {
                    if (!frame.bitmap.isRecycled) frame.bitmap.recycle()
                }

                if (minimumFrameIntervalMillis > 0L) {
                    delay(minimumFrameIntervalMillis)
                }
            }
        } finally {
            ocrEngine.close()
        }
    }

    companion object {
        const val DEFAULT_FRAME_TIMEOUT_MS = 1_500L
        const val DEFAULT_MINIMUM_FRAME_INTERVAL_MS = 250L
    }
}
