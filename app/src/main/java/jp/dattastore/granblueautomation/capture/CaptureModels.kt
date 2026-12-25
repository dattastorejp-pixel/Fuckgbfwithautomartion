package jp.dattastore.granblueautomation.capture

import android.graphics.Bitmap

enum class CaptureStatus {
    IDLE,
    STARTING,
    ACTIVE,
    STOPPED,
    ERROR,
}

/**
 * The caller owns [bitmap] after receiving a frame and must recycle it when finished.
 * timestampNanos uses the ImageReader Image timestamp clock.
 */
data class CapturedFrame(
    val bitmap: Bitmap,
    val timestampNanos: Long,
)
