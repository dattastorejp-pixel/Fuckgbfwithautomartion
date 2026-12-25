package jp.dattastore.granblueautomation.vision

import jp.dattastore.granblueautomation.input.InputTarget
import jp.dattastore.granblueautomation.input.ScreenPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VisionModelsTest {
    @Test
    fun clampsSearchRegionToFrameBounds() {
        val resolved = VisionRegion(
            x = -10,
            y = 20,
            width = 80,
            height = 200,
        ).resolve(frameWidth = 100, frameHeight = 100)

        assertEquals(PixelRect(x = 0, y = 20, width = 70, height = 80), resolved)
    }

    @Test
    fun rejectsSearchRegionOutsideFrame() {
        val resolved = VisionRegion(
            x = 200,
            y = 200,
            width = 10,
            height = 10,
        ).resolve(frameWidth = 100, frameHeight = 100)

        assertNull(resolved)
    }

    @Test
    fun convertsMatchCenterIntoTimestampedInputTarget() {
        val match = TemplateMatch(
            x = 100,
            y = 200,
            width = 40,
            height = 60,
            confidence = 0.93,
            scale = 1.05,
            frameTimestampNanos = 123_456L,
            frameWidth = 1080,
            frameHeight = 2400,
            frameRotation = 1,
        )

        assertEquals(
            InputTarget(
                point = ScreenPoint(120, 230),
                frameTimestampNanos = 123_456L,
                frameWidth = 1080,
                frameHeight = 2400,
                frameRotation = 1,
            ),
            match.toInputTarget(),
        )
    }
}
