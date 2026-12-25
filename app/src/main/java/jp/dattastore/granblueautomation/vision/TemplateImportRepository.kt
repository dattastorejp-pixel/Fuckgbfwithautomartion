package jp.dattastore.granblueautomation.vision

import android.content.ContentResolver
import android.graphics.BitmapFactory
import android.net.Uri

class TemplateImportRepository(
    private val contentResolver: ContentResolver,
    private val store: TemplateAssetStore,
) {
    fun importImage(
        uri: Uri,
        id: String,
        minConfidence: Double = OpenCvVisionEngine.DEFAULT_MIN_CONFIDENCE,
        searchRegion: VisionRegion? = null,
    ): Result<Unit> {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, bounds)
            } ?: return Result.failure(IllegalArgumentException("Selected image cannot be opened."))

            val width = bounds.outWidth
            val height = bounds.outHeight
            if (width <= 0 || height <= 0 ||
                width > MAX_TEMPLATE_DIMENSION ||
                height > MAX_TEMPLATE_DIMENSION ||
                width.toLong() * height.toLong() > MAX_TEMPLATE_PIXELS
            ) {
                return Result.failure(
                    IllegalArgumentException("Template image dimensions are invalid or exceed the size limit."),
                )
            }

            val bitmap = contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input)
            } ?: return Result.failure(IllegalArgumentException("Selected image could not be decoded."))

            try {
                store.save(
                    id = id,
                    bitmap = bitmap,
                    minConfidence = minConfidence,
                    searchRegion = searchRegion,
                )
            } finally {
                if (!bitmap.isRecycled) bitmap.recycle()
            }
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    companion object {
        private const val MAX_TEMPLATE_DIMENSION = 4_096
        private const val MAX_TEMPLATE_PIXELS = 16_000_000L
    }
}
