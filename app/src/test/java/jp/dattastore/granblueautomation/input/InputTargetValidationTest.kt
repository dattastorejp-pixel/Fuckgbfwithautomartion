package jp.dattastore.granblueautomation.input

import org.junit.Assert.assertEquals
import org.junit.Test

class InputTargetValidationTest {
    private val now = 10_000_000_000L
    private val width = 1080
    private val height = 2400

    @Test
    fun acceptsFreshInBoundsTarget() {
        val result = validateInputTarget(
            point = ScreenPoint(500, 1200),
            frameTimestampNanos = now - 100_000_000L,
            nowElapsedRealtimeNanos = now,
            screenWidth = width,
            screenHeight = height,
        )

        assertEquals(InputTargetValidation.Valid, result)
    }

    @Test
    fun rejectsStaleFrame() {
        val result = validateInputTarget(
            point = ScreenPoint(500, 1200),
            frameTimestampNanos = now - 1_000_000_000L,
            nowElapsedRealtimeNanos = now,
            screenWidth = width,
            screenHeight = height,
        )

        assertEquals(
            InputTargetValidation.Invalid("Target was detected on a stale screenshot."),
            result,
        )
    }

    @Test
    fun rejectsFutureTimestamp() {
        val result = validateInputTarget(
            point = ScreenPoint(500, 1200),
            frameTimestampNanos = now + 1,
            nowElapsedRealtimeNanos = now,
            screenWidth = width,
            screenHeight = height,
        )

        assertEquals(
            InputTargetValidation.Invalid("Target frame timestamp is invalid or from the future."),
            result,
        )
    }

    @Test
    fun rejectsOutOfBoundsCoordinates() {
        val result = validateInputTarget(
            point = ScreenPoint(width, height),
            frameTimestampNanos = now - 100_000_000L,
            nowElapsedRealtimeNanos = now,
            screenWidth = width,
            screenHeight = height,
        )

        assertEquals(
            InputTargetValidation.Invalid("Target coordinates are outside the current screen."),
            result,
        )
    }
}
