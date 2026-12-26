package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AddBusiness
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.Guild
import com.example.core.GuildRole
import com.example.core.MAX_GUILDS_LIMIT
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.SchoolCrestAvatar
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
import com.example.viewmodel.GuildUiState

@Composable
fun GuildPickerScreen(
    state: GuildUiState,
    onLanguageChange: (AppLanguage) -> Unit,
    onOpenGuild: (String) -> Unit,
    onLookupCode: (String) -> Unit,
    onRegisterSchool: (String, String, String, String, String, Int, Int) -> Unit,
    onSubmitApplication: (String, String, String, String, String, String, String, String, String, String, String) -> Unit,
    onSetGuildStatus: (Guild, String) -> Unit,
    onSignOut: () -> Unit,
) {
    val s = LocalStrings.current
    var codeInput by remember { mutableStateOf("") }
    var showRegisterDialog by remember { mutableStateOf(false) }
    var applyTarget by remember { mutableStateOf<Triple<String, String, String>?>(null) } // id, nameEn, nameSi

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
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SchoolCrestAvatar(size = 42.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(s.welcomeTitle, style = MaterialTheme.typography.titleLarge, color = InkPrimary)
                            Text(s.appSubtitle, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LanguageTogglePill(language = state.language, onLanguageChange = onLanguageChange)
                        IconButton(onClick = onSignOut, modifier = Modifier.testTag("picker_sign_out_btn")) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = s.signOut, tint = InkSecondary)
                        }
                    }
                }
            }

            // Quick Actions: Register New School
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = { showRegisterDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("register_school_button"),
                    ) {
                        Icon(Icons.Rounded.AddBusiness, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(s.registerNewSchool, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            // Join by Code
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, OutlineSubtle),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        SectionHeader(s.joinByCode)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = codeInput,
                                onValueChange = { codeInput = it.uppercase() },
                                placeholder = { Text(s.joinCodeHint) },
                                leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("join_code_input"),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = { onLookupCode(codeInput) },
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("lookup_code_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Rounded.Search, contentDescription = s.lookupCode)
                            }
                        }
                        state.lookedUpCode?.let { found ->
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = EmeraldSoft,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(found.nameEn, style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                                        Text(found.nameSi, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                    }
                                    if (found.status == "APPROVED") {
                                        Button(
                                            onClick = { applyTarget = Triple(found.guildId, found.nameEn, found.nameSi) },
                                            shape = RoundedCornerShape(10.dp),
                                        ) {
                                            Text(s.applyToJoin)
                                        }
                                    } else {
                                        StatusPill(found.status, tone = "PENDING")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // My School Guilds
            item { SectionHeader(s.myGuilds) }
            if (state.memberships.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = s.noRecordsYet,
                        subtitle = s.welcomeSubtitle,
                        icon = Icons.Rounded.School,
                    )
                }
            } else {
                items(state.memberships, key = { it.guildId }) { m ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, OutlineSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = m.status == "ACTIVE") { onOpenGuild(m.guildId) },
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SchoolCrestAvatar(size = 42.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (state.language == AppLanguage.SI && m.guildNameSi.isNotBlank()) m.guildNameSi else m.guildNameEn,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = InkPrimary,
                                )
                                Text(
                                    text = m.parsedRole.label(state.language),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary,
                                )
                            }
                            StatusPill(m.status, tone = if (m.status == "ACTIVE") "EMERALD" else "PENDING")
                        }
                    }
                }
            }

            // Super Admin Guild Registry (MAX_GUILDS = 30)
            if (state.isSuperAdmin) {
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.5.dp, GoldAccent),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = EmeraldPrimary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(s.superAdminPanel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            val activeCount = state.allGuilds.count { it.status == "APPROVED" }
                            Text(
                                text = "${s.slotsUsed}: $activeCount / $MAX_GUILDS_LIMIT  •  ${s.maxGuildsCaption}",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { (activeCount.toFloat() / MAX_GUILDS_LIMIT).coerceIn(0f, 1f) },
                                color = EmeraldPrimary,
                                trackColor = EmeraldSoft,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50)),
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            if (state.allGuilds.isEmpty()) {
                                Text(s.noRecordsYet, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                            } else {
                                state.allGuilds.forEach { g ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(g.displayName(state.language), style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                                            Text("${g.registrationNumber} • ${g.joinCode}", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                                        }
                                        StatusPill(g.status, tone = g.status)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        if (g.status != "APPROVED") {
                                            TextButton(onClick = { onSetGuildStatus(g, "APPROVED") }) {
                                                Text(s.approveGuild, color = EmeraldPrimary, fontWeight = FontWeight.Bold)
                                            }
                                        } else {
                                            TextButton(onClick = { onSetGuildStatus(g, "SUSPENDED") }) {
                                                Text(s.suspendGuild, color = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Approved Schools Directory
            if (state.approvedGuilds.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    SectionHeader(s.approvedSchools)
                }
                items(state.approvedGuilds, key = { it.id }) { g ->
                    val alreadyMember = state.memberships.any { it.guildId == g.id && it.status == "ACTIVE" }
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, OutlineSubtle),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(g.displayName(state.language), style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                Text("${g.registrationNumber} • ${g.joinCode}", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                            }
                            if (alreadyMember) {
                                OutlinedButton(onClick = { onOpenGuild(g.id) }, shape = RoundedCornerShape(10.dp)) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(s.openGuild)
                                }
                            } else {
                                Button(
                                    onClick = { applyTarget = Triple(g.id, g.nameEn, g.nameSi) },
                                    shape = RoundedCornerShape(10.dp),
                                ) {
                                    Text(s.applyToJoin)
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(28.dp)) }
        }
    }

    if (showRegisterDialog) {
        RegisterSchoolDialog(
            onDismiss = { showRegisterDialog = false },
            onSubmit = { nameEn, nameSi, regNo, descEn, descSi, h, m ->
                onRegisterSchool(nameEn, nameSi, regNo, descEn, descSi, h, m)
                showRegisterDialog = false
            },
        )
    }

    applyTarget?.let { (guildId, gEn, gSi) ->
        JoinApplicationDialog(
            guildName = if (state.language == AppLanguage.SI && gSi.isNotBlank()) gSi else gEn,
            onDismiss = { applyTarget = null },
            onSubmit = { adm, nEn, nSi, grade, className, role, house, notes ->
                onSubmitApplication(guildId, gEn, gSi, adm, nEn, nSi, grade, className, role, house, notes)
                applyTarget = null
            },
        )
    }
}

@Composable
private fun RegisterSchoolDialog(
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, String, String, Int, Int) -> Unit,
) {
    val s = LocalStrings.current
    var nameEn by remember { mutableStateOf("") }
    var nameSi by remember { mutableStateOf("") }
    var regNo by remember { mutableStateOf("") }
    var descEn by remember { mutableStateOf("") }
    var descSi by remember { mutableStateOf("") }
    var cutoffHour by remember { mutableIntStateOf(7) }
    var cutoffMin by remember { mutableIntStateOf(30) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.registerSchoolTitle, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(value = nameEn, onValueChange = { nameEn = it }, label = { Text(s.schoolNameEn) }, singleLine = true)
                OutlinedTextField(value = nameSi, onValueChange = { nameSi = it }, label = { Text(s.schoolNameSi) }, singleLine = true)
                OutlinedTextField(value = regNo, onValueChange = { regNo = it }, label = { Text(s.regNumber) }, singleLine = true)
                OutlinedTextField(value = descEn, onValueChange = { descEn = it }, label = { Text(s.descriptionEn) }, maxLines = 2)
                OutlinedTextField(value = descSi, onValueChange = { descSi = it }, label = { Text(s.descriptionSi) }, maxLines = 2)
                Text("${s.morningCutoff}: %02d:%02d".format(cutoffHour, cutoffMin), style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { cutoffHour = (cutoffHour - 1).coerceAtLeast(5) }) { Text("-1h") }
                    OutlinedButton(onClick = { cutoffHour = (cutoffHour + 1).coerceAtMost(10) }) { Text("+1h") }
                    OutlinedButton(onClick = { cutoffMin = (cutoffMin + 15) % 60 }) { Text("+15m") }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(nameEn, nameSi, regNo, descEn, descSi, cutoffHour, cutoffMin) },
                enabled = nameEn.trim().length >= 2 && regNo.trim().length >= 2,
            ) {
                Text(s.submitRegistration)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        },
    )
}

@Composable
fun JoinApplicationDialog(
    guildName: String,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, String, String, String, String, String) -> Unit,
) {
    val s = LocalStrings.current
    var admissionNo by remember { mutableStateOf("") }
    var fullNameEn by remember { mutableStateOf("") }
    var fullNameSi by remember { mutableStateOf("") }
    var grade by remember { mutableStateOf("12") }
    var className by remember { mutableStateOf("A") }
    var role by remember { mutableStateOf(GuildRole.PREFECT.name) }
    var house by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${s.applyToJoin}: $guildName", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(value = admissionNo, onValueChange = { admissionNo = it }, label = { Text(s.admissionNo) }, singleLine = true)
                OutlinedTextField(value = fullNameEn, onValueChange = { fullNameEn = it }, label = { Text(s.fullNameEn) }, singleLine = true)
                OutlinedTextField(value = fullNameSi, onValueChange = { fullNameSi = it }, label = { Text(s.fullNameSi) }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = grade, onValueChange = { grade = it }, label = { Text(s.grade) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = className, onValueChange = { className = it }, label = { Text(s.classLabel) }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = house, onValueChange = { house = it }, label = { Text(s.house) }, singleLine = true)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(s.notes) }, maxLines = 2)
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(admissionNo, fullNameEn, fullNameSi, grade, className, role, house, notes) },
                enabled = admissionNo.isNotBlank() && fullNameEn.trim().length >= 2 && grade.isNotBlank(),
            ) {
                Text(s.submitApplication)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        },
    )
}
