package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.Duty
import com.example.core.ScanResult
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.CanvasOffWhite
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldOnContainer
import com.example.ui.theme.GoldSoft
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.LocalStrings
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.util.ZxingQrAnalyzer
import com.example.viewmodel.GuildUiState
import java.util.concurrent.Executors

@Composable
fun ScannerScreen(
    state: GuildUiState,
    onVerifyScan: (String, String, Duty?, String) -> Unit,
    onQueueOffline: (String, String, String, String) -> Unit,
    onSyncOfflineQueue: () -> Unit,
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val guild = state.activeGuild ?: return

    var scanMode by remember { mutableStateOf("MORNING") } // MORNING or SPECIAL_DUTY
    var inputMode by remember { mutableStateOf("QR") } // QR or MANUAL
    var selectedDuty by remember { mutableStateOf<Duty?>(state.duties.firstOrNull { it.dutyType == "SPECIAL" } ?: state.duties.firstOrNull()) }
    var manualToken by remember { mutableStateOf("") }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> hasCameraPermission = granted },
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasOffWhite),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Spacer(modifier = Modifier.height(8.dp))
                SectionHeader(s.scanTitle)
                Text(
                    text = "${s.cutoffPrefix}: ${guild.cutoffFormatted} • ${guild.displayName(state.language)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = EmeraldSoft,
                    border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.25f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(s.opaqueQrNote, style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
                    }
                }
            }

            // Attendance Mode (Morning vs Special Duty)
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = scanMode == "MORNING",
                        onClick = { scanMode = "MORNING" },
                        label = { Text(s.modeMorning) },
                        modifier = Modifier.testTag("mode_morning_chip"),
                    )
                    FilterChip(
                        selected = scanMode == "SPECIAL_DUTY",
                        onClick = { scanMode = "SPECIAL_DUTY" },
                        label = { Text(s.modeSpecialDuty) },
                        modifier = Modifier.testTag("mode_duty_chip"),
                    )
                }
            }

            if (scanMode == "SPECIAL_DUTY") {
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, OutlineSubtle),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(s.selectDuty, style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                            Spacer(modifier = Modifier.height(6.dp))
                            if (state.duties.isEmpty()) {
                                Text(s.noRecordsYet, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    state.duties.take(3).forEach { d ->
                                        FilterChip(
                                            selected = selectedDuty?.id == d.id,
                                            onClick = { selectedDuty = d },
                                            label = { Text(d.displayTitle(state.language), maxLines = 1) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Input Method Selector (QR Camera / Manual Token)
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = inputMode == "QR",
                        onClick = { inputMode = "QR" },
                        leadingIcon = { Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(s.inputQrCamera) },
                        modifier = Modifier.testTag("input_qr_chip"),
                    )
                    FilterChip(
                        selected = inputMode == "MANUAL",
                        onClick = { inputMode = "MANUAL" },
                        leadingIcon = { Icon(Icons.Rounded.Keyboard, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(s.inputManual) },
                        modifier = Modifier.testTag("input_manual_chip"),
                    )
                }
            }

            // Active Scanner Viewport
            item {
                when (inputMode) {
                    "QR" -> {
                        if (!hasCameraPermission) {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = PureWhite),
                                border = BorderStroke(1.dp, OutlineSubtle),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(40.dp))
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(s.cameraPermissionTitle, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(s.cameraPermissionBody, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Button(
                                        onClick = { cameraLauncher.launch(Manifest.permission.CAMERA) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.testTag("grant_camera_button"),
                                    ) {
                                        Text(s.grantPermission)
                                    }
                                }
                            }
                        } else {
                            CameraQrScannerBox(
                                onQrDetected = { raw ->
                                    onVerifyScan(raw, scanMode, selectedDuty, "QR")
                                },
                            )
                        }
                    }

                    else -> {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = PureWhite),
                            border = BorderStroke(1.dp, OutlineSubtle),
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = manualToken,
                                    onValueChange = { manualToken = it },
                                    label = { Text(s.manualTokenHint) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("manual_token_input"),
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            if (manualToken.isNotBlank()) {
                                                onVerifyScan(manualToken, scanMode, selectedDuty, "MANUAL")
                                            }
                                        },
                                        enabled = manualToken.isNotBlank(),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("verify_token_button"),
                                        shape = RoundedCornerShape(12.dp),
                                    ) { Text(s.verifyToken) }
                                    OutlinedButton(
                                        onClick = {
                                            if (manualToken.isNotBlank()) {
                                                onQueueOffline(manualToken, scanMode, selectedDuty?.id.orEmpty(), "MANUAL")
                                            }
                                        },
                                        enabled = manualToken.isNotBlank(),
                                        modifier = Modifier.height(48.dp),
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        Icon(Icons.Rounded.CloudOff, contentDescription = s.queueOffline, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Verification Result Banner
            state.lastScanResult?.let { result ->
                item {
                    val (bg, fg, icon) = when (result) {
                        is ScanResult.Success -> Triple(EmeraldSoft, EmeraldPrimary, Icons.Rounded.CheckCircle)
                        is ScanResult.Warning -> Triple(StatusWarningBg, StatusWarning, Icons.Rounded.WarningAmber)
                        is ScanResult.Error -> Triple(StatusErrorBg, StatusError, Icons.Rounded.ErrorOutline)
                    }
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = bg),
                        border = BorderStroke(1.dp, fg.copy(alpha = 0.4f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(28.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                if (result is ScanResult.Success) {
                                    Text(result.memberName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = InkPrimary)
                                    Text(result.message, style = MaterialTheme.typography.bodySmall, color = fg)
                                } else if (result is ScanResult.Warning) {
                                    Text(result.message, style = MaterialTheme.typography.bodySmall, color = fg)
                                } else if (result is ScanResult.Error) {
                                    Text(result.message, style = MaterialTheme.typography.bodySmall, color = fg)
                                }
                            }
                            if (result is ScanResult.Success) {
                                StatusPill(result.badge, tone = "GOLD")
                            }
                        }
                    }
                }
            }

            // Offline Queue Sync Panel
            item {
                val guildQueue = state.offlineQueue.filter { it.guildId == guild.id }
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, if (guildQueue.isNotEmpty()) GoldAccent else OutlineSubtle),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(s.offlineQueueTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = InkPrimary)
                                Text(
                                    if (guildQueue.isEmpty()) s.offlineQueueEmpty else "${guildQueue.size} pending scans",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary,
                                )
                            }
                            Button(
                                onClick = onSyncOfflineQueue,
                                enabled = guildQueue.isNotEmpty() && !state.isSyncing,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                modifier = Modifier.testTag("sync_offline_button"),
                            ) {
                                if (state.isSyncing) {
                                    CircularProgressIndicator(Modifier.size(16.dp), color = PureWhite, strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(s.syncNow)
                            }
                        }
                    }
                }
            }

            // Recent Attendance History
            if (state.attendance.isNotEmpty()) {
                item { SectionHeader("Recent Check-Ins") }
                items(state.attendance.take(8), key = { it.id }) { a ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, OutlineSubtle),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(a.memberName, style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                                Text(
                                    "${a.dutyTitle.ifBlank { a.recordType }} • ${a.dateKey} • ${a.source}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkSecondary,
                                )
                            }
                            StatusPill(
                                text = if (a.durationMinutes > 0) "${a.status} (${a.durationMinutes}m)" else a.status,
                                tone = a.status,
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun CameraQrScannerBox(
    onQrDetected: (String) -> Unit,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose { executor.shutdown() }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(260.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(InkPrimary)
            .border(2.dp, EmeraldPrimary, RoundedCornerShape(20.dp)),
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val previewView = PreviewView(ctx)
                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                cameraProviderFuture.addListener({
                    val provider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                    val analyzer = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                        .also {
                            it.setAnalyzer(executor, ZxingQrAnalyzer(onQrDetected))
                        }
                    try {
                        provider.unbindAll()
                        provider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            analyzer,
                        )
                    } catch (_: Exception) {
                    }
                }, ContextCompat.getMainExecutor(ctx))
                previewView
            },
        )
        // Minimal Emerald + Gold viewfinder frame
        Surface(
            color = androidx.compose.ui.graphics.Color.Transparent,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(3.dp, GoldAccent),
            modifier = Modifier.size(168.dp),
        ) {}
    }
}
