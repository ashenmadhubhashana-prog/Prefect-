package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AssignmentTurnedIn
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.AppLanguage
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.MetricTile
import com.example.ui.components.SchoolCrestAvatar
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.CanvasOffWhite
import com.example.ui.theme.EmeraldDark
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
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.util.QrUtils
import com.example.viewmodel.GuildUiState

@Composable
fun DashboardScreen(
    state: GuildUiState,
    onLanguageChange: (AppLanguage) -> Unit,
    onSwitchGuild: () -> Unit,
    onNavigateToScan: () -> Unit,
    onNavigateToCards: () -> Unit,
    onNavigateToApps: () -> Unit,
    onNavigateToSafeguarding: () -> Unit,
    onNavigateToNotices: () -> Unit,
    onCopyToast: (String) -> Unit,
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val guild = state.activeGuild ?: return
    val today = QrUtils.todayDateKey()
    val todayAttendance = state.attendance.filter { it.dateKey == today }
    val presentCount = todayAttendance.count { it.recordType == "MORNING" && it.status == "PRESENT" }
    val lateCount = todayAttendance.count { it.recordType == "MORNING" && it.status == "LATE" }
    val totalMembersCount = state.members.size
    val absentCount = (totalMembersCount - presentCount - lateCount).coerceAtLeast(0)
    val activeDutiesCount = state.duties.count { it.dutyDate == today }
    val offlineCount = state.offlineQueue.count { it.guildId == guild.id }
    val pendingAppsCount = state.applications.count { it.status == "PENDING" }

    val bannerPreview = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_guild_banner)
    } else null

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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Spacer(modifier = Modifier.height(8.dp))
                // Emerald School Branded Hero Card
                Card(
                    shape = RoundedCornerShape(22.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(EmeraldPrimary),
                    ) {
                        AsyncImage(
                            model = R.drawable.img_guild_banner,
                            contentDescription = "School banner",
                            placeholder = bannerPreview,
                            error = bannerPreview,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.matchParentSize(),
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            EmeraldDark.copy(alpha = 0.92f),
                                            EmeraldPrimary.copy(alpha = 0.78f),
                                        )
                                    )
                                ),
                        )
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    SchoolCrestAvatar(size = 50.dp)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = guild.displayName(state.language),
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = PureWhite,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${state.activeRole.label(state.language)} • ${guild.registrationNumber}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PureWhite.copy(alpha = 0.85f),
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    LanguageTogglePill(
                                        language = state.language,
                                        onLanguageChange = onLanguageChange,
                                        darkBackground = true,
                                    )
                                    IconButton(
                                        onClick = onSwitchGuild,
                                        modifier = Modifier.testTag("switch_guild_header_btn"),
                                    ) {
                                        Icon(
                                            Icons.Rounded.SwapHoriz,
                                            contentDescription = s.switchSchool,
                                            tint = PureWhite,
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = GoldAccent,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    ) {
                                        Icon(Icons.Rounded.Schedule, contentDescription = null, tint = InkPrimary, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "${s.cutoffPrefix} ${guild.cutoffFormatted}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = InkPrimary,
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = PureWhite.copy(alpha = 0.16f),
                                    modifier = Modifier.clickable {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Join Code", guild.joinCode))
                                        onCopyToast("${s.copied}: ${guild.joinCode}")
                                    },
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    ) {
                                        Text(
                                            text = guild.joinCode,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = PureWhite,
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = s.copy, tint = PureWhite, modifier = Modifier.size(13.dp))
                                    }
                                }
                                Spacer(modifier = Modifier.weight(1f))
                                IconButton(
                                    onClick = {
                                        val shareText = "Join ${guild.nameEn} on UniGuild using code: ${guild.joinCode}"
                                        context.startActivity(
                                            Intent.createChooser(
                                                Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                                },
                                                s.share,
                                            )
                                        )
                                    },
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = s.share, tint = GoldAccent)
                                }
                            }
                        }
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(3.dp).background(GoldAccent))
                }
            }

            // Pending Applications Alert Banner
            if (state.canApproveApps && pendingAppsCount > 0) {
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = GoldSoft),
                        border = BorderStroke(1.dp, GoldAccent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onNavigateToApps),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.HowToReg, contentDescription = null, tint = GoldOnContainer)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "$pendingAppsCount ${s.pendingAppsBanner}",
                                style = MaterialTheme.typography.labelLarge,
                                color = GoldOnContainer,
                                modifier = Modifier.weight(1f),
                            )
                            StatusPill(s.statusPending, tone = "GOLD")
                        }
                    }
                }
            }

            // 3x2 KPI Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricTile(
                            title = s.totalMembers,
                            value = totalMembersCount.toString(),
                            icon = Icons.Rounded.Groups,
                            accentColor = EmeraldPrimary,
                            accentBg = EmeraldSoft,
                            modifier = Modifier.weight(1f),
                        )
                        MetricTile(
                            title = s.presentToday,
                            value = presentCount.toString(),
                            icon = Icons.Rounded.AssignmentTurnedIn,
                            accentColor = EmeraldPrimary,
                            accentBg = EmeraldSoft,
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateToScan,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricTile(
                            title = s.lateToday,
                            value = lateCount.toString(),
                            icon = Icons.Rounded.Schedule,
                            accentColor = StatusWarning,
                            accentBg = StatusWarningBg,
                            modifier = Modifier.weight(1f),
                        )
                        MetricTile(
                            title = s.absentToday,
                            value = absentCount.toString(),
                            icon = Icons.Rounded.PersonOff,
                            accentColor = MaterialTheme.colorScheme.error,
                            accentBg = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricTile(
                            title = s.activeDuties,
                            value = activeDutiesCount.toString(),
                            icon = Icons.Rounded.EventNote,
                            accentColor = StatusInfo,
                            accentBg = StatusInfoBg,
                            modifier = Modifier.weight(1f),
                        )
                        MetricTile(
                            title = s.pendingQueue,
                            value = offlineCount.toString(),
                            icon = Icons.Rounded.CloudQueue,
                            accentColor = if (offlineCount > 0) StatusWarning else EmeraldPrimary,
                            accentBg = if (offlineCount > 0) StatusWarningBg else EmeraldSoft,
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateToScan,
                        )
                    }
                }
            }

            // Attendance Breakdown Canvas Chart
            item {
                val maxVal = maxOf(totalMembersCount, presentCount, lateCount, absentCount, 1).toFloat()
                val errorColor = MaterialTheme.colorScheme.error
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, OutlineSubtle),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = s.attendanceChartTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = InkPrimary,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp),
                        ) {
                            val items = listOf(
                                presentCount.toFloat() to EmeraldPrimary,
                                lateCount.toFloat() to StatusWarning,
                                absentCount.toFloat() to errorColor,
                            )
                            val gap = 36f
                            val barWidth = (size.width - gap * (items.size + 1)) / items.size
                            items.forEachIndexed { idx, (count, color) ->
                                val ratio = (count / maxVal).coerceIn(0.06f, 1f)
                                val barH = size.height * ratio
                                val left = gap + idx * (barWidth + gap)
                                drawRoundRect(
                                    color = color.copy(alpha = 0.14f),
                                    topLeft = Offset(left, 0f),
                                    size = Size(barWidth, size.height),
                                    cornerRadius = CornerRadius(14f, 14f),
                                )
                                drawRoundRect(
                                    color = color,
                                    topLeft = Offset(left, size.height - barH),
                                    size = Size(barWidth, barH),
                                    cornerRadius = CornerRadius(14f, 14f),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            ChartLegendItem(s.presentToday, presentCount, EmeraldPrimary)
                            ChartLegendItem(s.lateToday, lateCount, StatusWarning)
                            ChartLegendItem(s.absentToday, absentCount, errorColor)
                        }
                    }
                }
            }

            // Quick Actions
            item { SectionHeader(s.quickActions) }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickActionTile(s.actionScanQr, Icons.Rounded.QrCodeScanner, EmeraldPrimary, PureWhite, onNavigateToScan, Modifier.weight(1f))
                    QuickActionTile(s.actionMyCard, Icons.Rounded.Badge, EmeraldSoft, EmeraldPrimary, onNavigateToCards, Modifier.weight(1f))
                    QuickActionTile(s.actionSafeguarding, Icons.Rounded.Shield, GoldSoft, GoldOnContainer, onNavigateToSafeguarding, Modifier.weight(1f))
                    QuickActionTile(s.actionNewNotice, Icons.Rounded.Campaign, EmeraldSoft, EmeraldPrimary, onNavigateToNotices, Modifier.weight(1f))
                }
            }

            // House Standings Preview
            if (state.houses.isNotEmpty()) {
                item { SectionHeader(s.houseStandings) }
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, OutlineSubtle),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            state.houses.take(4).forEachIndexed { idx, house ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (idx == 0) GoldSoft else EmeraldSoft),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            Icons.Rounded.EmojiEvents,
                                            contentDescription = null,
                                            tint = if (idx == 0) GoldOnContainer else EmeraldPrimary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = house.displayName(state.language),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = InkPrimary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = "${house.points} pts",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = EmeraldPrimary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Recent Notices
            item { SectionHeader(s.recentNotices) }
            if (state.notices.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = s.noRecordsYet,
                        icon = Icons.Rounded.Campaign,
                    )
                }
            } else {
                items(state.notices.take(3), key = { it.id }) { n ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, if (n.pinned) GoldAccent else OutlineSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onNavigateToNotices),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = n.displayTitle(state.language),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = InkPrimary,
                                    modifier = Modifier.weight(1f),
                                )
                                StatusPill(
                                    text = n.priority,
                                    tone = when (n.priority) {
                                        "URGENT" -> "ERROR"
                                        "IMPORTANT" -> "GOLD"
                                        else -> "EMERALD"
                                    },
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = n.displayBody(state.language),
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    bgColor: Color,
    fgColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = if (bgColor == PureWhite) null else BorderStroke(1.dp, OutlineSubtle),
        modifier = modifier
            .height(78.dp)
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = label, tint = fgColor, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ChartLegendItem(label: String, count: Int, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = count.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = InkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
