package jp.dattastore.granblueautomation.vision

import jp.dattastore.granblueautomation.input.InputTarget
import jp.dattastore.granblueautomation.input.ScreenPoint

data class VisionRegion(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
) {
    fun resolve(frameWidth: Int, frameHeight: Int): PixelRect? {
        if (frameWidth <= 0 || frameHeight <= 0 || width <= 0 || height <= 0) return null

        val left = x.coerceIn(0, frameWidth)
        val top = y.coerceIn(0, frameHeight)
        val right = (x.toLong() + width).coerceIn(left.toLong(), frameWidth.toLong()).toInt()
        val bottom = (y.toLong() + height).coerceIn(top.toLong(), frameHeight.toLong()).toInt()

        if (right <= left || bottom <= top) return null
        return PixelRect(left, top, right - left, bottom - top)
    }
}

data class PixelRect(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
)

data class TemplateMatch(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
    val confidence: Double,
    val scale: Double,
    val frameTimestampNanos: Long,
    val frameWidth: Int,
    val frameHeight: Int,
    val frameRotation: Int,
) {
    fun toInputTarget(): InputTarget {
        return InputTarget(
            point = ScreenPoint(
                x = x + width / 2,
                y = y + height / 2,
            ),
            frameTimestampNanos = frameTimestampNanos,
            frameWidth = frameWidth,
            frameHeight = frameHeight,
            frameRotation = frameRotation,
        )
    }
}

sealed interface VisionMatchResult {
    data class Found(val match: TemplateMatch) : VisionMatchResult
    data object NotFound : VisionMatchResult
    data class Failure(val reason: String) : VisionMatchResult
}
