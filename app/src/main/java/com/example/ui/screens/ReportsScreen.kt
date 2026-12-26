package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.Member
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricTile
import com.example.ui.components.QrIdCardView
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.CanvasOffWhite
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.LocalStrings
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.util.QrUtils
import com.example.viewmodel.GuildUiState

@Composable
fun ReportsScreen(
    state: GuildUiState,
    initialSection: String = "DAILY",
    onPrintA4Sheet: () -> Unit,
    onExportCardPng: (Member) -> Unit,
    onExportCsv: (String) -> Unit,
    onExportBackupJson: () -> Unit,
    onAddManualLate: (Member, Long, String, String) -> Unit,
) {
    val s = LocalStrings.current
    val guild = state.activeGuild ?: return
    var section by remember(initialSection) { mutableStateOf(initialSection) }
    var selectedMemberForHistory by remember { mutableStateOf<Member?>(state.members.firstOrNull()) }
    var showAddLate by remember { mutableStateOf(false) }

    val today = QrUtils.todayDateKey()
    val month = QrUtils.currentMonthKey()
    val dailyRecords = state.attendance.filter { it.dateKey == today }
    val monthlyRecords = state.attendance.filter { it.dateKey.startsWith(month) }
    val morningMonth = monthlyRecords.filter { it.recordType == "MORNING" }
    val onTimePct = if (morningMonth.isEmpty()) 0 else {
        (morningMonth.count { it.status == "PRESENT" } * 100) / morningMonth.size
    }

    val sections = listOf(
        "DAILY" to s.reportDaily,
        "MONTHLY" to s.reportMonthly,
        "LATE" to s.reportLate,
        "INDIVIDUAL" to s.reportIndividual,
        "HOUSES" to s.reportHouseWise,
        "DUTIES" to s.reportDutyAttendance,
        "CARDS" to s.qrCardsStudio,
        "AUDIT" to s.auditLogs,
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
                .widthIn(max = 760.dp)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Spacer(modifier = Modifier.height(8.dp))
                SectionHeader(s.reportsTitle) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { onExportCsv(section) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("export_csv_button"),
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = s.exportCsv, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("CSV")
                        }
                        OutlinedButton(
                            onClick = onExportBackupJson,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("export_backup_button"),
                        ) {
                            Icon(Icons.Rounded.Backup, contentDescription = s.exportBackupJson, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("JSON")
                        }
                    }
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(sections) { (key, label) ->
                        FilterChip(
                            selected = section == key,
                            onClick = { section = key },
                            label = { Text(label) },
                            modifier = Modifier.testTag("report_chip_${key.lowercase()}"),
                        )
                    }
                }
            }

            // Summary KPI Strip
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(s.totalScans, monthlyRecords.size.toString(), Icons.Rounded.Assessment, EmeraldPrimary, EmeraldSoft, Modifier.weight(1f))
                    MetricTile(s.onTimeRate, "$onTimePct%", Icons.Rounded.Schedule, StatusWarning, StatusWarningBg, Modifier.weight(1f))
                }
            }

            when (section) {
                "DAILY" -> {
                    if (dailyRecords.isEmpty()) {
                        item { EmptyStateCard(s.noRecordsYet, "Today: $today", Icons.Rounded.Assessment) }
                    } else {
                        items(dailyRecords, key = { it.id }) { a ->
                            AttendanceRowCard(a.memberName, "${a.dutyTitle.ifBlank { a.recordType }} • ${a.source}", a.status, a.durationMinutes)
                        }
                    }
                }

                "MONTHLY" -> {
                    if (monthlyRecords.isEmpty()) {
                        item { EmptyStateCard(s.noRecordsYet, "Month: $month", Icons.Rounded.Assessment) }
                    } else {
                        items(monthlyRecords, key = { it.id }) { a ->
                            AttendanceRowCard(a.memberName, "${a.dateKey} • ${a.dutyTitle.ifBlank { a.recordType }}", a.status, a.durationMinutes)
                        }
                    }
                }

                "LATE" -> {
                    item {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = StatusWarningBg),
                            border = BorderStroke(1.dp, GoldAccent),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(s.confidentialityNotice, style = MaterialTheme.typography.labelMedium, color = InkPrimary, modifier = Modifier.weight(1f))
                                if (state.canActAsOfficer && state.members.isNotEmpty()) {
                                    Button(onClick = { showAddLate = true }, shape = RoundedCornerShape(10.dp)) {
                                        Text(s.add)
                                    }
                                }
                            }
                        }
                    }
                    if (state.lateEntries.isEmpty()) {
                        item { EmptyStateCard(s.noRecordsYet, icon = Icons.Rounded.Schedule) }
                    } else {
                        items(state.lateEntries, key = { it.id }) { l ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = PureWhite),
                                border = BorderStroke(1.dp, OutlineSubtle),
                            ) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(l.memberName, style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                                        Text("${l.dateKey} • ${l.arrivalTimeText} • ${l.reasonCategory}", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                        if (l.confidentialNote.isNotBlank()) {
                                            Text(l.confidentialNote, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                                        }
                                    }
                                    StatusPill("+${l.minutesLate}m", tone = "LATE")
                                }
                            }
                        }
                    }
                }

                "INDIVIDUAL" -> {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.members, key = { it.id }) { m ->
                                FilterChip(
                                    selected = selectedMemberForHistory?.id == m.id,
                                    onClick = { selectedMemberForHistory = m },
                                    label = { Text(m.fullNameEn.substringBefore(" ")) },
                                )
                            }
                        }
                    }
                    val target = selectedMemberForHistory ?: state.members.firstOrNull()
                    val hist = state.attendance.filter { it.memberId == target?.id }
                    if (hist.isEmpty()) {
                        item { EmptyStateCard(s.noRecordsYet, target?.fullNameEn.orEmpty(), Icons.Rounded.History) }
                    } else {
                        items(hist, key = { it.id }) { a ->
                            AttendanceRowCard(a.dateKey, "${a.dutyTitle.ifBlank { a.recordType }} • ${a.source}", a.status, a.durationMinutes)
                        }
                    }
                }

                "HOUSES" -> {
                    if (state.houses.isEmpty()) {
                        item { EmptyStateCard(s.noRecordsYet, icon = Icons.Rounded.Assessment) }
                    } else {
                        item {
                            val maxPts = (state.houses.maxOfOrNull { it.points.coerceAtLeast(0L) } ?: 1L).coerceAtLeast(1L)
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = PureWhite),
                                border = BorderStroke(1.dp, OutlineSubtle),
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(s.houseStandings, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Canvas(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(160.dp),
                                    ) {
                                        val count = state.houses.size.coerceAtLeast(1)
                                        val gap = 22f
                                        val barWidth = (size.width - gap * (count + 1)) / count
                                        state.houses.forEachIndexed { idx, house ->
                                            val ratio = (house.points.coerceAtLeast(0L).toFloat() / maxPts.toFloat()).coerceIn(0.05f, 1f)
                                            val barH = size.height * ratio
                                            val left = gap + idx * (barWidth + gap)
                                            drawRoundRect(
                                                color = if (idx == 0) GoldAccent else EmeraldPrimary,
                                                topLeft = Offset(left, size.height - barH),
                                                size = Size(barWidth, barH),
                                                cornerRadius = CornerRadius(12f, 12f),
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                        state.houses.forEach { h ->
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(h.nameEn.take(8), style = MaterialTheme.typography.labelSmall, color = InkPrimary)
                                                Text("${h.points}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                "DUTIES" -> {
                    val dutyRecords = state.attendance.filter { it.recordType == "SPECIAL_DUTY" }
                    if (dutyRecords.isEmpty()) {
                        item { EmptyStateCard(s.noRecordsYet, s.reportDutyAttendance, Icons.Rounded.Assessment) }
                    } else {
                        items(dutyRecords, key = { it.id }) { a ->
                            AttendanceRowCard(a.memberName, "${a.dutyTitle.ifBlank { "Special Duty" }} • ${a.dateKey} • ${a.source}", a.status, a.durationMinutes)
                        }
                    }
                }

                "CARDS" -> {
                    item {
                        Button(
                            onClick = onPrintA4Sheet,
                            enabled = state.members.isNotEmpty(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("print_a4_pdf_button"),
                        ) {
                            Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("${s.printA4Sheet} (${state.members.size})")
                        }
                    }
                    if (state.members.isEmpty()) {
                        item { EmptyStateCard(s.noRecordsYet) }
                    } else {
                        items(state.members, key = { it.id }) { m ->
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                QrIdCardView(guild = guild, member = m, language = state.language)
                                OutlinedButton(
                                    onClick = { onExportCardPng(m) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.align(Alignment.End),
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(s.exportPng)
                                }
                            }
                        }
                    }
                }

                "AUDIT" -> {
                    if (state.auditLogs.isEmpty()) {
                        item { EmptyStateCard(s.noRecordsYet, "Append-only Admin Audit Trail", Icons.Rounded.History) }
                    } else {
                        items(state.auditLogs.take(40), key = { it.id }) { log ->
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = PureWhite),
                                border = BorderStroke(1.dp, OutlineSubtle),
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(log.action, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                                        StatusPill(log.entityType, tone = "NEUTRAL")
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(log.summary, style = MaterialTheme.typography.bodySmall, color = InkPrimary)
                                    Text(log.actorEmail.ifBlank { log.actorUid }, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    if (showAddLate && state.members.isNotEmpty()) {
        var selected by remember { mutableStateOf(state.members.first()) }
        var mins by remember { mutableStateOf("15") }
        var reason by remember { mutableStateOf("Transport") }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddLate = false },
            title = { Text(s.recordLateManually, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(state.members.take(6)) { m ->
                            FilterChip(selected = selected.id == m.id, onClick = { selected = m }, label = { Text(m.fullNameEn.substringBefore(" ")) })
                        }
                    }
                    OutlinedTextField(value = mins, onValueChange = { mins = it }, label = { Text(s.minutesLate) }, singleLine = true)
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text(s.reasonCategory) }, singleLine = true)
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text(s.nonPunitiveNote) }, maxLines = 2)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onAddManualLate(selected, mins.toLongOrNull() ?: 10L, reason, note)
                    showAddLate = false
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showAddLate = false }) { Text(s.cancel) } },
        )
    }
}

@Composable
private fun AttendanceRowCard(title: String, subtitle: String, status: String, durationMin: Long) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, OutlineSubtle),
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
            }
            StatusPill(if (durationMin > 0) "$status • ${durationMin}m" else status, tone = status)
        }
    }
}
