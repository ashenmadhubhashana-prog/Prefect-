package com.example.prefectqr.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorBg

@Composable
fun PrefectQrDirectoryScreen(
    state: PqrUiState,
    openAddImmediately: Boolean = false,
    onConsumeAddTrigger: () -> Unit = {},
    onSaveLeader: (StudentLeader?, String, String, String, String, PrefectPosition, String, String, String, String) -> Unit,
    onRegenerateQr: (StudentLeader) -> Unit,
    onSetStatus: (StudentLeader, String) -> Unit,
    onExportPng: (StudentLeader) -> Unit,
    onExportPdf: (StudentLeader) -> Unit,
) {
    val school = state.school ?: return
    val s = pqrStringsFor(state.language)

    var query by remember { mutableStateOf("") }
    var posFilter by remember { mutableStateOf<String?>(null) }
    var houseFilter by remember { mutableStateOf<String?>(null) }
    var gradeFilter by remember { mutableStateOf<String?>(null) }
    var classFilter by remember { mutableStateOf<String?>(null) }
    var showEditor by remember(openAddImmediately) { mutableStateOf(openAddImmediately) }
    var editTarget by remember { mutableStateOf<StudentLeader?>(null) }
    var previewTarget by remember { mutableStateOf<StudentLeader?>(null) }

    val houses = remember(state.leaders) { state.leaders.map { it.house }.filter { it.isNotBlank() }.distinct().sorted() }
    val grades = remember(state.leaders) { state.leaders.map { it.grade }.filter { it.isNotBlank() }.distinct().sorted() }
    val classes = remember(state.leaders) { state.leaders.map { it.className }.filter { it.isNotBlank() }.distinct().sorted() }

    val filtered = state.leaders.filter { l ->
        val matchesQuery = query.isBlank() ||
            l.fullName.contains(query, true) ||
            l.admissionNo.contains(query, true)
        val matchesPos = posFilter == null || l.position == posFilter
        val matchesHouse = houseFilter == null || l.house == houseFilter
        val matchesGrade = gradeFilter == null || l.grade == gradeFilter
        val matchesClass = classFilter == null || l.className == classFilter
        matchesQuery && matchesPos && matchesHouse && matchesGrade && matchesClass
    }

    Box(modifier = Modifier.fillMaxSize().background(CanvasOffWhite), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 760.dp).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Text("${s.navDirectory} (${filtered.size})", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = InkPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(s.searchHint) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("directory_search_input"),
                )
            }

            // Position filter chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(selected = posFilter == null, onClick = { posFilter = null }, label = { Text(s.allFilter) })
                    }
                    items(PrefectPosition.entries) { p ->
                        FilterChip(
                            selected = posFilter == p.name,
                            onClick = { posFilter = if (posFilter == p.name) null else p.name },
                            label = { Text(p.label(state.language), style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }

            // Grade, Class & House quick filter row
            if (grades.isNotEmpty() || classes.isNotEmpty() || houses.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(grades) { g ->
                            FilterChip(selected = gradeFilter == g, onClick = { gradeFilter = if (gradeFilter == g) null else g }, label = { Text("Gr $g") })
                        }
                        items(classes) { c ->
                            FilterChip(selected = classFilter == c, onClick = { classFilter = if (classFilter == c) null else c }, label = { Text("Class $c") })
                        }
                        items(houses) { h ->
                            FilterChip(selected = houseFilter == h, onClick = { houseFilter = if (houseFilter == h) null else h }, label = { Text(h) })
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = PureWhite), border = BorderStroke(1.dp, OutlineSubtle)) {
                        Text(s.emptyLeaders, color = InkSecondary, modifier = Modifier.padding(20.dp))
                    }
                }
            } else {
                items(filtered, key = { it.id }) { l ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, OutlineSubtle),
                        modifier = Modifier.fillMaxWidth().clickable { previewTarget = l },
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Base64CircleAvatar(l.photoBase64, l.fullName, 54.dp, if (l.status == "ACTIVE") GoldAccent else OutlineSubtle)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(l.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = InkPrimary)
                                Text(
                                    "${l.parsedPosition.label(state.language)} • ADM ${l.admissionNo} • ${l.gradeAndClass}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 5.dp)) {
                                    if (l.house.isNotBlank()) {
                                        Surface(shape = RoundedCornerShape(50), color = GoldSoft) {
                                            Text(l.house, style = MaterialTheme.typography.labelSmall, color = GoldOnContainer, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = if (l.qrStatus == "ACTIVE" && l.status == "ACTIVE") EmeraldSoft else StatusErrorBg,
                                    ) {
                                        Text(
                                            text = if (l.qrStatus == "ACTIVE" && l.status == "ACTIVE") s.qrActive else s.qrRevoked,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (l.qrStatus == "ACTIVE" && l.status == "ACTIVE") EmeraldPrimary else StatusError,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                            IconButton(onClick = { previewTarget = l }) {
                                Icon(Icons.Rounded.Badge, contentDescription = "View ID Card", tint = EmeraldPrimary)
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(84.dp)) }
        }

        FloatingActionButton(
            onClick = {
                editTarget = null
                showEditor = true
            },
            containerColor = EmeraldPrimary,
            contentColor = PureWhite,
            modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp).testTag("dir_add_leader_fab"),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = s.addLeader)
        }
    }

    // Student Leader Card & Actions Dialog
    previewTarget?.let { l ->
        AlertDialog(
            onDismissRequest = { previewTarget = null },
            title = { Text(l.fullName, fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LeaderIdCardPreview(school = school, leader = l, language = state.language)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(onClick = { onExportPng(l) }, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("PNG")
                        }
                        OutlinedButton(onClick = { onExportPdf(l) }, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("PDF")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                editTarget = l
                                previewTarget = null
                                showEditor = true
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(s.edit)
                        }
                        OutlinedButton(
                            onClick = {
                                onRegenerateQr(l)
                                previewTarget = null
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("QR")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                onSetStatus(l, if (l.status == "ACTIVE") "INACTIVE" else "ACTIVE")
                                previewTarget = null
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(if (l.status == "ACTIVE") s.deactivate else s.activate)
                        }
                        OutlinedButton(
                            onClick = {
                                onSetStatus(l, "DELETED")
                                previewTarget = null
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = null, tint = StatusError, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(s.delete, color = StatusError)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { previewTarget = null }) { Text(s.close) } },
        )
    }

    if (showEditor) {
        LeaderEditorDialog(
            existing = editTarget,
            language = state.language,
            onDismiss = {
                showEditor = false
                onConsumeAddTrigger()
            },
            onSave = { name, adm, gr, cl, pos, house, phone, notes, photo ->
                onSaveLeader(editTarget, name, adm, gr, cl, pos, house, phone, notes, photo)
                showEditor = false
                onConsumeAddTrigger()
            },
        )
    }
}

@Composable
private fun LeaderEditorDialog(
    existing: StudentLeader?,
    language: com.example.core.AppLanguage,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, PrefectPosition, String, String, String, String) -> Unit,
) {
    val context = LocalContext.current
    val s = pqrStringsFor(language)
    var fullName by remember { mutableStateOf(existing?.fullName.orEmpty()) }
    var admissionNo by remember { mutableStateOf(existing?.admissionNo.orEmpty()) }
    var grade by remember { mutableStateOf(existing?.grade ?: "12") }
    var className by remember { mutableStateOf(existing?.className ?: "A") }
    var position by remember { mutableStateOf(existing?.parsedPosition ?: PrefectPosition.PREFECT) }
    var house by remember { mutableStateOf(existing?.house.orEmpty()) }
    var phone by remember { mutableStateOf(existing?.phone.orEmpty()) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var photoBase64 by remember { mutableStateOf(existing?.photoBase64.orEmpty()) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            PrefectQrImageUtils.uriToCompactBase64(context, uri, maxDimPx = 240, quality = 70)?.let {
                photoBase64 = it
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) s.addLeader else s.edit, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Base64CircleAvatar(photoBase64, fullName.ifBlank { "P" }, 56.dp, GoldAccent)
                    OutlinedButton(
                        onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(s.uploadPhoto)
                    }
                }
                OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text(s.fullName) }, singleLine = true)
                OutlinedTextField(value = admissionNo, onValueChange = { admissionNo = it }, label = { Text(s.admissionNo) }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = grade, onValueChange = { grade = it }, label = { Text(s.grade) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = className, onValueChange = { className = it }, label = { Text(s.className) }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Text(s.position, style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PrefectPosition.entries) { p ->
                        FilterChip(
                            selected = position == p,
                            onClick = { position = p },
                            label = { Text(p.label(language), style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
                OutlinedTextField(value = house, onValueChange = { house = it }, label = { Text(s.house) }, singleLine = true)
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(s.phoneOptional) }, singleLine = true)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(s.notesOptional) }, maxLines = 2)
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(fullName, admissionNo, grade, className, position, house, phone, notes, photoBase64) },
                enabled = fullName.trim().length >= 2 && admissionNo.isNotBlank() && grade.isNotBlank(),
            ) { Text(s.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } },
    )
}
