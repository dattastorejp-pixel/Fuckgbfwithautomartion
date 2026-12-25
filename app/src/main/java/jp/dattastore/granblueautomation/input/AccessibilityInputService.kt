package jp.dattastore.granblueautomation.input

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.graphics.Path
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlinx.coroutines.sync.Mutex

sealed interface InputResult {
    data object Completed : InputResult
    data object Cancelled : InputResult
    data object TimedOut : InputResult
    data class Rejected(val reason: String) : InputResult
}

class AccessibilityInputService : AccessibilityService() {
    @Volatile
    var isConnected: Boolean = false
        private set

    private val mainHandler = Handler(Looper.getMainLooper())
    private val gestureMutex = Mutex()

    override fun onServiceConnected() {
        super.onServiceConnected()
        isConnected = true
        AccessibilityServiceRegistry.attach(this)
        publishConnectionState()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Screen understanding comes from MediaProjection + vision, not the accessibility tree.
    }

    override fun onInterrupt() {
        // No ongoing accessibility feedback is used.
    }

    override fun onUnbind(intent: Intent?): Boolean {
        isConnected = false
        AccessibilityServiceRegistry.detach(this)
        publishConnectionState()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        isConnected = false
        AccessibilityServiceRegistry.detach(this)
        publishConnectionState()
        super.onDestroy()
    }

    suspend fun tap(
        target: InputTarget,
        timeoutMillis: Long = DEFAULT_GESTURE_TIMEOUT_MS,
    ): InputResult {
        val path = Path().apply {
            moveTo(target.point.x.toFloat(), target.point.y.toFloat())
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, TAP_DURATION_MS))
            .build()
        return dispatch(
            gesture = gesture,
            points = listOf(target.point),
            frameTimestampNanos = target.frameTimestampNanos,
            frameWidth = target.frameWidth,
            frameHeight = target.frameHeight,
            frameRotation = target.frameRotation,
            timeoutMillis = timeoutMillis,
        )
    }

    suspend fun swipe(
        target: SwipeTarget,
        timeoutMillis: Long = DEFAULT_GESTURE_TIMEOUT_MS,
    ): InputResult {
        val path = Path().apply {
            moveTo(target.start.x.toFloat(), target.start.y.toFloat())
            lineTo(target.end.x.toFloat(), target.end.y.toFloat())
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, SWIPE_DURATION_MS))
            .build()
        return dispatch(
            gesture = gesture,
            points = listOf(target.start, target.end),
            frameTimestampNanos = target.frameTimestampNanos,
            frameWidth = target.frameWidth,
            frameHeight = target.frameHeight,
            frameRotation = target.frameRotation,
            timeoutMillis = timeoutMillis,
        )
    }

    private suspend fun dispatch(
        gesture: GestureDescription,
        points: List<ScreenPoint>,
        frameTimestampNanos: Long,
        frameWidth: Int,
        frameHeight: Int,
        frameRotation: Int,
        timeoutMillis: Long,
    ): InputResult {
        if (timeoutMillis <= 0L) {
            return InputResult.Rejected("Gesture timeout must be positive.")
        }

        val result = withTimeoutOrNull(timeoutMillis) {
            gestureMutex.lock()
            try {
                if (!isConnected) {
                    return@withTimeoutOrNull InputResult.Rejected("Accessibility service is disconnected.")
                }

                val display = currentDisplayState()
                val now = SystemClock.elapsedRealtimeNanos()
                for (point in points) {
                    val validation = validateInputTarget(
                        point = point,
                        frameTimestampNanos = frameTimestampNanos,
                        frameWidth = frameWidth,
                        frameHeight = frameHeight,
                        frameRotation = frameRotation,
                        nowElapsedRealtimeNanos = now,
                        screenWidth = display.width,
                        screenHeight = display.height,
                        currentDisplayRotation = display.rotation,
                    )
                    if (validation is InputTargetValidation.Invalid) {
                        return@withTimeoutOrNull InputResult.Rejected(validation.reason)
                    }
                }

                suspendCancellableCoroutine<InputResult> { continuation ->
                    mainHandler.post {
                        if (!continuation.isActive) return@post
                        if (!isConnected) {
                            continuation.resume(
                                InputResult.Rejected("Accessibility service disconnected before dispatch."),
                            )
                            return@post
                        }

                        val accepted = dispatchGesture(
                            gesture,
                            object : GestureResultCallback() {
                                override fun onCompleted(gestureDescription: GestureDescription?) {
                                    if (continuation.isActive) continuation.resume(InputResult.Completed)
                                }

                                override fun onCancelled(gestureDescription: GestureDescription?) {
                                    if (continuation.isActive) continuation.resume(InputResult.Cancelled)
                                }
                            },
                            mainHandler,
                        )
                        if (!accepted && continuation.isActive) {
                            continuation.resume(InputResult.Rejected("Android rejected the gesture request."))
                        }
                    }
                }
            } finally {
                gestureMutex.unlock()
            }
        }
        return result ?: InputResult.TimedOut
    }

    @Suppress("DEPRECATION")
    private fun currentDisplayState(): CurrentDisplayState {
        val windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val (width, height) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.maximumWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            val metrics = android.util.DisplayMetrics()
            windowManager.defaultDisplay.getRealMetrics(metrics)
            metrics.widthPixels to metrics.heightPixels
        }
        return CurrentDisplayState(width, height, windowManager.defaultDisplay.rotation)
    }

    private data class CurrentDisplayState(
        val width: Int,
        val height: Int,
        val rotation: Int,
    )

    private fun publishConnectionState() {
        sendBroadcast(
            Intent(ACTION_STATE_CHANGED)
                .setPackage(packageName)
                .putExtra(EXTRA_CONNECTED, isConnected),
        )
    }

    companion object {
        const val ACTION_STATE_CHANGED = "jp.dattastore.granblueautomation.input.ACCESSIBILITY_STATE_CHANGED"
        const val EXTRA_CONNECTED = "accessibility_connected"

        private const val TAP_DURATION_MS = 80L
        private const val SWIPE_DURATION_MS = 350L
        private const val DEFAULT_GESTURE_TIMEOUT_MS = 1_500L
    }
}
