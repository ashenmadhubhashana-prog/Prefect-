package com.example.prefectqr.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.prefectqr.PqrUiState
import com.example.prefectqr.PrefectPosition
import com.example.prefectqr.PrefectQrImageUtils
import com.example.prefectqr.StudentLeader
import com.example.prefectqr.pqrStringsFor
import com.example.ui.theme.CanvasOffWhite
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldOnContainer
import com.example.ui.theme.GoldSoft
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PureWhite

@Composable
fun PrefectQrDashboardScreen(
    state: PqrUiState,
    onLanguageChange: (AppLanguage) -> Unit,
    onQuickAddLeader: () -> Unit,
    onExportAllPdf: () -> Unit,
    onPrintA4: () -> Unit,
    onDownloadPng: (StudentLeader) -> Unit,
) {
    val school = state.school ?: return
    val s = pqrStringsFor(state.language)
    val primaryColor = Color(PrefectQrImageUtils.parseHexColor(school.primaryHex, android.graphics.Color.parseColor("#0B5D34")))
    val accentColor = Color(PrefectQrImageUtils.parseHexColor(school.accentHex, android.graphics.Color.parseColor("#F5C518")))
    val activeCards = state.leaders.count { it.status == "ACTIVE" && it.qrStatus == "ACTIVE" }
    val positionCounts = PrefectPosition.entries.associateWith { pos -> state.leaders.count { it.position == pos.name } }
    val houseCounts = state.leaders.groupBy { it.house.ifBlank { "General" } }.mapValues { it.value.size }

    Box(
        modifier = Modifier.fillMaxSize().background(CanvasOffWhite),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 760.dp).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Card(shape = RoundedCornerShape(20.dp), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
                    Column(modifier = Modifier.fillMaxWidth().background(primaryColor)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Base64CircleAvatar(school.logoBase64, "PQ", 52.dp, accentColor, isSchoolLogo = true)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = school.displayName(state.language),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = PureWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(s.subtitle, style = MaterialTheme.typography.labelSmall, color = accentColor)
                            }
                            PqrLangButton(state.language, onLanguageChange, darkBg = true)
                        }
                        Box(modifier = Modifier.fillMaxWidth().height(4.dp).background(accentColor))
                    }
                }
            }

            // KPIs
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DashKpi(s.totalLeaders, state.leaders.size.toString(), Icons.Rounded.Groups, primaryColor, Modifier.weight(1f))
                    DashKpi(s.activeCards, activeCards.toString(), Icons.Rounded.QrCode2, primaryColor, Modifier.weight(1f))
                }
            }

            // Quick Actions
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, OutlineSubtle),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(s.quickDownloads, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = InkPrimary)
                        Button(
                            onClick = onQuickAddLeader,
                            colors = ButtonDefaults.buttonColors(containerColor = primaryColor),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("dash_add_leader_btn"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(s.addLeader)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onExportAllPdf,
                                enabled = state.leaders.any { it.status == "ACTIVE" },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(s.allPdf, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = onPrintA4,
                                enabled = state.leaders.any { it.status == "ACTIVE" },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(s.printA4, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            // Position Breakdown
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, OutlineSubtle),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(s.byPosition, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = InkPrimary)
                        Spacer(modifier = Modifier.height(8.dp))
                        PrefectPosition.entries.forEachIndexed { idx, pos ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(pos.label(state.language), style = MaterialTheme.typography.bodyMedium, color = InkPrimary)
                                Surface(shape = RoundedCornerShape(50), color = EmeraldSoft) {
                                    Text(
                                        text = (positionCounts[pos] ?: 0).toString(),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = EmeraldPrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                    )
                                }
                            }
                            if (idx < PrefectPosition.entries.lastIndex) HorizontalDivider(color = OutlineSubtle.copy(alpha = 0.6f))
                        }
                    }
                }
            }

            // House Breakdown
            if (houseCounts.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, OutlineSubtle),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(s.byHouse, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = InkPrimary)
                            Spacer(modifier = Modifier.height(8.dp))
                            houseCounts.entries.forEach { (house, count) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(house, style = MaterialTheme.typography.bodyMedium, color = InkPrimary)
                                    Surface(shape = RoundedCornerShape(50), color = GoldSoft) {
                                        Text(
                                            text = count.toString(),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = GoldOnContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Recently Added
            item {
                Text(s.recentlyAdded, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = InkPrimary)
            }
            if (state.leaders.isEmpty()) {
                item {
                    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = PureWhite), border = BorderStroke(1.dp, OutlineSubtle)) {
                        Text(s.emptyLeaders, style = MaterialTheme.typography.bodyMedium, color = InkSecondary, modifier = Modifier.padding(18.dp))
                    }
                }
            } else {
                items(state.leaders.take(5), key = { it.id }) { l ->
                    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = PureWhite), border = BorderStroke(1.dp, OutlineSubtle)) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Base64CircleAvatar(l.photoBase64, l.fullName, 46.dp, GoldAccent)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(l.fullName, style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                                Text("${l.parsedPosition.label(state.language)} • ${l.gradeAndClass}", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                            }
                            OutlinedButton(onClick = { onDownloadPng(l) }, shape = RoundedCornerShape(10.dp), modifier = Modifier.height(48.dp)) {
                                Text("PNG")
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun DashKpi(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    modifier: Modifier,
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, OutlineSubtle),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.height(6.dp))
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = accent)
            Text(label, style = MaterialTheme.typography.bodySmall, color = InkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
