package com.example.prefectqr.ui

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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.example.core.AppLanguage
import com.example.prefectqr.PqrScanResult
import com.example.prefectqr.PqrUiState
import com.example.prefectqr.StudentLeader
import com.example.prefectqr.pqrStringsFor
import com.example.ui.theme.CanvasOffWhite
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorBg
import com.example.util.ZxingQrAnalyzer
import java.util.concurrent.Executors

@Composable
fun PrefectQrCardsScreen(
    state: PqrUiState,
    onExportPng: (StudentLeader) -> Unit,
    onExportPdf: (StudentLeader) -> Unit,
    onExportAllA4Pdf: () -> Unit,
    onPrintA4: () -> Unit,
) {
    val school = state.school ?: return
    val s = pqrStringsFor(state.language)
    val active = state.leaders.filter { it.status == "ACTIVE" }

    Box(modifier = Modifier.fillMaxSize().background(CanvasOffWhite), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 760.dp).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Text("${s.navCards} (${active.size})", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = InkPrimary)
                Spacer(modifier = Modifier.height(4.dp))
                Text(s.opaqueQrNote, style = MaterialTheme.typography.bodySmall, color = EmeraldPrimary)
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onExportAllA4Pdf,
                        enabled = active.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("export_all_pdf_btn"),
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(s.allPdf, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onPrintA4,
                        enabled = active.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("print_a4_cards_btn"),
                    ) {
                        Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(s.printA4, maxLines = 1)
                    }
                }
            }

            if (active.isEmpty()) {
                item {
                    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = PureWhite), border = BorderStroke(1.dp, OutlineSubtle)) {
                        Text(s.emptyLeaders, color = InkSecondary, modifier = Modifier.padding(20.dp))
                    }
                }
            } else {
                items(active, key = { it.id }) { l ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LeaderIdCardPreview(school = school, leader = l, language = state.language)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick = { onExportPng(l) }, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f).height(48.dp)) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(s.downloadPng)
                            }
                            OutlinedButton(onClick = { onExportPdf(l) }, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f).height(48.dp)) {
                                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(s.downloadPdf)
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
fun PrefectQrScannerScreen(
    state: PqrUiState,
    onVerifyToken: (String) -> Unit,
) {
    val context = LocalContext.current
    val s = pqrStringsFor(state.language)
    var manualToken by remember { mutableStateOf("") }
    var hasCamera by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val camLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCamera = granted
    }

    Box(modifier = Modifier.fillMaxSize().background(CanvasOffWhite), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 720.dp).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Text(s.scanTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = InkPrimary)
                Spacer(modifier = Modifier.height(4.dp))
                Surface(shape = RoundedCornerShape(10.dp), color = EmeraldSoft) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(s.opaqueQrNote, style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
                    }
                }
            }

            item {
                if (!hasCamera) {
                    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = PureWhite), border = BorderStroke(1.dp, OutlineSubtle)) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(40.dp))
                            Text(s.cameraPermissionBody, style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                            Button(onClick = { camLauncher.launch(Manifest.permission.CAMERA) }, shape = RoundedCornerShape(12.dp)) {
                                Text(s.allowCamera)
                            }
                        }
                    }
                } else {
                    PqrCameraPreview(onDetected = onVerifyToken)
                }
            }

            item {
                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = PureWhite), border = BorderStroke(1.dp, OutlineSubtle)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = manualToken,
                            onValueChange = { manualToken = it.uppercase() },
                            label = { Text(s.manualTokenHint) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("pqr_manual_token_input"),
                        )
                        Button(
                            onClick = { if (manualToken.isNotBlank()) onVerifyToken(manualToken) },
                            enabled = manualToken.isNotBlank(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pqr_verify_btn"),
                        ) { Text(s.verifyBtn) }
                    }
                }
            }

            state.lastScanResult?.let { result ->
                item {
                    when (result) {
                        is PqrScanResult.Verified -> {
                            val l = result.leader
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = EmeraldSoft),
                                border = BorderStroke(1.5.dp, EmeraldPrimary),
                            ) {
                                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Base64CircleAvatar(l.photoBase64, l.fullName, 64.dp, GoldAccent)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(l.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = InkPrimary)
                                        }
                                        Text(l.parsedPosition.label(state.language), style = MaterialTheme.typography.bodyMedium, color = EmeraldPrimary, fontWeight = FontWeight.Bold)
                                        Text("ADM ${l.admissionNo} • ${l.gradeAndClass} • ${l.house}", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                    }
                                }
                            }
                        }

                        is PqrScanResult.Invalid -> {
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = StatusErrorBg),
                                border = BorderStroke(1.dp, StatusError),
                            ) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = StatusError, modifier = Modifier.size(26.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(result.message, style = MaterialTheme.typography.bodyMedium, color = StatusError)
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun PqrCameraPreview(onDetected: (String) -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    DisposableEffect(Unit) { onDispose { executor.shutdown() } }

    Box(
        modifier = Modifier.fillMaxWidth().height(250.dp).clip(RoundedCornerShape(18.dp)).background(InkPrimary).border(2.dp, EmeraldPrimary, RoundedCornerShape(18.dp)),
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val pv = PreviewView(ctx)
                val fut = ProcessCameraProvider.getInstance(ctx)
                fut.addListener({
                    val prov = fut.get()
                    val preview = Preview.Builder().build().also { it.setSurfaceProvider(pv.surfaceProvider) }
                    val analyzer = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                        .also { it.setAnalyzer(executor, ZxingQrAnalyzer(onDetected)) }
                    try {
                        prov.unbindAll()
                        prov.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analyzer)
                    } catch (_: Exception) {
                    }
                }, ContextCompat.getMainExecutor(ctx))
                pv
            },
        )
        Surface(
            color = androidx.compose.ui.graphics.Color.Transparent,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(3.dp, GoldAccent),
            modifier = Modifier.size(164.dp),
        ) {}
    }
}

@Composable
fun PrefectQrSettingsScreen(
    state: PqrUiState,
    onLanguageChange: (AppLanguage) -> Unit,
    onSaveSchool: (String, String, String, String, String) -> Unit,
    onSignOut: () -> Unit,
) {
    val s = pqrStringsFor(state.language)

    Box(modifier = Modifier.fillMaxSize().background(CanvasOffWhite), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 760.dp).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(s.navSettings, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = InkPrimary)
                    PqrLangButton(state.language, onLanguageChange)
                }
            }

            item {
                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = PureWhite), border = BorderStroke(1.dp, OutlineSubtle)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(s.setupTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = InkPrimary)
                        Spacer(modifier = Modifier.height(10.dp))
                        SchoolSetupForm(existing = state.school, s = s, onSave = onSaveSchool)
                    }
                }
            }

            item {
                Button(
                    onClick = onSignOut,
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pqr_sign_out_btn"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(s.signOut)
                }
            }

            item {
                Text(s.auditLogs, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = InkPrimary)
            }
            items(state.auditLogs.take(25), key = { it.id }) { log ->
                Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = PureWhite), border = BorderStroke(1.dp, OutlineSubtle)) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(log.action, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                        Text(log.summary, style = MaterialTheme.typography.bodySmall, color = InkPrimary)
                        Text(log.actorEmail, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}
