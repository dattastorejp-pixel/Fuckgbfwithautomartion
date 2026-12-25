package jp.dattastore.granblueautomation.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import jp.dattastore.granblueautomation.capture.CaptureStatus
import jp.dattastore.granblueautomation.core.state.AutomationPhase

@Composable
fun GranblueAutomationApp(
    captureStatus: CaptureStatus,
    captureMessage: String,
    accessibilityConnected: Boolean,
    importedTemplateIds: Set<String>,
    templateMessage: String,
    visionPreviewStatus: String,
    visionPreviewMessage: String,
    visionOcrText: String,
    onImportTemplate: (String) -> Unit,
    onStartVisionPreview: () -> Unit,
    onStopVisionPreview: () -> Unit,
    onRequestScreenCapture: () -> Unit,
    onStopScreenCapture: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
) {
    MaterialTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            DashboardScreen(
                captureStatus = captureStatus,
                captureMessage = captureMessage,
                accessibilityConnected = accessibilityConnected,
                importedTemplateIds = importedTemplateIds,
                templateMessage = templateMessage,
                visionPreviewStatus = visionPreviewStatus,
                visionPreviewMessage = visionPreviewMessage,
                visionOcrText = visionOcrText,
                onImportTemplate = onImportTemplate,
                onStartVisionPreview = onStartVisionPreview,
                onStopVisionPreview = onStopVisionPreview,
                onRequestScreenCapture = onRequestScreenCapture,
                onStopScreenCapture = onStopScreenCapture,
                onOpenAccessibilitySettings = onOpenAccessibilitySettings,
            )
        }
    }
}

@Composable
private fun DashboardScreen(
    captureStatus: CaptureStatus,
    captureMessage: String,
    accessibilityConnected: Boolean,
    importedTemplateIds: Set<String>,
    templateMessage: String,
    visionPreviewStatus: String,
    visionPreviewMessage: String,
    visionOcrText: String,
    onImportTemplate: (String) -> Unit,
    onStartVisionPreview: () -> Unit,
    onStopVisionPreview: () -> Unit,
    onRequestScreenCapture: () -> Unit,
    onStopScreenCapture: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
) {
    val captureActive = captureStatus == CaptureStatus.ACTIVE ||
        captureStatus == CaptureStatus.STARTING

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Granblue Automation",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Native Android edition",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Automation status", style = MaterialTheme.typography.titleMedium)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = AutomationPhase.IDLE.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Automation engine not connected",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = "Farming remains disabled until calibrated screen-state recognition and a concrete " +
                        "game-control coordinator are connected.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {}, enabled = false) {
                        Text("Start")
                    }
                    OutlinedButton(onClick = {}, enabled = false) {
                        Text("Stop")
                    }
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Screen capture", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = captureStatus.name.replace('_', ' '),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(captureMessage, style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onRequestScreenCapture,
                        enabled = !captureActive,
                    ) {
                        Text(if (captureStatus == CaptureStatus.ERROR) "Try again" else "Enable capture")
                    }
                    OutlinedButton(
                        onClick = onStopScreenCapture,
                        enabled = captureActive,
                    ) {
                        Text("Stop capture")
                    }
                }
                Text(
                    text = "Recognition preview can inspect captured frames; it does not tap or control the game.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Accessibility input", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = if (accessibilityConnected) "CONNECTED" else "NOT CONNECTED",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (accessibilityConnected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                Text(
                    text = "This service can perform validated taps and swipes only. " +
                        "It does not read the accessibility view hierarchy.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedButton(onClick = onOpenAccessibilitySettings) {
                    Text("Open accessibility settings")
                }
            }
        }

        TemplateManagerCard(
            importedTemplateIds = importedTemplateIds,
            message = templateMessage,
            onImportTemplate = onImportTemplate,
        )

        RecognitionPreviewCard(
            captureActive = captureActive,
            status = visionPreviewStatus,
            message = visionPreviewMessage,
            ocrText = visionOcrText,
            onStart = onStartVisionPreview,
            onStop = onStopVisionPreview,
        )

        Text("First-release modules", style = MaterialTheme.typography.titleLarge)
        FeatureCard(
            title = "Farming",
            description = "Quest, Raid, Coop, Events, Arcarum, and the other legacy farming modes.",
            status = "Generic state machine build-verified; visual action port pending",
        )
        FeatureCard(
            title = "Combat scripts",
            description = "Typed commands, validation, character skills, summons, targeting, and turn flow.",
            status = "Parser and gated interpreter build-verified; game-control port pending",
        )
        FeatureCard(
            title = "Vision and input",
            description = "OpenCV recognition, OCR, screen-state classification, calibration, and validated gestures.",
            status = "OpenCV and OCR build-verified; template calibration pending",
        )
        FeatureCard(
            title = "Diagnostics",
            description = "Run history, structured logs, screenshots, and failure explanations.",
            status = "Not implemented",
        )

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Development build · 0.1.0",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}


@Composable
private fun TemplateManagerCard(
    importedTemplateIds: Set<String>,
    message: String,
    onImportTemplate: (String) -> Unit,
) {
    val templates = listOf(
        GenericTemplateRow("generic.attack", "Attack button"),
        GenericTemplateRow("generic.coop_start", "Coop Start button"),
        GenericTemplateRow("generic.play_again", "Play Again button"),
    )

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Generic screen templates", style = MaterialTheme.typography.titleMedium)
            Text(message, style = MaterialTheme.typography.bodySmall)
            templates.forEach { template ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(template.label, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = if (template.id in importedTemplateIds) "IMPORTED" else "MISSING",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (template.id in importedTemplateIds) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    OutlinedButton(onClick = { onImportTemplate(template.id) }) {
                        Text(if (template.id in importedTemplateIds) "Replace" else "Import")
                    }
                }
            }
            Text(
                "Import tightly cropped control images. Crop them before selecting; " +
                    "the app does not generate or copy game assets.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private data class GenericTemplateRow(
    val id: String,
    val label: String,
)


@Composable
private fun RecognitionPreviewCard(
    captureActive: Boolean,
    status: String,
    message: String,
    ocrText: String,
    onStart: () -> Unit,
    onStop: () -> Unit,
) {
    val previewActive = status == "ACTIVE" || status == "STARTING" || status == "STOPPING"
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Recognition preview", style = MaterialTheme.typography.titleMedium)
            Text(status, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(message, style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onStart,
                    enabled = captureActive && !previewActive,
                ) {
                    Text("Start preview")
                }
                OutlinedButton(
                    onClick = onStop,
                    enabled = status == "ACTIVE" || status == "STARTING",
                ) {
                    Text("Stop preview")
                }
            }
            Text("OCR output", style = MaterialTheme.typography.labelLarge)
            Text(
                text = ocrText.ifBlank { "No OCR text received yet." },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 8,
            )
            Text(
                "Recognition runs inside the capture service. It does not tap or control the game.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FeatureCard(
    title: String,
    description: String,
    status: String,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(description, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = status,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
