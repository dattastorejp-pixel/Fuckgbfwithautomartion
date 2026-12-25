package jp.dattastore.granblueautomation.vision

import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import jp.dattastore.granblueautomation.capture.CapturedFrame
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class MlKitOcrEngine : OcrEngine {
    private val latinRecognizer: TextRecognizer =
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    private val japaneseRecognizer: TextRecognizer =
        TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())

    private val recognitionMutex = Mutex()

    @Volatile
    private var closed = false

    override suspend fun recognize(frame: CapturedFrame): OcrResult {
        if (closed) return OcrResult.Failure("OCR engine is closed.")
        if (frame.bitmap.isRecycled) return OcrResult.Failure("Screenshot Bitmap has been recycled.")

        return try {
            recognitionMutex.withLock {
                if (closed) return@withLock OcrResult.Failure("OCR engine is closed.")

                // MediaProjection frames are already display-oriented; no extra rotation is applied.
                val image = InputImage.fromBitmap(frame.bitmap, 0)
                val latin = latinRecognizer.process(image).awaitResult()
                val japanese = japaneseRecognizer.process(image).awaitResult()

                val lines = buildList {
                    addAll(latin.toRecognizedLines(OcrScript.LATIN))
                    addAll(japanese.toRecognizedLines(OcrScript.JAPANESE))
                }.distinct().sortedWith(
                    compareBy<RecognizedLine> { it.bounds?.top ?: Int.MAX_VALUE }
                        .thenBy { it.bounds?.left ?: Int.MAX_VALUE }
                        .thenBy { it.script.ordinal },
                )

                OcrResult.Success(
                    frameTimestampNanos = frame.timestampNanos,
                    frameWidth = frame.width,
                    frameHeight = frame.height,
                    frameRotation = frame.displayRotation,
                    lines = lines,
                )
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            OcrResult.Failure("Text recognition failed: ${error.javaClass.simpleName}")
        } catch (error: LinkageError) {
            OcrResult.Failure("ML Kit native/runtime dependency failed: ${error.javaClass.simpleName}")
        }
    }

    override fun close() {
        if (closed) return
        closed = true
        latinRecognizer.close()
        japaneseRecognizer.close()
    }

    private fun Text.toRecognizedLines(script: OcrScript): List<RecognizedLine> {
        return textBlocks.flatMap { block ->
            block.lines.mapNotNull { line ->
                val value = line.text.trim()
                if (value.isEmpty()) return@mapNotNull null

                val rect = line.boundingBox
                RecognizedLine(
                    text = value,
                    bounds = rect?.let {
                        TextBounds(
                            left = it.left,
                            top = it.top,
                            right = it.right,
                            bottom = it.bottom,
                        )
                    },
                    script = script,
                )
            }
        }
    }

    private suspend fun <T> Task<T>.awaitResult(): T =
        suspendCancellableCoroutine { continuation ->
            addOnSuccessListener { value ->
                if (continuation.isActive) continuation.resume(value)
            }
            addOnFailureListener { error ->
                if (continuation.isActive) continuation.resumeWithException(error)
            }
            addOnCanceledListener {
                if (continuation.isActive) continuation.cancel()
            }
        }
}
