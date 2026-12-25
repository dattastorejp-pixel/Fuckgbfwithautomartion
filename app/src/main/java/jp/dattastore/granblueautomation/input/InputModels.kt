package jp.dattastore.granblueautomation.input

data class ScreenPoint(
    val x: Int,
    val y: Int,
)

data class InputTarget(
    val point: ScreenPoint,
    val frameTimestampNanos: Long,
    val frameWidth: Int,
    val frameHeight: Int,
    val frameRotation: Int,
)

data class SwipeTarget(
    val start: ScreenPoint,
    val end: ScreenPoint,
    val frameTimestampNanos: Long,
    val frameWidth: Int,
    val frameHeight: Int,
    val frameRotation: Int,
)

sealed interface InputTargetValidation {
    data object Valid : InputTargetValidation
    data class Invalid(val reason: String) : InputTargetValidation
}

fun validateInputTarget(
    point: ScreenPoint,
    frameTimestampNanos: Long,
    frameWidth: Int,
    frameHeight: Int,
    frameRotation: Int,
    nowElapsedRealtimeNanos: Long,
    screenWidth: Int,
    screenHeight: Int,
    currentDisplayRotation: Int,
    maxAgeNanos: Long = DEFAULT_MAX_TARGET_AGE_NANOS,
): InputTargetValidation {
    if (screenWidth <= 0 || screenHeight <= 0) {
        return InputTargetValidation.Invalid("Screen dimensions are unavailable.")
    }
    if (frameWidth != screenWidth || frameHeight != screenHeight) {
        return InputTargetValidation.Invalid("Screen dimensions changed after the target frame.")
    }
    if (frameRotation != currentDisplayRotation) {
        return InputTargetValidation.Invalid("Screen rotation changed after the target frame.")
    }
    if (frameTimestampNanos <= 0L || nowElapsedRealtimeNanos < frameTimestampNanos) {
        return InputTargetValidation.Invalid("Target frame timestamp is invalid or from the future.")
    }
    if (maxAgeNanos <= 0L || nowElapsedRealtimeNanos - frameTimestampNanos > maxAgeNanos) {
        return InputTargetValidation.Invalid("Target was detected on a stale screenshot.")
    }
    if (point.x !in 0 until screenWidth || point.y !in 0 until screenHeight) {
        return InputTargetValidation.Invalid("Target coordinates are outside the current screen.")
    }
    return InputTargetValidation.Valid
}

const val DEFAULT_MAX_TARGET_AGE_NANOS = 750_000_000L
