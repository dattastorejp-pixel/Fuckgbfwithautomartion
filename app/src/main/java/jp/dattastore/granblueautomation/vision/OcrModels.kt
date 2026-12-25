package jp.dattastore.granblueautomation.vision

import jp.dattastore.granblueautomation.capture.CapturedFrame

enum class OcrScript {
    LATIN,
    JAPANESE,
}

data class TextBounds(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
)

data class RecognizedLine(
    val text: String,
    val bounds: TextBounds?,
    val script: OcrScript,
)

sealed interface OcrResult {
    data class Success(
        val frameTimestampNanos: Long,
        val frameWidth: Int,
        val frameHeight: Int,
        val frameRotation: Int,
        val lines: List<RecognizedLine>,
    ) : OcrResult

    data class Failure(val reason: String) : OcrResult
}

interface OcrEngine : AutoCloseable {
    suspend fun recognize(frame: CapturedFrame): OcrResult
}
