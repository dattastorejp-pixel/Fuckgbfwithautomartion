package jp.dattastore.granblueautomation.farming.generic

import jp.dattastore.granblueautomation.vision.TemplateMatch
import jp.dattastore.granblueautomation.vision.VisionMatchResult
import org.junit.Assert.assertEquals
import org.junit.Test

class GenericStartScreenDetectorTest {
    @Test
    fun mapsPositiveTemplateMatchToRecognizedEntryPoint() {
        val result = resolveGenericControlMatches(
            mapOf(
                GenericControl.ATTACK_BUTTON to VisionMatchResult.Found(
                    TemplateMatch(
                        x = 10,
                        y = 20,
                        width = 30,
                        height = 40,
                        confidence = 0.95,
                        scale = 1.0,
                        frameTimestampNanos = 1L,
                        frameWidth = 1080,
                        frameHeight = 2400,
                        frameRotation = 0,
                    ),
                ),
                GenericControl.COOP_START_BUTTON to VisionMatchResult.NotFound,
                GenericControl.PLAY_AGAIN_BUTTON to VisionMatchResult.NotFound,
            ),
        )

        assertEquals(
            GenericStartResolution.Recognized(GenericEntryPoint.ACTIVE_COMBAT),
            result,
        )
    }

    @Test
    fun matcherFailureProducesIncompleteResolution() {
        val result = resolveGenericControlMatches(
            mapOf(
                GenericControl.ATTACK_BUTTON to VisionMatchResult.NotFound,
                GenericControl.COOP_START_BUTTON to VisionMatchResult.Failure("OpenCV unavailable"),
                GenericControl.PLAY_AGAIN_BUTTON to VisionMatchResult.NotFound,
            ),
        )

        assertEquals(
            GenericStartResolution.Incomplete(
                unavailableControls = setOf(GenericEntryPoint.COOP_ROOM),
                detectedCandidates = emptySet(),
            ),
            result,
        )
    }

    @Test
    fun missingTemplateResultIsUnavailableRatherThanAbsent() {
        val result = resolveGenericControlMatches(
            mapOf(
                GenericControl.ATTACK_BUTTON to VisionMatchResult.Found(
                    TemplateMatch(
                        x = 10,
                        y = 20,
                        width = 30,
                        height = 40,
                        confidence = 0.95,
                        scale = 1.0,
                        frameTimestampNanos = 1L,
                        frameWidth = 1080,
                        frameHeight = 2400,
                        frameRotation = 0,
                    ),
                ),
            ),
        )

        assertEquals(
            GenericStartResolution.Incomplete(
                unavailableControls = setOf(
                    GenericEntryPoint.COOP_ROOM,
                    GenericEntryPoint.LOOT_RESULTS,
                ),
                detectedCandidates = setOf(GenericEntryPoint.ACTIVE_COMBAT),
            ),
            result,
        )
    }
}
