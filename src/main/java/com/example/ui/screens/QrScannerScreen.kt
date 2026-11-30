package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.SyncProblem
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.local.DefaultEventConstants
import com.example.data.repository.QrVerificationOutcome
import com.example.service.DateTimeUtils
import com.example.ui.theme.LocalMotionEnabled
import com.example.ui.theme.LuxuryChampagne
import com.example.ui.theme.LuxuryCharcoalInk
import com.example.ui.theme.LuxuryCritical
import com.example.ui.theme.LuxuryGoldInk
import com.example.ui.theme.LuxuryHairline
import com.example.ui.theme.LuxuryMidnightNavy
import com.example.ui.theme.LuxuryMutedGold
import com.example.ui.theme.LuxuryOnNavyIvory
import com.example.ui.theme.LuxuryPorcelain
import com.example.ui.theme.LuxurySecondaryInk
import com.example.ui.theme.LuxuryStoneGrey
import com.example.ui.theme.LuxuryStoneSurface
import com.example.ui.theme.LuxurySuccess
import com.example.ui.theme.LuxuryWarning
import com.example.ui.theme.SovereignCard
import com.example.ui.theme.SovereignPrimaryButton
import com.example.ui.theme.SovereignSecondaryButton
import com.example.ui.theme.SovereignTextField
import com.example.ui.theme.StatusPill
import com.example.ui.viewmodel.GatherDeskUiState
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode

@Composable
fun QrScannerScreen(
    state: GatherDeskUiState,
    onVerifyCode: (String) -> Unit,
    onClearOutcome: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val motionEnabled = LocalMotionEnabled.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    var torchEnabled by remember { mutableStateOf(false) }
    var useFrontCamera by remember { mutableStateOf(false) }
    var cameraBindError by remember { mutableStateOf<String?>(null) }
    var manualCodeInput by remember { mutableStateOf("") }
    var lastScanToken by remember { mutableStateOf("") }
    var lastScanAtMs by remember { mutableLongStateOf(0L) }
    val tzId = state.eventConfig?.eventTimezone
    val use24Hour = state.eventConfig?.use24HourTime ?: false
    val tzShort = DateTimeUtils.shortTimezoneAbbreviation(tzId)

    LaunchedEffect(state.lastQrOutcome) {
        if (state.lastQrOutcome != null) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    val laserFraction: Float = if (motionEnabled && hasCameraPermission) {
        val infiniteTransition = rememberInfiniteTransition(label = "qr_laser")
        infiniteTransition.animateFloat(
            initialValue = 0.14f,
            targetValue = 0.86f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1_800, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "qr_laser_y"
        ).value
    } else {
        0.5f
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 76.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SovereignCard(contentPadding = PaddingValues(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    StatusPill(text = "QR CHECK-IN SCANNER", color = LuxurySuccess)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Entrance Verification Desk", style = MaterialTheme.typography.headlineMedium, color = LuxuryCharcoalInk)
                }
                if (hasCameraPermission) {
                    Row {
                        IconButton(onClick = { torchEnabled = !torchEnabled }) {
                            Icon(
                                imageVector = if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                                contentDescription = "Toggle Flashlight",
                                tint = if (torchEnabled) LuxuryGoldInk else LuxuryStoneGrey
                            )
                        }
                        IconButton(onClick = { useFrontCamera = !useFrontCamera }) {
                            Icon(
                                imageVector = Icons.Default.Cameraswitch,
                                contentDescription = "Switch Camera",
                                tint = LuxuryMidnightNavy
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (!hasCameraPermission) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(LuxuryMidnightNavy)
                        .border(1.dp, LuxuryMutedGold.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        .padding(18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.QrCodeScanner, null, tint = LuxuryChampagne, modifier = Modifier.size(40.dp))
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Camera Permission Required", style = MaterialTheme.typography.titleMedium, color = LuxuryOnNavyIvory)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Grant camera access for instant QR scanning, or enter the Pass Code below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = LuxuryOnNavyIvory.copy(alpha = 0.78f)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        SovereignSecondaryButton(
                            text = "Enable Camera",
                            onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                            modifier = Modifier.testTag("grant_camera_permission_btn")
                        )
                    }
                }
            } else {
                val controller = remember(context) { LifecycleCameraController(context) }
                val scanner = remember {
                    BarcodeScanning.getClient(
                        BarcodeScannerOptions.Builder()
                            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                            .build()
                    )
                }

                DisposableEffect(lifecycleOwner, useFrontCamera) {
                    try {
                        cameraBindError = null
                        val mainExecutor = ContextCompat.getMainExecutor(context)
                        controller.cameraSelector = if (useFrontCamera) {
                            CameraSelector.DEFAULT_FRONT_CAMERA
                        } else {
                            CameraSelector.DEFAULT_BACK_CAMERA
                        }
                        controller.setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
                        controller.setImageAnalysisAnalyzer(
                            mainExecutor,
                            MlKitAnalyzer(
                                listOf(scanner),
                                ImageAnalysis.COORDINATE_SYSTEM_ORIGINAL,
                                mainExecutor
                            ) { result ->
                                val barcodes = result?.getValue(scanner).orEmpty()
                                val raw = barcodes.firstOrNull()?.rawValue?.trim()
                                if (!raw.isNullOrBlank()) {
                                    val now = System.currentTimeMillis()
                                    if (raw != lastScanToken || now - lastScanAtMs > 2500L) {
                                        lastScanToken = raw
                                        lastScanAtMs = now
                                        onVerifyCode(raw)
                                    }
                                }
                            }
                        )
                        controller.bindToLifecycle(lifecycleOwner)
                    } catch (e: Exception) {
                        cameraBindError = e.message ?: "Unable to initialize camera analyzer."
                    }
                    onDispose {
                        runCatching { controller.clearImageAnalysisAnalyzer() }
                    }
                }

                runCatching { controller.enableTorch(torchEnabled) }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(256.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(LuxuryMidnightNavy)
                        .border(1.5.dp, LuxuryMutedGold, RoundedCornerShape(12.dp))
                ) {
                    AndroidView(
                        factory = { ctx ->
                            PreviewView(ctx).apply {
                                this.controller = controller
                                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val boxSize = size.minDimension * 0.68f
                        val left = (size.width - boxSize) / 2f
                        val top = (size.height - boxSize) / 2f
                        val right = left + boxSize
                        val bottom = top + boxSize
                        val cornerLen = boxSize * 0.18f
                        val stroke = 4.dp.toPx()
                        val reticle = LuxuryChampagne

                        drawLine(reticle, Offset(left, top), Offset(left + cornerLen, top), stroke, StrokeCap.Round)
                        drawLine(reticle, Offset(left, top), Offset(left, top + cornerLen), stroke, StrokeCap.Round)
                        drawLine(reticle, Offset(right, top), Offset(right - cornerLen, top), stroke, StrokeCap.Round)
                        drawLine(reticle, Offset(right, top), Offset(right, top + cornerLen), stroke, StrokeCap.Round)
                        drawLine(reticle, Offset(left, bottom), Offset(left + cornerLen, bottom), stroke, StrokeCap.Round)
                        drawLine(reticle, Offset(left, bottom), Offset(left, bottom - cornerLen), stroke, StrokeCap.Round)
                        drawLine(reticle, Offset(right, bottom), Offset(right - cornerLen, bottom), stroke, StrokeCap.Round)
                        drawLine(reticle, Offset(right, bottom), Offset(right, bottom - cornerLen), stroke, StrokeCap.Round)

                        val laserY = top + (boxSize * laserFraction)
                        drawLine(
                            color = LuxurySuccess.copy(alpha = 0.85f),
                            start = Offset(left + 8f, laserY),
                            end = Offset(right - 8f, laserY),
                            strokeWidth = 2.2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }

                if (!cameraBindError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Camera preview unavailable: $cameraBindError. Use manual verification below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LuxuryWarning
                    )
                }
            }
        }

        val outcome = state.lastQrOutcome
        if (outcome == null) {
            SovereignCard(containerColor = LuxuryStoneSurface) {
                StatusPill(
                    text = "SCANNER READY · ${state.eventConfig?.eventIdKey?.ifBlank { DefaultEventConstants.DEFAULT_EVENT_KEY } ?: DefaultEventConstants.DEFAULT_EVENT_KEY}",
                    color = LuxuryGoldInk
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Point camera at an event pass QR code or enter a Pass Code below. Atomic local check-in lock prevents duplicate entry.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LuxurySecondaryInk
                )
            }
        } else {
            val res = when (outcome) {
                is QrVerificationOutcome.ValidCheckIn -> OutcomeDisplay(
                    title = outcome.student.fullName,
                    subtitle = "Pass ${outcome.pass.passCode} verified at ${outcome.record.terminalLabel} (${DateTimeUtils.formatTime(outcome.record.timestamp, tzId, use24Hour)} $tzShort).",
                    pill = "VALID PASS · VERIFIED",
                    accent = LuxurySuccess,
                    icon = Icons.Default.CheckCircle
                )
                is QrVerificationOutcome.AlreadyCheckedIn -> OutcomeDisplay(
                    title = outcome.student.fullName,
                    subtitle = buildString {
                        append("Duplicate entry blocked for ${outcome.pass.passCode}. Already checked in")
                        outcome.previousCheckInAt?.let { append(" at ${DateTimeUtils.formatTime(it, tzId, use24Hour)} $tzShort") }
                        if (!outcome.terminalLabel.isNullOrBlank()) append(" (${outcome.terminalLabel})")
                        if (!outcome.verifiedBy.isNullOrBlank()) append(" by ${outcome.verifiedBy}")
                        append(".")
                    },
                    pill = "ALREADY USED",
                    accent = LuxuryWarning,
                    icon = Icons.Default.Warning
                )
                is QrVerificationOutcome.InvalidQrFormat -> OutcomeDisplay(
                    title = "Invalid QR Format",
                    subtitle = "Scanned payload '${outcome.rawCode.take(28)}' is malformed or invalid.",
                    pill = "INVALID QR CODE",
                    accent = LuxuryCritical,
                    icon = Icons.Default.Error
                )
                is QrVerificationOutcome.PassNotFound -> OutcomeDisplay(
                    title = "Pass Not Found",
                    subtitle = "Code '${outcome.rawCode.take(32)}' does not match any issued attendee pass.",
                    pill = "PASS NOT FOUND",
                    accent = LuxuryCritical,
                    icon = Icons.Default.SearchOff
                )
                is QrVerificationOutcome.WrongEvent -> OutcomeDisplay(
                    title = outcome.student?.fullName ?: "Cross-Event Credential",
                    subtitle = "Pass ${outcome.pass.passCode} belongs to '${outcome.actualEventKey}', expected '${outcome.expectedEventKey}'.",
                    pill = "WRONG EVENT",
                    accent = LuxuryCritical,
                    icon = Icons.Default.EventBusy
                )
                is QrVerificationOutcome.CancelledOrRevoked -> OutcomeDisplay(
                    title = outcome.student?.fullName ?: "Inactive Credential",
                    subtitle = if (outcome.isSuperseded) {
                        "Pass ${outcome.pass.passCode} was superseded by a newly regenerated pass."
                    } else {
                        "Pass ${outcome.pass.passCode} was cancelled/revoked (${outcome.pass.revokeReason ?: "Denied entry"})."
                    },
                    pill = if (outcome.isSuperseded) "SUPERSEDED PASS" else "CANCELLED OR REVOKED",
                    accent = if (outcome.isSuperseded) LuxuryWarning else LuxuryCritical,
                    icon = Icons.Default.Block
                )
                is QrVerificationOutcome.VerificationUnavailable -> OutcomeDisplay(
                    title = "Verification Unavailable",
                    subtitle = outcome.reason,
                    pill = "VERIFICATION ERROR",
                    accent = LuxuryWarning,
                    icon = Icons.Default.SyncProblem
                )
            }

            SovereignCard(
                containerColor = LuxuryPorcelain,
                borderColor = res.accent
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(text = res.pill, color = res.accent)
                    SovereignSecondaryButton(text = "Reset", onClick = onClearOutcome)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(res.icon, contentDescription = res.pill, tint = res.accent, modifier = Modifier.size(34.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(res.title, style = MaterialTheme.typography.headlineMedium, color = LuxuryCharcoalInk)
                        Text(res.subtitle, style = MaterialTheme.typography.bodyMedium, color = LuxurySecondaryInk)
                        res.secondaryNotice?.let { note ->
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(note, style = MaterialTheme.typography.bodySmall, color = LuxuryWarning)
                        }
                    }
                }
            }
        }

        SovereignCard {
            Text("MANUAL TOKEN / PASS CODE FALLBACK", style = MaterialTheme.typography.labelMedium, color = LuxuryGoldInk)
            Spacer(modifier = Modifier.height(8.dp))
            SovereignTextField(
                value = manualCodeInput,
                onValueChange = { manualCodeInput = it },
                label = "Enter Pass Code (e.g., EVENT-0001-XXXX) or QR Token",
                modifier = Modifier.testTag("qr_manual_code_input")
            )
            Spacer(modifier = Modifier.height(10.dp))
            SovereignPrimaryButton(
                text = "Verify & Check In",
                icon = Icons.Default.QrCodeScanner,
                enabled = manualCodeInput.isNotBlank(),
                onClick = {
                    onVerifyCode(manualCodeInput)
                    manualCodeInput = ""
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("qr_manual_verify_btn")
            )
        }

        val recentScans = remember(state.attendanceRecords, state.students) {
            val attendeeNames = state.students.associateBy({ it.id }, { it.fullName })
            state.attendanceRecords.take(8).map { rec ->
                rec to (attendeeNames[rec.studentId] ?: "Attendee ${rec.studentId.take(6)}")
            }
        }
        if (recentScans.isNotEmpty()) {
            SovereignCard(contentPadding = PaddingValues(14.dp)) {
                Text("RECENT CHECK-IN HISTORY", style = MaterialTheme.typography.labelMedium, color = LuxuryGoldInk)
                Spacer(modifier = Modifier.height(8.dp))
                recentScans.forEachIndexed { idx, (rec, name) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(name, style = MaterialTheme.typography.bodyMedium, color = LuxuryCharcoalInk)
                            Text(
                                text = "${rec.terminalLabel} · ${rec.method} · ${DateTimeUtils.formatTime(rec.timestamp, tzId, use24Hour)} $tzShort",
                                style = MaterialTheme.typography.labelSmall,
                                color = LuxuryStoneGrey
                            )
                        }
                        StatusPill(
                            text = rec.status,
                            color = if (rec.status == "PRESENT") LuxurySuccess else LuxuryWarning
                        )
                    }
                    if (idx < recentScans.lastIndex) {
                        HorizontalDivider(color = LuxuryHairline)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(36.dp))
    }
}

private data class OutcomeDisplay(
    val title: String,
    val subtitle: String,
    val pill: String,
    val accent: Color,
    val icon: ImageVector,
    val secondaryNotice: String? = null
)
