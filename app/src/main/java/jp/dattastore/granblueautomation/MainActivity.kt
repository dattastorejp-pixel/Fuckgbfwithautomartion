package jp.dattastore.granblueautomation

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.projection.MediaProjectionManager
import android.provider.Settings
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import jp.dattastore.granblueautomation.capture.CaptureStatus
import jp.dattastore.granblueautomation.capture.ScreenCaptureService
import jp.dattastore.granblueautomation.input.AccessibilityInputService
import jp.dattastore.granblueautomation.input.AccessibilityServiceRegistry
import jp.dattastore.granblueautomation.ui.GranblueAutomationApp

class MainActivity : ComponentActivity() {
    private var captureStatus by mutableStateOf(CaptureStatus.IDLE)
    private var captureMessage by mutableStateOf("Screen capture has not been started.")
    private var accessibilityConnected by mutableStateOf(false)
    private var receiverRegistered = false

    private val capturePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val resultData = result.data
        if (result.resultCode == RESULT_OK && resultData != null) {
            captureStatus = CaptureStatus.STARTING
            captureMessage = "Starting the screen-capture service."
            val serviceIntent = Intent(this, ScreenCaptureService::class.java).apply {
                action = ScreenCaptureService.ACTION_START
                putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, resultData)
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(serviceIntent)
                } else {
                    startService(serviceIntent)
                }
            } catch (error: Exception) {
                captureStatus = CaptureStatus.ERROR
                captureMessage = "Could not start capture: ${error.javaClass.simpleName}"
            }
        } else {
            captureStatus = CaptureStatus.STOPPED
            captureMessage = "Screen-capture permission was not granted."
        }
    }

    private val captureStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ScreenCaptureService.ACTION_STATE_CHANGED -> updateCaptureState(
                    intent.getStringExtra(ScreenCaptureService.EXTRA_STATUS),
                    intent.getStringExtra(ScreenCaptureService.EXTRA_MESSAGE),
                )
                AccessibilityInputService.ACTION_STATE_CHANGED -> {
                    accessibilityConnected = intent.getBooleanExtra(
                        AccessibilityInputService.EXTRA_CONNECTED,
                        false,
                    )
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        refreshCaptureState()
        setContent {
            GranblueAutomationApp(
                captureStatus = captureStatus,
                captureMessage = captureMessage,
                accessibilityConnected = accessibilityConnected,
                onRequestScreenCapture = ::requestScreenCapture,
                onStopScreenCapture = ::stopScreenCapture,
                onOpenAccessibilitySettings = ::openAccessibilitySettings,
            )
        }
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter().apply {
            addAction(ScreenCaptureService.ACTION_STATE_CHANGED)
            addAction(AccessibilityInputService.ACTION_STATE_CHANGED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(captureStateReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(captureStateReceiver, filter)
        }
        receiverRegistered = true
        refreshCaptureState()
    }

    override fun onResume() {
        super.onResume()
        accessibilityConnected = AccessibilityServiceRegistry.isConnected
    }

    override fun onStop() {
        if (receiverRegistered) {
            unregisterReceiver(captureStateReceiver)
            receiverRegistered = false
        }
        super.onStop()
    }

    private fun requestScreenCapture() {
        val manager = getSystemService(MediaProjectionManager::class.java)
        capturePermissionLauncher.launch(manager.createScreenCaptureIntent())
    }

    private fun stopScreenCapture() {
        stopService(Intent(this, ScreenCaptureService::class.java))
        captureStatus = CaptureStatus.STOPPED
        captureMessage = "Stopping screen capture."
    }

    private fun openAccessibilitySettings() {
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    private fun refreshCaptureState() {
        val preferences = getSharedPreferences(
            ScreenCaptureService.PREFERENCES_NAME,
            MODE_PRIVATE,
        )
        val savedStatus = runCatching {
            CaptureStatus.valueOf(
                preferences.getString(
                    ScreenCaptureService.PREFERENCE_STATUS,
                    CaptureStatus.IDLE.name,
                ) ?: CaptureStatus.IDLE.name,
            )
        }.getOrDefault(CaptureStatus.IDLE)

        captureStatus = when {
            ScreenCaptureService.isRunning -> savedStatus
            savedStatus == CaptureStatus.ERROR || savedStatus == CaptureStatus.STOPPED -> savedStatus
            savedStatus == CaptureStatus.ACTIVE || savedStatus == CaptureStatus.STARTING -> CaptureStatus.STOPPED
            else -> CaptureStatus.IDLE
        }
        captureMessage = if (!ScreenCaptureService.isRunning &&
            (savedStatus == CaptureStatus.ACTIVE || savedStatus == CaptureStatus.STARTING)
        ) {
            "The previous capture session ended. Start a new session to capture again."
        } else {
            preferences.getString(
                ScreenCaptureService.PREFERENCE_MESSAGE,
                "Screen capture has not been started.",
            ) ?: "Screen capture has not been started."
        }
    }

    private fun updateCaptureState(statusName: String?, message: String?) {
        captureStatus = runCatching {
            CaptureStatus.valueOf(statusName ?: CaptureStatus.IDLE.name)
        }.getOrDefault(CaptureStatus.ERROR)
        captureMessage = message ?: "Screen-capture state changed."
    }
}
