package com.example.prefectqr.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.prefectqr.PqrSchool
import com.example.prefectqr.PqrStrings
import com.example.prefectqr.PrefectQrImageUtils
import com.example.prefectqr.StudentLeader
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusError
import com.example.util.QrUtils

@Composable
fun PqrLangButton(
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    darkBg: Boolean = false,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (darkBg) PureWhite.copy(alpha = 0.16f) else EmeraldSoft,
        border = BorderStroke(1.dp, if (darkBg) PureWhite.copy(alpha = 0.4f) else EmeraldPrimary.copy(alpha = 0.25f)),
        modifier = Modifier
            .height(40.dp)
            .clickable { onLanguageChange(if (language == AppLanguage.SI) AppLanguage.EN else AppLanguage.SI) }
            .testTag("pqr_lang_toggle"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                Icons.Rounded.Language,
                contentDescription = "Switch language",
                tint = if (darkBg) PureWhite else EmeraldPrimary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = if (language == AppLanguage.SI) "EN" else "සිංහල",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (darkBg) PureWhite else EmeraldPrimary,
            )
        }
    }
}

@Composable
fun Base64CircleAvatar(
    base64: String,
    fallbackText: String,
    size: Dp = 52.dp,
    borderColor: Color = GoldAccent,
    isSchoolLogo: Boolean = false,
) {
    val bmp = remember(base64) { PrefectQrImageUtils.decodeBase64Bitmap(base64) }
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(EmeraldSoft)
            .border(2.dp, borderColor, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = fallbackText,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (isSchoolLogo) {
            Icon(Icons.Rounded.School, contentDescription = fallbackText, tint = EmeraldPrimary, modifier = Modifier.size(size * 0.55f))
        } else {
            Text(
                text = fallbackText.take(2).uppercase(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = EmeraldPrimary,
            )
        }
    }
}

@Composable
fun LeaderIdCardPreview(
    school: PqrSchool,
    leader: StudentLeader,
    language: AppLanguage,
    modifier: Modifier = Modifier,
) {
    val primaryColor = remember(school.primaryHex) {
        Color(PrefectQrImageUtils.parseHexColor(school.primaryHex, android.graphics.Color.parseColor("#0B5D34")))
    }
    val accentColor = remember(school.accentHex) {
        Color(PrefectQrImageUtils.parseHexColor(school.accentHex, android.graphics.Color.parseColor("#F5C518")))
    }
    val qrBitmap = remember(leader.qrToken, leader.qrStatus, school.primaryHex) {
        val content = if (leader.qrStatus == "ACTIVE") leader.qrToken else "REVOKED"
        QrUtils.generateQrBitmap(
            content = content,
            sizePx = 360,
            foregroundColor = PrefectQrImageUtils.parseHexColor(school.primaryHex, android.graphics.Color.parseColor("#0B5D34")),
        )
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(2.dp, primaryColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(primaryColor)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Base64CircleAvatar(
                    base64 = school.logoBase64,
                    fallbackText = "PQ",
                    size = 40.dp,
                    borderColor = accentColor,
                    isSchoolLogo = true,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = school.displayName(language),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "STUDENT LEADER ID • PrefectQR",
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                    )
                }
            }
            Box(modifier = Modifier.fillMaxWidth().height(4.dp).background(accentColor))

            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Base64CircleAvatar(
                    base64 = leader.photoBase64,
                    fallbackText = leader.fullName,
                    size = 76.dp,
                    borderColor = accentColor,
                )
                Text(
                    text = leader.fullName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = InkPrimary,
                    textAlign = TextAlign.Center,
                )
                Surface(shape = RoundedCornerShape(50), color = primaryColor) {
                    Text(
                        text = leader.parsedPosition.label(language),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                    )
                }
                Text(
                    text = "ADM ${leader.admissionNo} • ${leader.gradeAndClass}" +
                        if (leader.house.isNotBlank()) " • ${leader.house}" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = PureWhite,
                    border = BorderStroke(1.dp, OutlineSubtle),
                    modifier = Modifier.padding(top = 6.dp),
                ) {
                    if (qrBitmap != null) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "QR code for ${leader.fullName}",
                            modifier = Modifier.size(144.dp).padding(8.dp),
                        )
                    }
                }
                Text(
                    text = if (leader.qrStatus == "ACTIVE") leader.qrToken else "CARD REVOKED",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = if (leader.qrStatus == "ACTIVE") InkSecondary else StatusError,
                )
            }
        }
    }
}

@Composable
fun SchoolSetupForm(
    existing: PqrSchool?,
    s: PqrStrings,
    onSave: (String, String, String, String, String) -> Unit,
) {
    val context = LocalContext.current
    var nameSi by remember(existing) { mutableStateOf(existing?.nameSi.orEmpty()) }
    var nameEn by remember(existing) { mutableStateOf(existing?.nameEn.orEmpty()) }
    var logoBase64 by remember(existing) { mutableStateOf(existing?.logoBase64.orEmpty()) }
    var primaryHex by remember(existing) { mutableStateOf(existing?.primaryHex ?: "#0B5D34") }
    var accentHex by remember(existing) { mutableStateOf(existing?.accentHex ?: "#F5C518") }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            PrefectQrImageUtils.uriToCompactBase64(context, uri, maxDimPx = 220, quality = 74)?.let {
                logoBase64 = it
            }
        }
    }

    val colorPresets = listOf(
        "#0B5D34" to s.colorPresetEmerald,
        "#12355B" to s.colorPresetNavy,
        "#6B1D2F" to s.colorPresetMaroon,
        "#2A3B8F" to s.colorPresetIndigo,
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Base64CircleAvatar(
                base64 = logoBase64,
                fallbackText = "PQ",
                size = 64.dp,
                borderColor = GoldAccent,
                isSchoolLogo = true,
            )
            OutlinedButton(
                onClick = { logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(48.dp).testTag("pick_school_logo_btn"),
            ) {
                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(s.uploadLogo)
            }
        }
        OutlinedTextField(
            value = nameSi,
            onValueChange = { nameSi = it },
            label = { Text(s.schoolNameSi) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("school_name_si_input"),
        )
        OutlinedTextField(
            value = nameEn,
            onValueChange = { nameEn = it },
            label = { Text(s.schoolNameEn) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("school_name_en_input"),
        )
        Text(s.primaryColorLabel, style = MaterialTheme.typography.labelMedium, color = InkSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            colorPresets.forEach { (hex, label) ->
                FilterChip(
                    selected = primaryHex.equals(hex, true),
                    onClick = { primaryHex = hex },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }
        Button(
            onClick = { onSave(nameSi, nameEn, logoBase64, primaryHex, accentHex) },
            enabled = nameSi.isNotBlank() || nameEn.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_school_btn"),
        ) {
            Text(s.save, fontWeight = FontWeight.Bold)
        }
    }
}
