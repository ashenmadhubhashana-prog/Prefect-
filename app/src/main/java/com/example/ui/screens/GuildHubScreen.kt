package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.GuildRole
import com.example.core.House
import com.example.core.Member
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.QrIdCardView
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
import com.example.util.QrUtils
import com.example.viewmodel.GuildUiState

@Composable
fun GuildHubScreen(
    state: GuildUiState,
    initialTab: Int = 0,
    onSaveMember: (Member?, String, String, String, String, String, GuildRole, String, String, String) -> Unit,
    onRotateQr: (Member) -> Unit,
    onSetQrRevoked: (Member, Boolean) -> Unit,
    onExportCardPng: (Member) -> Unit,
    onReviewApplication: (com.example.core.JoinApplication, Boolean) -> Unit,
    onAddHouse: (String, String, String, String) -> Unit,
    onAwardPoints: (House, Member?, Long, String) -> Unit,
    onCreateDuty: (String, String, String, String, String, String, String, List<String>) -> Unit,
) {
    val s = LocalStrings.current
    val guild = state.activeGuild ?: return
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedMemberForCard by remember { mutableStateOf<Member?>(null) }
    var memberToEdit by remember { mutableStateOf<Member?>(null) }
    var showAddMember by remember { mutableStateOf(false) }
    var showAddHouse by remember { mutableStateOf(false) }
    var houseForPoints by remember { mutableStateOf<House?>(null) }
    var showAddDuty by remember { mutableStateOf(false) }

    val tabs = listOf(s.tabDirectory, s.tabApplications, s.tabHouses, s.tabDuties)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasOffWhite),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
        ) {
            SecondaryTabRow(
                selectedTabIndex = selectedTab,
                containerColor = PureWhite,
                contentColor = EmeraldPrimary,
            ) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = {
                            Text(
                                title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Medium,
                            )
                        },
                        modifier = Modifier.testTag("guild_tab_$idx"),
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { Spacer(modifier = Modifier.height(6.dp)) }

                when (selectedTab) {
                    // Directory
                    0 -> {
                        item {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text(s.search) },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        val filtered = state.members.filter {
                            searchQuery.isBlank() ||
                                it.fullNameEn.contains(searchQuery, true) ||
                                it.fullNameSi.contains(searchQuery, true) ||
                                it.admissionNo.contains(searchQuery, true) ||
                                it.houseName.contains(searchQuery, true) ||
                                it.gradeAndClass.contains(searchQuery, true)
                        }
                        if (filtered.isEmpty()) {
                            item { EmptyStateCard(s.noRecordsYet, icon = Icons.Rounded.Group) }
                        } else {
                            items(filtered, key = { it.id }) { m ->
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                                    border = BorderStroke(1.dp, OutlineSubtle),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedMemberForCard = m },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(if (m.qrRevoked) GoldSoft else EmeraldSoft),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = m.fullNameEn.take(2).uppercase(),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (m.qrRevoked) GoldOnContainer else EmeraldPrimary,
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(m.displayName(state.language), style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                            Text(
                                                "${m.parsedRole.label(state.language)} • ADM ${m.admissionNo} • ${m.gradeAndClass}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = InkSecondary,
                                            )
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.padding(top = 4.dp),
                                            ) {
                                                StatusPill(m.houseName.ifBlank { "General" }, tone = "EMERALD")
                                                StatusPill("${m.points} pts", tone = "GOLD")
                                                if (m.qrRevoked) StatusPill(s.qrRevokedLabel, tone = "REVOKED")
                                            }
                                        }
                                        IconButton(onClick = { selectedMemberForCard = m }) {
                                            Icon(Icons.Rounded.Badge, contentDescription = s.viewQrCard, tint = EmeraldPrimary)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Applications
                    1 -> {
                        if (state.applications.isEmpty()) {
                            item { EmptyStateCard(s.noRecordsYet, icon = Icons.Rounded.HowToReg) }
                        } else {
                            items(state.applications, key = { it.id }) { app ->
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                                    border = BorderStroke(1.dp, OutlineSubtle),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(app.fullNameEn, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                                val gc = if (app.className.isNotBlank()) "Gr ${app.grade}-${app.className}" else "Gr ${app.grade}"
                                                Text("ADM ${app.admissionNo} • $gc • ${app.houseName}", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                            }
                                            StatusPill(app.status, tone = app.status)
                                        }
                                        if (app.notes.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(app.notes, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                        }
                                        if (state.canApproveApps && app.status == "PENDING") {
                                            Spacer(modifier = Modifier.height(10.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Button(
                                                    onClick = { onReviewApplication(app, true) },
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.weight(1f),
                                                ) {
                                                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(s.approve)
                                                }
                                                OutlinedButton(
                                                    onClick = { onReviewApplication(app, false) },
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.weight(1f),
                                                ) {
                                                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp), tint = StatusError)
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(s.reject, color = StatusError)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Houses & Audited Points
                    2 -> {
                        if (state.houses.isEmpty()) {
                            item { EmptyStateCard(s.noRecordsYet, icon = Icons.Rounded.EmojiEvents) }
                        } else {
                            items(state.houses, key = { it.id }) { house ->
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
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(EmeraldSoft),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = EmeraldPrimary)
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(house.displayName(state.language), style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                            if (house.captainName.isNotBlank()) {
                                                Text(house.captainName, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("${house.points}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                                            if (state.canActAsOfficer) {
                                                TextButton(onClick = { houseForPoints = house }) {
                                                    Text(s.awardPoints, style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (state.pointLogs.isNotEmpty()) {
                            item {
                                Spacer(modifier = Modifier.height(6.dp))
                                SectionHeader(s.pointsLedger)
                            }
                            items(state.pointLogs.take(15), key = { it.id }) { log ->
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
                                            Text("${log.houseName} — ${log.reason}", style = MaterialTheme.typography.bodyMedium, color = InkPrimary)
                                            Text(log.awardedByName.ifBlank { "Officer" }, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                                        }
                                        StatusPill(
                                            text = if (log.delta > 0) "+${log.delta}" else "${log.delta}",
                                            tone = if (log.delta > 0) "EMERALD" else "ERROR",
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Duties
                    3 -> {
                        if (state.duties.isEmpty()) {
                            item { EmptyStateCard(s.noRecordsYet, icon = Icons.Rounded.EventNote) }
                        } else {
                            items(state.duties, key = { it.id }) { duty ->
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                                    border = BorderStroke(1.dp, OutlineSubtle),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(duty.displayTitle(state.language), style = MaterialTheme.typography.titleMedium, color = InkPrimary, modifier = Modifier.weight(1f))
                                            StatusPill(duty.dutyType, tone = if (duty.dutyType == "SPECIAL") "GOLD" else "EMERALD")
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text("${duty.location} • ${duty.dutyDate} (${duty.startTime}–${duty.endTime})", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                        Text("${s.assignedPrefects}: ${duty.assignedMemberIds.size}", style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary, modifier = Modifier.padding(top = 4.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(84.dp)) }
            }
        }

        // Contextual FAB
        if ((selectedTab == 0 && state.canManageAdmin) ||
            (selectedTab == 2 && state.canManageAdmin) ||
            (selectedTab == 3 && state.canActAsOfficer)
        ) {
            FloatingActionButton(
                onClick = {
                    when (selectedTab) {
                        0 -> {
                            memberToEdit = null
                            showAddMember = true
                        }
                        2 -> showAddHouse = true
                        3 -> showAddDuty = true
                    }
                },
                containerColor = EmeraldPrimary,
                contentColor = PureWhite,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(18.dp)
                    .testTag("guild_fab_add"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = s.add)
            }
        }
    }

    // Member QR Card Modal
    selectedMemberForCard?.let { m ->
        AlertDialog(
            onDismissRequest = { selectedMemberForCard = null },
            title = { Text(s.viewQrCard, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    QrIdCardView(guild = guild, member = m, language = state.language)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { onExportCardPng(m) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(s.exportPng)
                        }
                        if (state.canActAsOfficer) {
                            OutlinedButton(
                                onClick = {
                                    onRotateQr(m)
                                    selectedMemberForCard = null
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Rotate")
                            }
                        }
                    }
                    if (state.canActAsOfficer) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = {
                                    onSetQrRevoked(m, !m.qrRevoked)
                                    selectedMemberForCard = null
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(16.dp), tint = StatusError)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (m.qrRevoked) s.reinstateQr else s.revokeQr, color = StatusError)
                            }
                            if (state.canManageAdmin) {
                                OutlinedButton(
                                    onClick = {
                                        memberToEdit = m
                                        selectedMemberForCard = null
                                        showAddMember = true
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                ) {
                                    Text(s.edit)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selectedMemberForCard = null }) { Text(s.close) } },
        )
    }

    if (showAddMember) {
        MemberEditorDialog(
            existing = memberToEdit,
            houses = state.houses,
            onDismiss = { showAddMember = false },
            onSave = { adm, nEn, nSi, grade, className, role, hId, hName, notes ->
                onSaveMember(memberToEdit, adm, nEn, nSi, grade, className, role, hId, hName, notes)
                showAddMember = false
            },
        )
    }

    if (showAddHouse) {
        AddHouseDialog(
            onDismiss = { showAddHouse = false },
            onSave = { nEn, nSi, captain ->
                onAddHouse(nEn, nSi, "#0B5D34", captain)
                showAddHouse = false
            },
        )
    }

    houseForPoints?.let { house ->
        AwardPointsDialog(
            house = house,
            members = state.members,
            onDismiss = { houseForPoints = null },
            onSubmit = { member, delta, reason ->
                onAwardPoints(house, member, delta, reason)
                houseForPoints = null
            },
        )
    }

    if (showAddDuty) {
        AddDutyDialog(
            members = state.members,
            onDismiss = { showAddDuty = false },
            onSave = { tEn, tSi, loc, date, start, end, type, ids ->
                onCreateDuty(tEn, tSi, loc, date, start, end, type, ids)
                showAddDuty = false
            },
        )
    }
}

@Composable
private fun MemberEditorDialog(
    existing: Member?,
    houses: List<House>,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, GuildRole, String, String, String) -> Unit,
) {
    val s = LocalStrings.current
    var adm by remember { mutableStateOf(existing?.admissionNo.orEmpty()) }
    var nEn by remember { mutableStateOf(existing?.fullNameEn.orEmpty()) }
    var nSi by remember { mutableStateOf(existing?.fullNameSi.orEmpty()) }
    var grade by remember { mutableStateOf(existing?.grade ?: "12") }
    var className by remember { mutableStateOf(existing?.className ?: "A") }
    var role by remember { mutableStateOf(existing?.parsedRole ?: GuildRole.PREFECT) }
    var houseName by remember { mutableStateOf(existing?.houseName ?: houses.firstOrNull()?.nameEn.orEmpty()) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) s.addPrefect else s.edit, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = adm, onValueChange = { adm = it }, label = { Text(s.admissionNo) }, singleLine = true)
                OutlinedTextField(value = nEn, onValueChange = { nEn = it }, label = { Text(s.fullNameEn) }, singleLine = true)
                OutlinedTextField(value = nSi, onValueChange = { nSi = it }, label = { Text(s.fullNameSi) }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = grade, onValueChange = { grade = it }, label = { Text(s.grade) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = className, onValueChange = { className = it }, label = { Text(s.classLabel) }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = houseName, onValueChange = { houseName = it }, label = { Text(s.house) }, singleLine = true)
                Text(s.role, style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(
                        listOf(
                            GuildRole.PREFECT,
                            GuildRole.DEPUTY_HEAD_PREFECT,
                            GuildRole.HEAD_PREFECT,
                            GuildRole.TEACHER,
                            GuildRole.SCHOOL_ADMIN,
                        )
                    ) { r ->
                        FilterChip(
                            selected = role == r,
                            onClick = { role = r },
                            label = { Text(r.label(com.example.core.AppLanguage.EN), style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(s.notes) }, maxLines = 2)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val matchedHouse = houses.firstOrNull { it.nameEn.equals(houseName, true) }
                    onSave(adm, nEn, nSi, grade, className, role, matchedHouse?.id.orEmpty(), houseName, notes)
                },
                enabled = adm.isNotBlank() && nEn.trim().length >= 2 && grade.isNotBlank(),
            ) { Text(s.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } },
    )
}

@Composable
private fun AddHouseDialog(onDismiss: () -> Unit, onSave: (String, String, String) -> Unit) {
    val s = LocalStrings.current
    var nEn by remember { mutableStateOf("") }
    var nSi by remember { mutableStateOf("") }
    var captain by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.addHouse, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = nEn, onValueChange = { nEn = it }, label = { Text("House Name (EN)") }, singleLine = true)
                OutlinedTextField(value = nSi, onValueChange = { nSi = it }, label = { Text("House Name (SI)") }, singleLine = true)
                OutlinedTextField(value = captain, onValueChange = { captain = it }, label = { Text("Captain Name") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(onClick = { onSave(nEn, nSi, captain) }, enabled = nEn.isNotBlank()) { Text(s.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } },
    )
}

@Composable
private fun AwardPointsDialog(
    house: House,
    members: List<Member>,
    onDismiss: () -> Unit,
    onSubmit: (Member?, Long, String) -> Unit,
) {
    val s = LocalStrings.current
    var deltaText by remember { mutableStateOf("10") }
    var reason by remember { mutableStateOf("") }
    var selectedMember by remember { mutableStateOf<Member?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${s.awardPoints}: ${house.nameEn}", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = deltaText, onValueChange = { deltaText = it }, label = { Text(s.pointsDelta) }, singleLine = true)
                OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text(s.pointsReason) }, maxLines = 2)
                if (members.isNotEmpty()) {
                    Text("Optional prefect link:", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = selectedMember == null, onClick = { selectedMember = null }, label = { Text("House") })
                        members.filter { it.houseId == house.id || it.houseName.equals(house.nameEn, true) }.take(2).forEach { m ->
                            FilterChip(
                                selected = selectedMember?.id == m.id,
                                onClick = { selectedMember = m },
                                label = { Text(m.fullNameEn.substringBefore(" "), maxLines = 1) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            val delta = deltaText.toLongOrNull() ?: 0L
            Button(
                onClick = { onSubmit(selectedMember, delta, reason) },
                enabled = delta != 0L && delta in -500..500 && reason.trim().length >= 2,
            ) { Text(s.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } },
    )
}

@Composable
private fun AddDutyDialog(
    members: List<Member>,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, String, List<String>) -> Unit,
) {
    val s = LocalStrings.current
    var tEn by remember { mutableStateOf("") }
    var tSi by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("Main Gate") }
    var date by remember { mutableStateOf(QrUtils.todayDateKey()) }
    var start by remember { mutableStateOf("07:00") }
    var end by remember { mutableStateOf("08:30") }
    var type by remember { mutableStateOf("SPECIAL") }
    val selectedIds = remember { mutableStateListOf<String>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.addDuty, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = tEn, onValueChange = { tEn = it }, label = { Text(s.dutyTitleEn) }, singleLine = true)
                OutlinedTextField(value = tSi, onValueChange = { tSi = it }, label = { Text(s.dutyTitleSi) }, singleLine = true)
                OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text(s.dutyLocation) }, singleLine = true)
                OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = start, onValueChange = { start = it }, label = { Text(s.startTime) }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = end, onValueChange = { end = it }, label = { Text(s.endTime) }, modifier = Modifier.weight(1f), singleLine = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = type == "MORNING", onClick = { type = "MORNING" }, label = { Text(s.dutyTypeMorning) })
                    FilterChip(selected = type == "SPECIAL", onClick = { type = "SPECIAL" }, label = { Text(s.dutyTypeSpecial) })
                }
                if (members.isNotEmpty()) {
                    Text(s.selectPrefects, style = MaterialTheme.typography.labelMedium)
                    members.take(8).forEach { m ->
                        val checked = selectedIds.contains(m.id)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (checked) selectedIds.remove(m.id) else selectedIds.add(m.id)
                                },
                        ) {
                            Checkbox(checked = checked, onCheckedChange = {
                                if (it) selectedIds.add(m.id) else selectedIds.remove(m.id)
                            })
                            Text("${m.fullNameEn} (${m.admissionNo})", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(tEn, tSi, location, date, start, end, type, selectedIds.toList()) },
                enabled = tEn.trim().length >= 2 && Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(date),
            ) { Text(s.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } },
    )
}
