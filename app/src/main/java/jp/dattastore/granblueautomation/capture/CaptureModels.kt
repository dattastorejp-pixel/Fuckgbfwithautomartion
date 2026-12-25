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
 * timestampNanos is sampled from SystemClock.elapsedRealtimeNanos when the frame is received.
 */
data class CapturedFrame(
    val bitmap: Bitmap,
    val timestampNanos: Long,
    val displayRotation: Int,
) {
    val width: Int get() = bitmap.width
    val height: Int get() = bitmap.height
}
