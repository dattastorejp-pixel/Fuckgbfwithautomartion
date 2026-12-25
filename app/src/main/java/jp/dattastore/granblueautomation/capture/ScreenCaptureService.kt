package jp.dattastore.granblueautomation.capture

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Binder
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.os.IBinder
import android.view.WindowManager
import android.content.Context
import android.content.pm.ServiceInfo
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ClosedReceiveChannelException
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withContext
import jp.dattastore.granblueautomation.farming.generic.GenericControl
import jp.dattastore.granblueautomation.farming.generic.GenericStartResolution
import jp.dattastore.granblueautomation.farming.generic.GenericStartScreenDetector
import jp.dattastore.granblueautomation.farming.generic.toGenericControlTemplates
import jp.dattastore.granblueautomation.vision.MlKitOcrEngine
import jp.dattastore.granblueautomation.vision.OpenCvVisionEngine
import jp.dattastore.granblueautomation.vision.OcrResult
import jp.dattastore.granblueautomation.vision.TemplateAssetStore
import jp.dattastore.granblueautomation.vision.VisionPipeline
import jp.dattastore.granblueautomation.vision.VisionObservation

class ScreenCaptureService : Service() {
    inner class LocalBinder : Binder() {
        fun getService(): ScreenCaptureService = this@ScreenCaptureService
    }

    private val binder = LocalBinder()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val visionScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    @Volatile
    private var visionJob: Job? = null

    @Volatile
    private var frameChannel = newFrameChannel()

    private var projection: MediaProjection? = null
    private var projectionCallback: MediaProjection.Callback? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var callbackThread: HandlerThread? = null
    private var callbackHandler: Handler? = null
    private var captureWidth = 0
    private var captureHeight = 0
    private var densityDpi = 0
    private var pendingResize: Pair<Int, Int>? = null

    private val imageAvailableListener = ImageReader.OnImageAvailableListener { reader ->
        synchronized(this@ScreenCaptureService) {
            val image = try {
                reader.acquireLatestImage()
            } catch (_: IllegalStateException) {
                null
            } ?: return@OnImageAvailableListener

            try {
                val frameTimestampNanos = SystemClock.elapsedRealtimeNanos()
                val frameRotation = currentDisplayRotation()
                val bitmap = image.toBitmap()
                val frame = CapturedFrame(
                    bitmap = bitmap,
                    timestampNanos = frameTimestampNanos,
                    displayRotation = frameRotation,
                )
                val result = frameChannel.trySend(frame)
                if (result.isFailure && !bitmap.isRecycled) {
                    bitmap.recycle()
                }
            } catch (error: Exception) {
                publishStatus(CaptureStatus.ACTIVE, "Capture is active, but a frame could not be decoded: ${error.javaClass.simpleName}")
            } finally {
                image.close()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopCapture()
                return START_NOT_STICKY
            }

            ACTION_START -> startCapture(intent)
            ACTION_START_VISION_PREVIEW -> startVisionPreview()
            ACTION_STOP_VISION_PREVIEW -> {
                stopVisionPreview()
                if (projection == null) stopSelf()
            }
            else -> {
                publishStatus(CaptureStatus.ERROR, "Missing screen-capture start request.")
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    @Synchronized
    private fun startCapture(intent: Intent) {
        if (projection != null) {
            publishStatus(CaptureStatus.ACTIVE, "Screen capture is already active.")
            return
        }

        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Int.MIN_VALUE)
        val resultData = intent.readResultData()
        if (resultCode != Activity.RESULT_OK || resultData == null) {
            publishStatus(CaptureStatus.ERROR, "Screen-capture permission data was missing or invalid.")
            stopSelf()
            return
        }

        try {
            publishStatus(CaptureStatus.STARTING, "Starting screen capture.")
            startAsForegroundService()

            val manager = getSystemService(MediaProjectionManager::class.java)
            val activeProjection = manager.getMediaProjection(resultCode, resultData)
                ?: throw IllegalStateException("Android did not provide a MediaProjection session.")

            projection = activeProjection
            frameChannel = newFrameChannel()
            callbackThread = HandlerThread("GranblueCaptureCallbacks").also { it.start() }
            callbackHandler = Handler(callbackThread!!.looper)

            val (width, height) = initialDisplaySize()
            captureWidth = width
            captureHeight = height
            densityDpi = resources.displayMetrics.densityDpi
            imageReader = createImageReader(width, height)

            val callback = object : MediaProjection.Callback() {
                override fun onStop() {
                    mainHandler.post {
                        releaseCaptureResources(stopProjection = false)
                        publishStatus(CaptureStatus.STOPPED, "Screen capture was stopped by Android or the user.")
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    }
                }

                override fun onCapturedContentResize(width: Int, height: Int) {
                    if (width <= 0 || height <= 0) return
                    synchronized(this@ScreenCaptureService) {
                        if (virtualDisplay == null) {
                            pendingResize = width to height
                        } else {
                            resizeCapture(width, height)
                        }
                    }
                }
            }
            projectionCallback = callback

            // Register before createVirtualDisplay so no projection callback is missed.
            activeProjection.registerCallback(callback, callbackHandler)

            virtualDisplay = activeProjection.createVirtualDisplay(
                DISPLAY_NAME,
                width,
                height,
                densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                imageReader!!.surface,
                null,
                callbackHandler,
            ) ?: throw IllegalStateException("Android could not create the capture display.")

            pendingResize?.let { (pendingWidth, pendingHeight) ->
                pendingResize = null
                resizeCapture(pendingWidth, pendingHeight)
            }

            publishStatus(CaptureStatus.ACTIVE, "Screen capture is active. No game input is enabled.")
        } catch (error: Exception) {
            releaseCaptureResources(stopProjection = true)
            publishStatus(CaptureStatus.ERROR, "Screen capture failed: ${error.javaClass.simpleName}")
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun startAsForegroundService() {
        createNotificationChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            NOTIFICATION_CHANNEL_ID,
            "Screen capture",
            NotificationManager.IMPORTANCE_LOW,
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val stopIntent = Intent(this, ScreenCaptureService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            STOP_PENDING_INTENT_REQUEST,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, NOTIFICATION_CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        return builder
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle("Granblue Automation")
            .setContentText("Screen capture is active")
            .setCategory(Notification.CATEGORY_SERVICE)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop capture", stopPendingIntent)
            .build()
    }

    private fun createImageReader(width: Int, height: Int): ImageReader {
        return ImageReader.newInstance(
            width.coerceAtLeast(1),
            height.coerceAtLeast(1),
            PixelFormat.RGBA_8888,
            MAX_IMAGES,
        ).also { reader ->
            reader.setOnImageAvailableListener(imageAvailableListener, callbackHandler)
        }
    }

    @Synchronized
    private fun resizeCapture(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        if (width == captureWidth && height == captureHeight) return

        val newReader = createImageReader(width, height)
        val oldReader = imageReader
        imageReader = newReader
        captureWidth = width
        captureHeight = height

        virtualDisplay?.resize(width, height, densityDpi)
        virtualDisplay?.setSurface(newReader.surface)
        oldReader?.setOnImageAvailableListener(null, null)
        oldReader?.close()

        // A buffered frame from the previous dimensions must not reach vision.
        frameChannel.tryReceive().getOrNull()?.bitmap?.recycle()
    }

    /**
     * Waits for one fresh frame for at most [timeoutMillis]. The caller owns and must recycle
     * the returned Bitmap. This is a suspend function so frame waits need not block the UI.
     */
    suspend fun awaitNextFrame(timeoutMillis: Long = DEFAULT_FRAME_TIMEOUT_MS): CapturedFrame? {
        if (timeoutMillis <= 0L) return null
        return try {
            withTimeoutOrNull(timeoutMillis) {
                frameChannel.receive()
            }
        } catch (_: ClosedReceiveChannelException) {
            null
        }
    }

    private fun stopCapture() {
        stopVisionPreview()
        releaseCaptureResources(stopProjection = true)
        publishStatus(CaptureStatus.STOPPED, "Screen capture stopped.")
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    @Synchronized
    private fun releaseCaptureResources(stopProjection: Boolean) {
        stopVisionPreview()
        val activeProjection = projection
        val activeCallback = projectionCallback
        projection = null
        projectionCallback = null

        if (stopProjection && activeProjection != null) {
            try {
                if (activeCallback != null) activeProjection.unregisterCallback(activeCallback)
                activeProjection.stop()
            } catch (_: Exception) {
                // Cleanup continues even if Android has already invalidated the projection.
            }
        }

        virtualDisplay?.release()
        virtualDisplay = null

        imageReader?.setOnImageAvailableListener(null, null)
        imageReader?.close()
        imageReader = null

        frameChannel.close()
        callbackThread?.quitSafely()
        callbackThread = null
        callbackHandler = null
        pendingResize = null
        captureWidth = 0
        captureHeight = 0
        isRunning = false
    }

    @Synchronized
    private fun startVisionPreview() {
        if (projection == null) {
            publishVisionState("ERROR", "Start screen capture before recognition preview.")
            stopSelf()
            return
        }
        if (visionJob != null) {
            val message = if (visionJob?.isActive == true) {
                "Recognition preview is already running."
            } else {
                "Recognition preview is still stopping; wait before restarting."
            }
            publishVisionState(if (visionJob?.isActive == true) "ACTIVE" else "STOPPING", message)
            return
        }

        publishVisionState("STARTING", "Loading user templates and starting recognition preview.")
        visionJob = visionScope.launch {
            var catalog: jp.dattastore.granblueautomation.vision.TemplateCatalog? = null
            var terminalStatus = "STOPPED"
            var terminalMessage = "Recognition preview stopped."
            try {
                val report = withContext(Dispatchers.IO) {
                    TemplateAssetStore(this@ScreenCaptureService).load()
                }
                catalog = report.catalog
                val templates = report.catalog.toGenericControlTemplates()
                val startupMessage = buildString {
                    append("Recognition preview active.")
                    if (templates.size < GenericControl.entries.size) {
                        append(" Some Generic templates are missing; import them in the dashboard.")
                    }
                    if (report.issues.isNotEmpty()) {
                        append(" Catalog warnings: ")
                        append(report.issues.joinToString("; "))
                    }
                }

                val pipeline = VisionPipeline(
                    awaitFrame = { timeoutMillis -> awaitNextFrame(timeoutMillis) },
                    genericDetector = GenericStartScreenDetector(OpenCvVisionEngine()),
                    templates = templates,
                    ocrEngine = MlKitOcrEngine(),
                    onObservation = { observation -> publishVisionObservation(observation) },
                )
                publishVisionState("ACTIVE", startupMessage)
                pipeline.run()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                terminalStatus = "ERROR"
                terminalMessage = "Recognition preview failed: ${error.javaClass.simpleName}"
            } finally {
                catalog?.close()
                val completedJob = currentCoroutineContext()[Job]
                synchronized(this@ScreenCaptureService) {
                    if (visionJob === completedJob) visionJob = null
                }
                if (isRunning) {
                    publishVisionState(terminalStatus, terminalMessage)
                }
            }
        }
    }

    @Synchronized
    private fun stopVisionPreview() {
        val activeJob = visionJob ?: return
        if (activeJob.isActive) {
            activeJob.cancel()
            publishVisionState("STOPPING", "Stopping recognition preview.")
        }
    }

    private fun publishVisionObservation(observation: VisionObservation) {
        val genericState = when (val resolution = observation.genericScreen.resolution) {
            is GenericStartResolution.Recognized -> "Recognized ${resolution.entryPoint}"
            is GenericStartResolution.Ambiguous -> "Ambiguous ${resolution.candidates}"
            is GenericStartResolution.Incomplete -> "Incomplete; unavailable ${resolution.unavailableControls}"
            GenericStartResolution.Unknown -> "Unknown"
        }
        val ocrText = when (val result = observation.ocr) {
            is OcrResult.Success -> result.lines.joinToString("\n") { it.text }.take(MAX_OCR_PREVIEW_CHARS)
            is OcrResult.Failure -> result.reason
        }
        val lineCount = (observation.ocr as? OcrResult.Success)?.lines?.size ?: 0
        publishVisionState(
            "ACTIVE",
            "Generic: $genericState · OCR lines: $lineCount",
            ocrText,
        )
    }

    private fun publishVisionState(
        status: String,
        message: String,
        ocrText: String = "",
    ) {
        getSharedPreferences(VISION_PREFERENCES_NAME, MODE_PRIVATE)
            .edit()
            .putString(VISION_PREFERENCE_STATUS, status)
            .putString(VISION_PREFERENCE_MESSAGE, message)
            .putString(VISION_PREFERENCE_OCR_TEXT, ocrText)
            .apply()
        sendBroadcast(
            Intent(ACTION_VISION_STATE_CHANGED)
                .setPackage(packageName)
                .putExtra(EXTRA_VISION_STATUS, status)
                .putExtra(EXTRA_VISION_MESSAGE, message)
                .putExtra(EXTRA_VISION_OCR_TEXT, ocrText),
        )
    }

    private fun publishStatus(status: CaptureStatus, message: String) {
        isRunning = status == CaptureStatus.STARTING || status == CaptureStatus.ACTIVE
        getSharedPreferences(PREFERENCES_NAME, MODE_PRIVATE)
            .edit()
            .putString(PREFERENCE_STATUS, status.name)
            .putString(PREFERENCE_MESSAGE, message)
            .apply()

        sendBroadcast(
            Intent(ACTION_STATE_CHANGED)
                .setPackage(packageName)
                .putExtra(EXTRA_STATUS, status.name)
                .putExtra(EXTRA_MESSAGE, message),
        )
    }

    @Suppress("DEPRECATION")
    private fun Intent.readResultData(): Intent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            getParcelableExtra(EXTRA_RESULT_DATA)
        }
    }

    @Suppress("DEPRECATION")
    private fun initialDisplaySize(): Pair<Int, Int> {
        val windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.maximumWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            val metrics = android.util.DisplayMetrics()
            windowManager.defaultDisplay.getRealMetrics(metrics)
            metrics.widthPixels to metrics.heightPixels
        }
    }

    @Suppress("DEPRECATION")
    private fun currentDisplayRotation(): Int {
        val windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        return windowManager.defaultDisplay.rotation
    }

    private fun Image.toBitmap(): Bitmap {
        val plane = planes.firstOrNull()
            ?: throw IllegalStateException("The capture image had no pixel plane.")
        val pixelStride = plane.pixelStride
        if (pixelStride <= 0) throw IllegalStateException("The capture image had an invalid pixel stride.")

        val rowPadding = plane.rowStride - pixelStride * width
        val paddedWidth = width + (rowPadding / pixelStride)
        val paddedBitmap = Bitmap.createBitmap(paddedWidth, height, Bitmap.Config.ARGB_8888)
        val buffer = plane.buffer
        buffer.rewind()
        paddedBitmap.copyPixelsFromBuffer(buffer)

        return if (paddedWidth == width) {
            paddedBitmap
        } else {
            Bitmap.createBitmap(paddedBitmap, 0, 0, width, height).also {
                paddedBitmap.recycle()
            }
        }
    }

    override fun onDestroy() {
        stopVisionPreview()
        publishVisionState("STOPPED", "Capture service stopped; recognition preview is off.")
        visionScope.cancel()
        if (projection != null || imageReader != null || virtualDisplay != null) {
            releaseCaptureResources(stopProjection = true)
        } else {
            frameChannel.close()
            isRunning = false
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "jp.dattastore.granblueautomation.capture.START"
        const val ACTION_STOP = "jp.dattastore.granblueautomation.capture.STOP"
        const val ACTION_STATE_CHANGED = "jp.dattastore.granblueautomation.capture.STATE_CHANGED"
        const val ACTION_START_VISION_PREVIEW = "jp.dattastore.granblueautomation.capture.START_VISION_PREVIEW"
        const val ACTION_STOP_VISION_PREVIEW = "jp.dattastore.granblueautomation.capture.STOP_VISION_PREVIEW"
        const val ACTION_VISION_STATE_CHANGED = "jp.dattastore.granblueautomation.capture.VISION_STATE_CHANGED"
        const val EXTRA_RESULT_CODE = "capture_result_code"
        const val EXTRA_RESULT_DATA = "capture_result_data"
        const val EXTRA_STATUS = "capture_status"
        const val EXTRA_MESSAGE = "capture_message"
        const val EXTRA_VISION_STATUS = "vision_status"
        const val EXTRA_VISION_MESSAGE = "vision_message"
        const val EXTRA_VISION_OCR_TEXT = "vision_ocr_text"

        const val VISION_PREFERENCES_NAME = "vision_preview_state"
        const val VISION_PREFERENCE_STATUS = "status"
        const val VISION_PREFERENCE_MESSAGE = "message"
        const val VISION_PREFERENCE_OCR_TEXT = "ocr_text"

        const val PREFERENCES_NAME = "screen_capture_state"
        const val PREFERENCE_STATUS = "status"
        const val PREFERENCE_MESSAGE = "message"

        @Volatile
        var isRunning: Boolean = false
            private set

        private const val DISPLAY_NAME = "GranblueAutomationScreenCapture"
        private const val NOTIFICATION_CHANNEL_ID = "screen_capture"
        private const val NOTIFICATION_ID = 4101
        private const val STOP_PENDING_INTENT_REQUEST = 4102
        private const val MAX_IMAGES = 2
        private const val DEFAULT_FRAME_TIMEOUT_MS = 1_500L
        private const val MAX_OCR_PREVIEW_CHARS = 1_000

        private fun newFrameChannel(): Channel<CapturedFrame> {
            return Channel(
                capacity = Channel.CONFLATED,
                onUndeliveredElement = { frame ->
                    if (!frame.bitmap.isRecycled) frame.bitmap.recycle()
                },
            )
        }
    }
}
