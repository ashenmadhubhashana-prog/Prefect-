package com.example.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.SafeguardingReferral
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.CanvasOffWhite
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldSoft
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.LocalStrings
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusError
import com.example.viewmodel.GuildUiState

@Composable
fun MoreScreen(
    state: GuildUiState,
    initialSection: String = "SAFEGUARDING",
    onLanguageChange: (AppLanguage) -> Unit,
    onSwitchGuild: () -> Unit,
    onSignOut: () -> Unit,
    onSubmitSafeguarding: (String, String, String, String, String, String) -> Unit,
    onUpdateSafeguarding: (String, String, String, String) -> Unit,
    onPostNotice: (String, String, String, String, String, Boolean) -> Unit,
    onDeleteNotice: (String) -> Unit,
    onAddDocument: (String, String, String, String, String, String) -> Unit,
    onUpdateSettings: (String, String, String, String, Int, Int, String, String, String) -> Unit,
) {
    val s = LocalStrings.current
    val guild = state.activeGuild ?: return
    var section by remember(initialSection) { mutableStateOf(initialSection) }
    var showNewReferral by remember { mutableStateOf(false) }
    var editReferral by remember { mutableStateOf<SafeguardingReferral?>(null) }
    var showNewNotice by remember { mutableStateOf(false) }
    var showNewDoc by remember { mutableStateOf(false) }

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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(s.navMore, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = InkPrimary)
                    LanguageTogglePill(language = state.language, onLanguageChange = onLanguageChange)
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = section == "SAFEGUARDING", onClick = { section = "SAFEGUARDING" }, label = { Text(s.actionSafeguarding) })
                    FilterChip(selected = section == "NOTICES", onClick = { section = "NOTICES" }, label = { Text(s.noticesTab) })
                    FilterChip(selected = section == "DOCS", onClick = { section = "DOCS" }, label = { Text(s.docsTab) })
                    if (state.canManageAdmin) {
                        FilterChip(selected = section == "SETTINGS", onClick = { section = "SETTINGS" }, label = { Text("Settings") })
                    }
                }
            }

            when (section) {
                "SAFEGUARDING" -> {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = GoldSoft),
                            border = BorderStroke(1.dp, GoldAccent),
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = InkPrimary)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(s.safeguardingTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = InkPrimary)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(s.safeguardingSubtitle, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    onClick = { showNewReferral = true },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("new_safeguarding_button"),
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(s.newReferral)
                                }
                            }
                        }
                    }
                    if (state.safeguarding.isEmpty()) {
                        item { EmptyStateCard(s.noRecordsYet, icon = Icons.Rounded.Shield) }
                    } else {
                        items(state.safeguarding, key = { it.id }) { ref ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = PureWhite),
                                border = BorderStroke(1.dp, OutlineSubtle),
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text("${ref.subjectRef} (Gr ${ref.grade})", style = MaterialTheme.typography.titleSmall, color = InkPrimary, modifier = Modifier.weight(1f))
                                        StatusPill(ref.urgency, tone = ref.urgency)
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(ref.supportNeeded, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        StatusPill("${ref.category} • ${ref.status}", tone = "EMERALD")
                                        if (state.canManageAdmin) {
                                            TextButton(onClick = { editReferral = ref }) { Text(s.edit) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                "NOTICES" -> {
                    item {
                        SectionHeader(s.noticesTab) {
                            if (state.canActAsOfficer) {
                                Button(onClick = { showNewNotice = true }, shape = RoundedCornerShape(10.dp)) {
                                    Text(s.addNotice)
                                }
                            }
                        }
                    }
                    if (state.notices.isEmpty()) {
                        item { EmptyStateCard(s.noRecordsYet, icon = Icons.Rounded.Campaign) }
                    } else {
                        items(state.notices, key = { it.id }) { n ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = PureWhite),
                                border = BorderStroke(1.dp, if (n.pinned) GoldAccent else OutlineSubtle),
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(n.displayTitle(state.language), style = MaterialTheme.typography.titleSmall, color = InkPrimary, modifier = Modifier.weight(1f))
                                        StatusPill(n.priority, tone = if (n.priority == "URGENT") "ERROR" else "EMERALD")
                                        if (state.canManageAdmin) {
                                            IconButton(onClick = { onDeleteNotice(n.id) }) {
                                                Icon(Icons.Rounded.Delete, contentDescription = s.delete, tint = StatusError)
                                            }
                                        }
                                    }
                                    Text(n.displayBody(state.language), style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                    Text("— ${n.authorName}", style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary, modifier = Modifier.padding(top = 6.dp))
                                }
                            }
                        }
                    }
                }

                "DOCS" -> {
                    item {
                        SectionHeader(s.docsTab) {
                            if (state.canActAsOfficer) {
                                Button(onClick = { showNewDoc = true }, shape = RoundedCornerShape(10.dp)) {
                                    Text(s.addDocument)
                                }
                            }
                        }
                    }
                    if (state.documents.isEmpty()) {
                        item { EmptyStateCard(s.noRecordsYet, icon = Icons.Rounded.Description) }
                    } else {
                        items(state.documents, key = { it.id }) { doc ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = PureWhite),
                                border = BorderStroke(1.dp, OutlineSubtle),
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(doc.displayTitle(state.language), style = MaterialTheme.typography.titleSmall, color = InkPrimary, modifier = Modifier.weight(1f))
                                        StatusPill("${doc.category} • ${doc.version}", tone = "EMERALD")
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(doc.summary, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                }
                            }
                        }
                    }
                }

                "SETTINGS" -> {
                    item {
                        var nameEn by remember(guild.id) { mutableStateOf(guild.nameEn) }
                        var nameSi by remember(guild.id) { mutableStateOf(guild.nameSi) }
                        var descEn by remember(guild.id) { mutableStateOf(guild.descriptionEn) }
                        var descSi by remember(guild.id) { mutableStateOf(guild.descriptionSi) }
                        var hour by remember(guild.id) { mutableIntStateOf(guild.morningCutoffHour.toInt()) }
                        var min by remember(guild.id) { mutableIntStateOf(guild.morningCutoffMinute.toInt()) }
                        var approvalMode by remember(guild.id) { mutableStateOf(guild.approvalMode) }

                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = PureWhite),
                            border = BorderStroke(1.dp, OutlineSubtle),
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Settings, contentDescription = null, tint = EmeraldPrimary)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(s.schoolSettings, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                OutlinedTextField(value = nameEn, onValueChange = { nameEn = it }, label = { Text(s.schoolNameEn) }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = nameSi, onValueChange = { nameSi = it }, label = { Text(s.schoolNameSi) }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = descEn, onValueChange = { descEn = it }, label = { Text(s.descriptionEn) }, modifier = Modifier.fillMaxWidth())
                                Text("${s.morningCutoff}: %02d:%02d".format(hour, min), style = MaterialTheme.typography.labelMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { hour = (hour - 1).coerceAtLeast(5) }) { Text("-1h") }
                                    OutlinedButton(onClick = { hour = (hour + 1).coerceAtMost(10) }) { Text("+1h") }
                                    OutlinedButton(onClick = { min = (min + 15) % 60 }) { Text("+15m") }
                                }
                                Text(s.approvalMode, style = MaterialTheme.typography.labelMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(selected = approvalMode == "ADMIN_ONLY", onClick = { approvalMode = "ADMIN_ONLY" }, label = { Text(s.approvalAdminOnly) })
                                    FilterChip(selected = approvalMode == "OFFICER_OR_ADMIN", onClick = { approvalMode = "OFFICER_OR_ADMIN" }, label = { Text(s.approvalOfficerOrAdmin) })
                                }
                                Button(
                                    onClick = {
                                        onUpdateSettings(nameEn, nameSi, descEn, descSi, hour, min, approvalMode, guild.crestPreset, guild.bannerPreset)
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                ) { Text(s.save) }
                            }
                        }
                    }
                }
            }

            // Account & School Actions
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onSwitchGuild,
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(s.switchSchool, maxLines = 1)
                    }
                    Button(
                        onClick = onSignOut,
                        colors = ButtonDefaults.buttonColors(containerColor = StatusError),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("more_sign_out_button"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(s.signOut)
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showNewReferral) {
        var subject by remember { mutableStateOf("") }
        var grade by remember { mutableStateOf("10") }
        var category by remember { mutableStateOf("WELLBEING") }
        var urgency by remember { mutableStateOf("ROUTINE") }
        var support by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewReferral = false },
            title = { Text(s.newReferral, fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text(s.subjectRef) }, singleLine = true)
                    OutlinedTextField(value = grade, onValueChange = { grade = it }, label = { Text(s.grade) }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("ROUTINE", "PRIORITY", "IMMEDIATE").forEach { u ->
                            FilterChip(selected = urgency == u, onClick = { urgency = u }, label = { Text(u, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                    OutlinedTextField(value = support, onValueChange = { support = it }, label = { Text(s.supportNeeded) }, maxLines = 3)
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text(s.nonPunitiveNote) }, maxLines = 2)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSubmitSafeguarding(subject, grade, category, urgency, support, note)
                        showNewReferral = false
                    },
                    enabled = subject.trim().length >= 2 && support.trim().length >= 4,
                ) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showNewReferral = false }) { Text(s.cancel) } },
        )
    }

    editReferral?.let { r ->
        var status by remember { mutableStateOf(r.status) }
        var assigned by remember { mutableStateOf(r.assignedToName) }
        var note by remember { mutableStateOf(r.nonPunitiveNote) }
        AlertDialog(
            onDismissRequest = { editReferral = null },
            title = { Text("Update Referral", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("OPEN", "IN_REVIEW", "SUPPORT_ACTIVE", "CLOSED").forEach { st ->
                            FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.take(7), style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                    OutlinedTextField(value = assigned, onValueChange = { assigned = it }, label = { Text(s.assignedTo) })
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text(s.nonPunitiveNote) }, maxLines = 3)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateSafeguarding(r.id, status, assigned, note)
                    editReferral = null
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { editReferral = null }) { Text(s.cancel) } },
        )
    }

    if (showNewNotice) {
        var tEn by remember { mutableStateOf("") }
        var tSi by remember { mutableStateOf("") }
        var bEn by remember { mutableStateOf("") }
        var bSi by remember { mutableStateOf("") }
        var priority by remember { mutableStateOf("NORMAL") }
        var pinned by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showNewNotice = false },
            title = { Text(s.addNotice, fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = tEn, onValueChange = { tEn = it }, label = { Text(s.titleEn) })
                    OutlinedTextField(value = tSi, onValueChange = { tSi = it }, label = { Text(s.titleSi) })
                    OutlinedTextField(value = bEn, onValueChange = { bEn = it }, label = { Text(s.bodyEn) }, maxLines = 3)
                    OutlinedTextField(value = bSi, onValueChange = { bSi = it }, label = { Text(s.bodySi) }, maxLines = 3)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("NORMAL", "IMPORTANT", "URGENT").forEach { p ->
                            FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = pinned, onCheckedChange = { pinned = it })
                        Text(s.pinNotice)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onPostNotice(tEn, tSi, bEn, bSi, priority, pinned)
                        showNewNotice = false
                    },
                    enabled = tEn.trim().length >= 2 && bEn.trim().length >= 2,
                ) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showNewNotice = false }) { Text(s.cancel) } },
        )
    }

    if (showNewDoc) {
        var tEn by remember { mutableStateOf("") }
        var tSi by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("CHARTER") }
        var version by remember { mutableStateOf("v1.0") }
        var summary by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewDoc = false },
            title = { Text(s.addDocument, fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = tEn, onValueChange = { tEn = it }, label = { Text(s.titleEn) })
                    OutlinedTextField(value = tSi, onValueChange = { tSi = it }, label = { Text(s.titleSi) })
                    OutlinedTextField(value = version, onValueChange = { version = it }, label = { Text(s.docVersion) })
                    OutlinedTextField(value = summary, onValueChange = { summary = it }, label = { Text(s.docSummary) }, maxLines = 3)
                    OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text(s.docUrl) })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddDocument(tEn, tSi, category, version, summary, url)
                        showNewDoc = false
                    },
                    enabled = tEn.trim().length >= 2,
                ) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showNewDoc = false }) { Text(s.cancel) } },
        )
    }
}
