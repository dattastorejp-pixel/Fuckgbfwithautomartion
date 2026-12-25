package jp.dattastore.granblueautomation.vision

import jp.dattastore.granblueautomation.capture.CapturedFrame
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.Rect as CvRect
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.roundToInt

class OpenCvVisionEngine {
    fun findBestMatch(
        frame: CapturedFrame,
        template: android.graphics.Bitmap,
        searchRegion: VisionRegion? = null,
        minConfidence: Double = DEFAULT_MIN_CONFIDENCE,
        scaleFactors: List<Double> = DEFAULT_SCALE_FACTORS,
    ): VisionMatchResult {
        if (OpenCvRuntime.status != OpenCvStatus.READY) {
            return VisionMatchResult.Failure(
                OpenCvRuntime.failureReason ?: "OpenCV has not been initialized.",
            )
        }
        if (frame.bitmap.isRecycled || template.isRecycled) {
            return VisionMatchResult.Failure("Source frame or template Bitmap has been recycled.")
        }
        if (!minConfidence.isFinite() || minConfidence !in 0.0..1.0) {
            return VisionMatchResult.Failure("Confidence threshold must be between 0 and 1.")
        }
        if (scaleFactors.isEmpty() || scaleFactors.any { !it.isFinite() || it <= 0.0 }) {
            return VisionMatchResult.Failure("Scale factors must be a non-empty list of positive finite values.")
        }

        val sourceRgba = Mat()
        val templateRgba = Mat()
        val sourceGray = Mat()
        val templateGray = Mat()
        var searchView: Mat? = null

        try {
            Utils.bitmapToMat(frame.bitmap, sourceRgba)
            Utils.bitmapToMat(template, templateRgba)
            Imgproc.cvtColor(sourceRgba, sourceGray, Imgproc.COLOR_RGBA2GRAY)
            Imgproc.cvtColor(templateRgba, templateGray, Imgproc.COLOR_RGBA2GRAY)

            val region = searchRegion?.resolve(sourceGray.cols(), sourceGray.rows())
                ?: if (searchRegion == null) {
                    PixelRect(0, 0, sourceGray.cols(), sourceGray.rows())
                } else {
                    return VisionMatchResult.Failure("Search region does not intersect the screenshot.")
                }

            val searchMat = sourceGray.submat(
                CvRect(region.x, region.y, region.width, region.height),
            )
            searchView = searchMat

            var bestMatch: TemplateMatch? = null
            for (scale in scaleFactors.distinct().sorted()) {
                val scaledWidth = (templateGray.cols() * scale).roundToInt()
                val scaledHeight = (templateGray.rows() * scale).roundToInt()
                if (scaledWidth <= 0 || scaledHeight <= 0) continue
                if (scaledWidth > searchMat.cols() || scaledHeight > searchMat.rows()) continue

                val resizedTemplate = Mat()
                val response = Mat()
                try {
                    val interpolation = if (scale < 1.0) Imgproc.INTER_AREA else Imgproc.INTER_CUBIC
                    Imgproc.resize(
                        templateGray,
                        resizedTemplate,
                        Size(scaledWidth.toDouble(), scaledHeight.toDouble()),
                        0.0,
                        0.0,
                        interpolation,
                    )
                    Imgproc.matchTemplate(
                        searchMat,
                        resizedTemplate,
                        response,
                        Imgproc.TM_CCOEFF_NORMED,
                    )

                    val extrema = Core.minMaxLoc(response)
                    if (extrema.maxVal.isFinite() && extrema.maxVal >= minConfidence) {
                        val candidate = TemplateMatch(
                            x = region.x + extrema.maxLoc.x.roundToInt(),
                            y = region.y + extrema.maxLoc.y.roundToInt(),
                            width = scaledWidth,
                            height = scaledHeight,
                            confidence = extrema.maxVal,
                            scale = scale,
                            frameTimestampNanos = frame.timestampNanos,
                            frameWidth = frame.width,
                            frameHeight = frame.height,
                            frameRotation = frame.displayRotation,
                        )
                        if (bestMatch == null || candidate.confidence > bestMatch.confidence) {
                            bestMatch = candidate
                        }
                    }
                } finally {
                    resizedTemplate.release()
                    response.release()
                }
            }

            return bestMatch?.let { VisionMatchResult.Found(it) } ?: VisionMatchResult.NotFound
        } catch (error: LinkageError) {
            return VisionMatchResult.Failure("OpenCV native call failed: ${error.javaClass.simpleName}")
        } catch (error: Exception) {
            return VisionMatchResult.Failure("Template matching failed: ${error.javaClass.simpleName}")
        } finally {
            searchView?.release()
            sourceRgba.release()
            templateRgba.release()
            sourceGray.release()
            templateGray.release()
        }
    }

    companion object {
        // Provisional starting values; tune against representative, permission-cleared screenshots.
        const val DEFAULT_MIN_CONFIDENCE = 0.85
        val DEFAULT_SCALE_FACTORS = listOf(0.90, 0.95, 1.0, 1.05, 1.10)
    }
}
