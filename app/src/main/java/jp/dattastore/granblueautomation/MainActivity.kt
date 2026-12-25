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
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import jp.dattastore.granblueautomation.capture.CaptureStatus
import jp.dattastore.granblueautomation.capture.ScreenCaptureService
import jp.dattastore.granblueautomation.input.AccessibilityInputService
import jp.dattastore.granblueautomation.input.AccessibilityServiceRegistry
import jp.dattastore.granblueautomation.ui.GranblueAutomationApp
import jp.dattastore.granblueautomation.vision.TemplateAssetStore
import jp.dattastore.granblueautomation.vision.TemplateImportRepository

class MainActivity : ComponentActivity() {
    private var captureStatus by mutableStateOf(CaptureStatus.IDLE)
    private var captureMessage by mutableStateOf("Screen capture has not been started.")
    private var accessibilityConnected by mutableStateOf(false)
    private var importedTemplateIds by mutableStateOf<Set<String>>(emptySet())
    private var templateMessage by mutableStateOf("No user templates imported yet.")
    private var visionPreviewStatus by mutableStateOf("STOPPED")
    private var visionPreviewMessage by mutableStateOf("Recognition preview is off.")
    private var visionOcrText by mutableStateOf("")
    private var selectedTemplateId: String? = null
    private var receiverRegistered = false
    private lateinit var templateAssetStore: TemplateAssetStore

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

    private val templatePickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val templateId = selectedTemplateId
        selectedTemplateId = null
        if (uri == null || templateId == null) {
            templateMessage = "Template import cancelled."
        } else {
            lifecycleScope.launch {
                templateMessage = "Importing $templateId..."
                val result = withContext(Dispatchers.IO) {
                    TemplateImportRepository(contentResolver, templateAssetStore)
                        .importImage(uri, templateId)
                }
                if (result.isSuccess) {
                    importedTemplateIds = importedTemplateIds + templateId
                    templateMessage = "Imported $templateId. The image is stored privately on this device."
                } else {
                    templateMessage = "Import failed: ${result.exceptionOrNull()?.message ?: "unknown error"}"
                }
            }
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
                ScreenCaptureService.ACTION_VISION_STATE_CHANGED -> {
                    visionPreviewStatus = intent.getStringExtra(ScreenCaptureService.EXTRA_VISION_STATUS)
                        ?: "ERROR"
                    visionPreviewMessage = intent.getStringExtra(ScreenCaptureService.EXTRA_VISION_MESSAGE)
                        ?: "Recognition preview state changed."
                    visionOcrText = intent.getStringExtra(ScreenCaptureService.EXTRA_VISION_OCR_TEXT) ?: ""
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        templateAssetStore = TemplateAssetStore(this)
        refreshTemplateCatalog()
        refreshCaptureState()
        refreshVisionState()
        setContent {
            GranblueAutomationApp(
                captureStatus = captureStatus,
                captureMessage = captureMessage,
                accessibilityConnected = accessibilityConnected,
                importedTemplateIds = importedTemplateIds,
                templateMessage = templateMessage,
                visionPreviewStatus = visionPreviewStatus,
                visionPreviewMessage = visionPreviewMessage,
                visionOcrText = visionOcrText,
                onImportTemplate = ::openTemplatePicker,
                onStartVisionPreview = ::startVisionPreview,
                onStopVisionPreview = ::stopVisionPreview,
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
            addAction(ScreenCaptureService.ACTION_VISION_STATE_CHANGED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(captureStateReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(captureStateReceiver, filter)
        }
        receiverRegistered = true
        refreshCaptureState()
        refreshVisionState()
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

    private fun openTemplatePicker(templateId: String) {
        selectedTemplateId = templateId
        templatePickerLauncher.launch(arrayOf("image/*"))
    }

    private fun refreshTemplateCatalog() {
        val report = templateAssetStore.load()
        importedTemplateIds = report.catalog.ids()
        report.catalog.close()
        templateMessage = report.issues.takeIf { it.isNotEmpty() }?.joinToString("; ")
            ?: if (importedTemplateIds.isEmpty()) {
                "No user templates imported yet. Import tightly cropped controls to enable screen detection."
            } else {
                "Loaded ${importedTemplateIds.size} user template(s) from private app storage."
            }
    }

    private fun startVisionPreview() {
        if (!ScreenCaptureService.isRunning) {
            visionPreviewStatus = "ERROR"
            visionPreviewMessage = "Enable screen capture before starting recognition preview."
            return
        }
        try {
            startService(
                Intent(this, ScreenCaptureService::class.java).apply {
                    action = ScreenCaptureService.ACTION_START_VISION_PREVIEW
                },
            )
            visionPreviewStatus = "STARTING"
            visionPreviewMessage = "Starting recognition preview."
        } catch (error: Exception) {
            visionPreviewStatus = "ERROR"
            visionPreviewMessage = "Could not start recognition: ${error.javaClass.simpleName}"
        }
    }

    private fun stopVisionPreview() {
        try {
            startService(
                Intent(this, ScreenCaptureService::class.java).apply {
                    action = ScreenCaptureService.ACTION_STOP_VISION_PREVIEW
                },
            )
            visionPreviewStatus = "STOPPING"
            visionPreviewMessage = "Stopping recognition preview."
        } catch (error: Exception) {
            visionPreviewStatus = "ERROR"
            visionPreviewMessage = "Could not stop recognition: ${error.javaClass.simpleName}"
        }
    }

    private fun refreshVisionState() {
        val preferences = getSharedPreferences(
            ScreenCaptureService.VISION_PREFERENCES_NAME,
            MODE_PRIVATE,
        )
        val savedStatus = preferences.getString(
            ScreenCaptureService.VISION_PREFERENCE_STATUS,
            "STOPPED",
        ) ?: "STOPPED"
        visionPreviewStatus = if (!ScreenCaptureService.isRunning &&
            savedStatus in setOf("ACTIVE", "STARTING", "STOPPING")
        ) {
            "STOPPED"
        } else {
            savedStatus
        }
        visionPreviewMessage = preferences.getString(
            ScreenCaptureService.VISION_PREFERENCE_MESSAGE,
            "Recognition preview is off.",
        ) ?: "Recognition preview is off."
        visionOcrText = preferences.getString(
            ScreenCaptureService.VISION_PREFERENCE_OCR_TEXT,
            "",
        ) ?: ""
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
        if (captureStatus == CaptureStatus.STOPPED || captureStatus == CaptureStatus.ERROR) {
            visionPreviewStatus = "STOPPED"
            visionPreviewMessage = "Screen capture ended; recognition preview is off."
            visionOcrText = ""
        }
    }
}
