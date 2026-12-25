package jp.dattastore.granblueautomation.vision

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

data class TemplateCatalogLoadReport(
    val catalog: TemplateCatalog,
    val issues: List<String>,
)

class TemplateCatalog internal constructor(
    private val templates: Map<String, VisionTemplate>,
) : AutoCloseable {
    operator fun get(id: String): VisionTemplate? = templates[id]

    fun ids(): Set<String> = templates.keys

    fun asMap(): Map<String, VisionTemplate> = templates

    override fun close() {
        templates.values.forEach { template ->
            if (!template.bitmap.isRecycled) template.bitmap.recycle()
        }
    }
}

/**
 * Stores user-supplied template crops in app-private storage. No upstream game assets are bundled.
 * The caller supplies a cropped Bitmap and owns that input Bitmap.
 */
class TemplateAssetStore(context: Context) {
    private val directory = File(context.applicationContext.filesDir, DIRECTORY_NAME)
    private val manifestFile = File(directory, MANIFEST_NAME)

    @Synchronized
    fun save(
        id: String,
        bitmap: Bitmap,
        minConfidence: Double = OpenCvVisionEngine.DEFAULT_MIN_CONFIDENCE,
        searchRegion: VisionRegion? = null,
    ): Result<Unit> {
        if (!isValidId(id)) return Result.failure(IllegalArgumentException("Invalid template id."))
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
            return Result.failure(IllegalArgumentException("Template Bitmap is unavailable."))
        }
        if (!minConfidence.isFinite() || minConfidence !in 0.0..1.0) {
            return Result.failure(IllegalArgumentException("Confidence must be between 0 and 1."))
        }
        if (searchRegion != null && (searchRegion.width <= 0 || searchRegion.height <= 0)) {
            return Result.failure(IllegalArgumentException("Search region dimensions must be positive."))
        }
        if (!directory.exists() && !directory.mkdirs()) {
            return Result.failure(IllegalStateException("Could not create the template directory."))
        }

        val targetFile = File(directory, "$id.png")
        val temporaryImage = File(directory, "$id.png.tmp")
        return try {
            FileOutputStream(temporaryImage).use { output ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                    throw IllegalStateException("Bitmap could not be encoded as PNG.")
                }
                output.fd.sync()
            }
            if (!temporaryImage.renameTo(targetFile)) {
                throw IllegalStateException("Could not commit the template image.")
            }

            val root = readManifestOrEmpty()
            val entries = root.optJSONObject(TEMPLATES_KEY) ?: JSONObject()
            val entry = JSONObject().put(CONFIDENCE_KEY, minConfidence)
            searchRegion?.let { region ->
                entry.put(
                    REGION_KEY,
                    JSONObject()
                        .put("x", region.x)
                        .put("y", region.y)
                        .put("width", region.width)
                        .put("height", region.height),
                )
            }
            entries.put(id, entry)
            root.put(VERSION_KEY, SCHEMA_VERSION)
            root.put(TEMPLATES_KEY, entries)
            writeManifest(root)
            Result.success(Unit)
        } catch (error: Exception) {
            temporaryImage.delete()
            Result.failure(error)
        }
    }

    @Synchronized
    fun load(): TemplateCatalogLoadReport {
        if (!manifestFile.exists()) return TemplateCatalogLoadReport(TemplateCatalog(emptyMap()), emptyList())

        val loaded = linkedMapOf<String, VisionTemplate>()
        val issues = mutableListOf<String>()
        try {
            val root = JSONObject(manifestFile.readText())
            if (root.optInt(VERSION_KEY, -1) != SCHEMA_VERSION) {
                return TemplateCatalogLoadReport(
                    TemplateCatalog(emptyMap()),
                    listOf("Unsupported template catalog schema version."),
                )
            }

            val entries = root.optJSONObject(TEMPLATES_KEY)
                ?: return TemplateCatalogLoadReport(TemplateCatalog(emptyMap()), listOf("Template catalog has no entries object."))

            val keys = entries.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                if (!isValidId(id)) {
                    issues += "Skipped invalid template id: $id"
                    continue
                }

                val entry = entries.optJSONObject(id)
                if (entry == null) {
                    issues += "Skipped malformed template entry: $id"
                    continue
                }

                val confidence = entry.optDouble(CONFIDENCE_KEY, Double.NaN)
                if (!confidence.isFinite() || confidence !in 0.0..1.0) {
                    issues += "Skipped $id: invalid confidence threshold."
                    continue
                }

                val imageFile = File(directory, "$id.png")
                val bitmap = BitmapFactory.decodeFile(imageFile.absolutePath)
                if (bitmap == null) {
                    issues += "Skipped $id: template image is missing or unreadable."
                    continue
                }

                val regionJson = entry.optJSONObject(REGION_KEY)
                val region = regionJson?.let {
                    VisionRegion(
                        x = it.optInt("x", 0),
                        y = it.optInt("y", 0),
                        width = it.optInt("width", 0),
                        height = it.optInt("height", 0),
                    )
                }
                if (region != null && (region.width <= 0 || region.height <= 0)) {
                    bitmap.recycle()
                    issues += "Skipped $id: search region dimensions are invalid."
                    continue
                }

                loaded[id] = VisionTemplate(
                    bitmap = bitmap,
                    region = region,
                    minConfidence = confidence,
                )
            }
        } catch (error: Exception) {
            issues += "Could not read template catalog: ${error.javaClass.simpleName}"
        }

        return TemplateCatalogLoadReport(TemplateCatalog(loaded), issues)
    }

    @Synchronized
    fun remove(id: String): Result<Unit> {
        if (!isValidId(id)) return Result.failure(IllegalArgumentException("Invalid template id."))
        if (!manifestFile.exists()) return Result.success(Unit)

        return try {
            val root = readManifestOrEmpty()
            val entries = root.optJSONObject(TEMPLATES_KEY) ?: JSONObject()
            entries.remove(id)
            root.put(VERSION_KEY, SCHEMA_VERSION)
            root.put(TEMPLATES_KEY, entries)
            writeManifest(root)
            File(directory, "$id.png").delete()
            Result.success(Unit)
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    private fun readManifestOrEmpty(): JSONObject {
        if (!manifestFile.exists()) return JSONObject()
        return JSONObject(manifestFile.readText())
    }

    private fun writeManifest(root: JSONObject) {
        val temporary = File(directory, "$MANIFEST_NAME.tmp")
        FileOutputStream(temporary).use { output ->
            output.write(root.toString(2).toByteArray(Charsets.UTF_8))
            output.flush()
            output.fd.sync()
        }
        if (!temporary.renameTo(manifestFile)) {
            throw IllegalStateException("Could not commit template catalog manifest.")
        }
    }

    private fun isValidId(id: String): Boolean = TEMPLATE_ID.matches(id)

    companion object {
        private const val DIRECTORY_NAME = "vision-templates"
        private const val MANIFEST_NAME = "catalog.json"
        private const val SCHEMA_VERSION = 1
        private const val VERSION_KEY = "version"
        private const val TEMPLATES_KEY = "templates"
        private const val CONFIDENCE_KEY = "minConfidence"
        private const val REGION_KEY = "searchRegion"
        private val TEMPLATE_ID = Regex("^[a-z0-9][a-z0-9_.-]{0,63}$")
    }
}
