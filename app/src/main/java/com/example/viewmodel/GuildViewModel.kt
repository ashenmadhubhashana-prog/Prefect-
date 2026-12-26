package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppLanguage
import com.example.core.AttendanceRecord
import com.example.core.AuditLog
import com.example.core.Duty
import com.example.core.Guild
import com.example.core.GuildDocument
import com.example.core.GuildRole
import com.example.core.House
import com.example.core.JoinApplication
import com.example.core.JoinCodeIndex
import com.example.core.LateEntry
import com.example.core.Member
import com.example.core.Notice
import com.example.core.OfflineScanEvent
import com.example.core.PointLog
import com.example.core.SafeguardingReferral
import com.example.core.ScanResult
import com.example.core.SystemConfig
import com.example.core.UserMembership
import com.example.data.OfflineScanQueueStore
import com.example.data.UniGuildRepository
import com.example.util.ExportUtils
import com.example.util.QrUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class GuildUiState(
    val userId: String = "",
    val isSuperAdmin: Boolean = false,
    val language: AppLanguage = AppLanguage.SI,
    val isLoading: Boolean = true,
    val toastMessage: String? = null,
    val isErrorToast: Boolean = false,
    // Global
    val systemConfig: SystemConfig = SystemConfig(),
    val memberships: List<UserMembership> = emptyList(),
    val approvedGuilds: List<Guild> = emptyList(),
    val allGuilds: List<Guild> = emptyList(),
    val activeGuild: Guild? = null,
    val activeRole: GuildRole = GuildRole.PREFECT,
    val lookedUpCode: JoinCodeIndex? = null,
    // Active guild collections
    val members: List<Member> = emptyList(),
    val applications: List<JoinApplication> = emptyList(),
    val houses: List<House> = emptyList(),
    val pointLogs: List<PointLog> = emptyList(),
    val duties: List<Duty> = emptyList(),
    val attendance: List<AttendanceRecord> = emptyList(),
    val lateEntries: List<LateEntry> = emptyList(),
    val safeguarding: List<SafeguardingReferral> = emptyList(),
    val notices: List<Notice> = emptyList(),
    val documents: List<GuildDocument> = emptyList(),
    val auditLogs: List<AuditLog> = emptyList(),
    // Scanner & Offline Queue
    val offlineQueue: List<OfflineScanEvent> = emptyList(),
    val lastScanResult: ScanResult? = null,
    val isSyncing: Boolean = false,
) {
    val canManageAdmin: Boolean get() = isSuperAdmin || activeRole.isAdmin || activeGuild?.adminUid == userId
    val canActAsOfficer: Boolean get() = canManageAdmin || activeRole.isOfficer
    val canApproveApps: Boolean
        get() = canManageAdmin || (activeRole.isOfficer && activeGuild?.approvalMode == "OFFICER_OR_ADMIN")
}

class GuildViewModel(
    private val repository: UniGuildRepository,
    private val offlineStore: OfflineScanQueueStore,
    private val currentUserId: String,
    initialLanguage: AppLanguage,
) : ViewModel() {

    private val _state = MutableStateFlow(
        GuildUiState(
            userId = currentUserId,
            isSuperAdmin = repository.isCurrentSuperAdmin(),
            language = initialLanguage,
            offlineQueue = offlineStore.loadAll(),
        )
    )
    val state: StateFlow<GuildUiState> = _state.asStateFlow()

    private val guildListenerJobs = mutableListOf<Job>()
    private var observedGuildId: String? = null

    init {
        bootstrap()
    }

    private fun bootstrap() {
        viewModelScope.launch {
            repository.ensureUserProfile(_state.value.language)
        }
        viewModelScope.launch {
            repository.observeSystemConfig()
                .safeCatch("systemConfig") { cfg ->
                    _state.update { it.copy(systemConfig = cfg) }
                }
        }
        viewModelScope.launch {
            repository.observeMemberships(currentUserId)
                .safeCatch("memberships") { list ->
                    _state.update { cur ->
                        val activeId = cur.activeGuild?.id
                        val matchedRole = list.firstOrNull { it.guildId == activeId }?.parsedRole ?: cur.activeRole
                        cur.copy(memberships = list, activeRole = matchedRole, isLoading = false)
                    }
                    // Auto-open the first active guild if none selected
                    if (_state.value.activeGuild == null) {
                        val firstActive = list.firstOrNull { it.status == "ACTIVE" }
                        if (firstActive != null) {
                            openGuild(firstActive.guildId)
                        }
                    }
                }
        }
        viewModelScope.launch {
            repository.observeApprovedGuilds()
                .safeCatch("approvedGuilds") { list ->
                    _state.update { it.copy(approvedGuilds = list, isLoading = false) }
                }
        }
        if (repository.isCurrentSuperAdmin()) {
            viewModelScope.launch {
                repository.observeAllGuildsForSuperAdmin()
                    .safeCatch("allGuilds") { list ->
                        _state.update { it.copy(allGuilds = list) }
                    }
            }
        }
    }

    private suspend fun <T> kotlinx.coroutines.flow.Flow<T>.safeCatch(
        tag: String,
        onValue: (T) -> Unit,
    ) {
        this.catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            Log.w("GuildVM", "Stream [$tag] error: ${(fsError ?: error).message}")
        }.collect { onValue(it) }
    }

    fun setLanguage(lang: AppLanguage) {
        _state.update { it.copy(language = lang) }
        viewModelScope.launch {
            repository.updateUserLanguage(lang)
        }
    }

    fun clearToast() {
        _state.update { it.copy(toastMessage = null, isErrorToast = false) }
    }

    fun clearScanResult() {
        _state.update { it.copy(lastScanResult = null) }
    }

    fun showToast(msg: String, isError: Boolean = false) {
        _state.update { it.copy(toastMessage = msg, isErrorToast = isError) }
    }

    fun closeActiveGuild() {
        stopGuildListeners()
        _state.update {
            it.copy(
                activeGuild = null,
                members = emptyList(),
                applications = emptyList(),
                houses = emptyList(),
                pointLogs = emptyList(),
                duties = emptyList(),
                attendance = emptyList(),
                lateEntries = emptyList(),
                safeguarding = emptyList(),
                notices = emptyList(),
                documents = emptyList(),
                auditLogs = emptyList(),
            )
        }
    }

    fun openGuild(guildId: String) {
        if (observedGuildId == guildId && guildListenerJobs.isNotEmpty()) return
        stopGuildListeners()
        observedGuildId = guildId

        val membershipRole = _state.value.memberships.firstOrNull { it.guildId == guildId }?.parsedRole
            ?: GuildRole.PREFECT
        _state.update { it.copy(activeRole = membershipRole, isLoading = true) }

        viewModelScope.launch { repository.updateActiveGuildId(guildId) }

        guildListenerJobs += viewModelScope.launch {
            repository.observeGuild(guildId).safeCatch("guild") { guild ->
                if (guild != null) {
                    val isAdmin = repository.isCurrentSuperAdmin() || guild.adminUid == currentUserId || membershipRole.isAdmin
                    _state.update { cur ->
                        val effectiveRole = if (guild.adminUid == currentUserId) GuildRole.SCHOOL_ADMIN else cur.activeRole
                        cur.copy(activeGuild = guild, activeRole = effectiveRole, isLoading = false)
                    }
                    startProtectedSubStreams(guild, isAdmin)
                } else {
                    _state.update { it.copy(isLoading = false) }
                }
            }
        }
        guildListenerJobs += viewModelScope.launch {
            repository.observeMembers(guildId).safeCatch("members") { list ->
                _state.update { it.copy(members = list.sortedBy { m -> m.fullNameEn }) }
            }
        }
        guildListenerJobs += viewModelScope.launch {
            repository.observeHouses(guildId).safeCatch("houses") { list ->
                _state.update { it.copy(houses = list.sortedByDescending { h -> h.points }) }
            }
        }
        guildListenerJobs += viewModelScope.launch {
            repository.observePointLogs(guildId).safeCatch("pointLogs") { list ->
                _state.update { it.copy(pointLogs = list.sortedByDescending { p -> p.createdAt?.seconds ?: 0L }) }
            }
        }
        guildListenerJobs += viewModelScope.launch {
            repository.observeDuties(guildId).safeCatch("duties") { list ->
                _state.update { it.copy(duties = list.sortedByDescending { d -> d.dutyDate }) }
            }
        }
        guildListenerJobs += viewModelScope.launch {
            repository.observeAttendance(guildId).safeCatch("attendance") { list ->
                _state.update { it.copy(attendance = list.sortedByDescending { a -> a.checkInAtMs }) }
            }
        }
        guildListenerJobs += viewModelScope.launch {
            repository.observeNotices(guildId).safeCatch("notices") { list ->
                _state.update {
                    it.copy(
                        notices = list.sortedWith(
                            compareByDescending<Notice> { n -> n.pinned }
                                .thenByDescending { n -> n.createdAt?.seconds ?: 0L }
                        )
                    )
                }
            }
        }
        guildListenerJobs += viewModelScope.launch {
            repository.observeDocuments(guildId).safeCatch("documents") { list ->
                _state.update { it.copy(documents = list.sortedByDescending { d -> d.createdAt?.seconds ?: 0L }) }
            }
        }
    }

    private var protectedStartedForGuild: String? = null

    private fun startProtectedSubStreams(guild: Guild, isAdmin: Boolean) {
        if (protectedStartedForGuild == guild.id) return
        protectedStartedForGuild = guild.id
        val role = if (guild.adminUid == currentUserId) GuildRole.SCHOOL_ADMIN else _state.value.activeRole
        val isOfficer = isAdmin || role.isOfficer
        val canApprove = isAdmin || (isOfficer && guild.approvalMode == "OFFICER_OR_ADMIN")

        guildListenerJobs += viewModelScope.launch {
            repository.observeApplications(guild.id, canApprove, currentUserId).safeCatch("apps") { list ->
                _state.update { it.copy(applications = list.sortedByDescending { a -> a.createdAt?.seconds ?: 0L }) }
            }
        }
        guildListenerJobs += viewModelScope.launch {
            repository.observeSafeguarding(guild.id, isAdmin, currentUserId).safeCatch("safeguarding") { list ->
                _state.update { it.copy(safeguarding = list.sortedByDescending { s -> s.createdAt?.seconds ?: 0L }) }
            }
        }
        if (isOfficer) {
            guildListenerJobs += viewModelScope.launch {
                repository.observeLateRegister(guild.id).safeCatch("late") { list ->
                    _state.update { it.copy(lateEntries = list.sortedByDescending { l -> l.createdAt?.seconds ?: 0L }) }
                }
            }
        }
        if (isAdmin) {
            guildListenerJobs += viewModelScope.launch {
                repository.observeAuditLogs(guild.id).safeCatch("audit") { list ->
                    _state.update { it.copy(auditLogs = list.sortedByDescending { a -> a.createdAt?.seconds ?: 0L }) }
                }
            }
        }
    }

    private fun stopGuildListeners() {
        guildListenerJobs.forEach { it.cancel() }
        guildListenerJobs.clear()
        observedGuildId = null
        protectedStartedForGuild = null
    }

    // ---------------------------------------------------------
    // Actions
    // ---------------------------------------------------------
    fun lookupCode(code: String) {
        viewModelScope.launch {
            repository.lookupJoinCode(code).fold(
                onSuccess = { found ->
                    _state.update { it.copy(lookedUpCode = found) }
                    if (found == null) showToast("No school found for code $code", isError = true)
                },
                onFailure = { showToast(it.localizedMessage ?: "Lookup failed", isError = true) },
            )
        }
    }

    fun registerSchool(
        nameEn: String,
        nameSi: String,
        regNo: String,
        descEn: String,
        descSi: String,
        cutoffHour: Int,
        cutoffMinute: Int,
        onRegistered: (Guild) -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.registerSchoolGuild(nameEn, nameSi, regNo, descEn, descSi, cutoffHour, cutoffMinute).fold(
                onSuccess = { guild ->
                    showToast("School registered! Code: ${guild.joinCode}")
                    onRegistered(guild)
                },
                onFailure = { showToast(it.localizedMessage ?: "Registration failed", isError = true) },
            )
        }
    }

    fun setGuildStatus(guild: Guild, status: String) {
        viewModelScope.launch {
            repository.superAdminSetGuildStatus(guild, status).fold(
                onSuccess = { showToast("${guild.nameEn} set to $status") },
                onFailure = { showToast(it.localizedMessage ?: "Action failed", isError = true) },
            )
        }
    }

    fun submitApplication(
        guildId: String,
        guildNameEn: String,
        guildNameSi: String,
        admissionNo: String,
        fullNameEn: String,
        fullNameSi: String,
        grade: String,
        className: String,
        requestedRole: String,
        houseName: String,
        notes: String,
    ) {
        viewModelScope.launch {
            repository.submitJoinApplication(guildId, guildNameEn, guildNameSi, admissionNo, fullNameEn, fullNameSi, grade, className, requestedRole, houseName, notes).fold(
                onSuccess = { showToast("Application submitted for approval.") },
                onFailure = { showToast(it.localizedMessage ?: "Application failed", isError = true) },
            )
        }
    }

    fun reviewApplication(app: JoinApplication, approve: Boolean) {
        val guild = _state.value.activeGuild ?: return
        viewModelScope.launch {
            repository.reviewApplication(guild, app, approve).fold(
                onSuccess = { showToast(if (approve) "Approved ${app.fullNameEn}" else "Rejected application") },
                onFailure = { showToast(it.localizedMessage ?: "Review failed", isError = true) },
            )
        }
    }

    fun saveMember(
        existing: Member?,
        admissionNo: String,
        fullNameEn: String,
        fullNameSi: String,
        grade: String,
        className: String,
        role: GuildRole,
        houseId: String,
        houseName: String,
        notes: String,
    ) {
        val guildId = _state.value.activeGuild?.id ?: return
        viewModelScope.launch {
            repository.saveMember(guildId, existing, admissionNo, fullNameEn, fullNameSi, grade, className, role, houseId, houseName, notes).fold(
                onSuccess = { showToast(if (existing == null) "Prefect added." else "Prefect updated.") },
                onFailure = { showToast(it.localizedMessage ?: "Failed to save prefect", isError = true) },
            )
        }
    }

    fun rotateQr(member: Member) {
        val guildId = _state.value.activeGuild?.id ?: return
        viewModelScope.launch {
            repository.rotateMemberQrToken(guildId, member).fold(
                onSuccess = { showToast("QR token rotated for ${member.fullNameEn}") },
                onFailure = { showToast(it.localizedMessage ?: "Rotation failed", isError = true) },
            )
        }
    }

    fun setQrRevoked(member: Member, revoked: Boolean) {
        val guildId = _state.value.activeGuild?.id ?: return
        viewModelScope.launch {
            repository.setMemberQrRevoked(guildId, member, revoked).fold(
                onSuccess = { showToast(if (revoked) "QR revoked" else "QR restored") },
                onFailure = { showToast(it.localizedMessage ?: "Update failed", isError = true) },
            )
        }
    }

    fun addHouse(nameEn: String, nameSi: String, colorHex: String, captainName: String) {
        val guildId = _state.value.activeGuild?.id ?: return
        viewModelScope.launch {
            repository.addHouse(guildId, nameEn, nameSi, colorHex, captainName).fold(
                onSuccess = { showToast("House added.") },
                onFailure = { showToast(it.localizedMessage ?: "Failed to add house", isError = true) },
            )
        }
    }

    fun awardPoints(house: House, member: Member?, delta: Long, reason: String) {
        val guildId = _state.value.activeGuild?.id ?: return
        viewModelScope.launch {
            repository.awardHousePoints(guildId, house, member, delta, reason).fold(
                onSuccess = { showToast("Points updated & audited.") },
                onFailure = { showToast(it.localizedMessage ?: "Points update failed", isError = true) },
            )
        }
    }

    fun createDuty(
        titleEn: String,
        titleSi: String,
        location: String,
        dutyDate: String,
        startTime: String,
        endTime: String,
        dutyType: String,
        assignedMemberIds: List<String>,
    ) {
        val guildId = _state.value.activeGuild?.id ?: return
        viewModelScope.launch {
            repository.createDuty(guildId, titleEn, titleSi, location, dutyDate, startTime, endTime, dutyType, assignedMemberIds).fold(
                onSuccess = { showToast("Duty roster created.") },
                onFailure = { showToast(it.localizedMessage ?: "Duty creation failed", isError = true) },
            )
        }
    }

    fun verifyScan(rawToken: String, recordType: String, duty: Duty?, source: String) {
        val guild = _state.value.activeGuild ?: run {
            _state.update { it.copy(lastScanResult = ScanResult.Error("Open a school guild first.")) }
            return
        }
        viewModelScope.launch {
            val result = repository.verifyAndRecordScan(guild, rawToken, recordType, duty, source)
            _state.update { it.copy(lastScanResult = result) }
        }
    }

    fun queueOfflineScan(rawToken: String, recordType: String, dutyId: String, source: String) {
        val guild = _state.value.activeGuild ?: return
        val now = System.currentTimeMillis()
        val event = OfflineScanEvent(
            clientEventId = "off_${UUID.randomUUID().toString().take(10)}",
            guildId = guild.id,
            rawToken = rawToken.trim(),
            recordType = recordType,
            dutyId = dutyId,
            source = source,
            scannedAtMs = now,
            dateKey = QrUtils.todayDateKey(now),
        )
        val added = offlineStore.enqueue(event)
        _state.update { it.copy(offlineQueue = offlineStore.loadAll()) }
        showToast(if (added) "Scan queued offline for safe sync." else "Duplicate offline scan blocked.", isError = !added)
    }

    fun syncOfflineQueue() {
        val guild = _state.value.activeGuild ?: return
        val queue = offlineStore.loadAll().filter { it.guildId == guild.id }
        if (queue.isEmpty()) {
            showToast("Offline queue is empty.")
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isSyncing = true) }
            var synced = 0
            queue.forEach { event ->
                val duty = _state.value.duties.firstOrNull { it.id == event.dutyId }
                val res = repository.verifyAndRecordScan(
                    guild = guild,
                    rawToken = event.rawToken,
                    recordType = event.recordType,
                    duty = duty,
                    source = "OFFLINE_SYNC",
                    scanTimeMs = event.scannedAtMs,
                    dateKey = event.dateKey,
                    offlineClientId = event.clientEventId,
                )
                if (res !is ScanResult.Error) {
                    offlineStore.remove(event.clientEventId)
                    synced++
                }
            }
            _state.update { it.copy(offlineQueue = offlineStore.loadAll(), isSyncing = false) }
            showToast("Synced $synced/${queue.size} queued scans.")
        }
    }

    fun addManualLate(member: Member, minutesLate: Long, reason: String, note: String) {
        val guildId = _state.value.activeGuild?.id ?: return
        viewModelScope.launch {
            repository.addManualLateEntry(guildId, member, minutesLate, reason, note).fold(
                onSuccess = { showToast("Late arrival logged confidentially.") },
                onFailure = { showToast(it.localizedMessage ?: "Failed to log late arrival", isError = true) },
            )
        }
    }

    fun submitSafeguarding(
        subjectRef: String,
        grade: String,
        category: String,
        urgency: String,
        supportNeeded: String,
        nonPunitiveNote: String,
    ) {
        val guildId = _state.value.activeGuild?.id ?: return
        viewModelScope.launch {
            repository.submitSafeguardingReferral(guildId, subjectRef, grade, category, urgency, supportNeeded, nonPunitiveNote).fold(
                onSuccess = { showToast("Support referral recorded confidentially.") },
                onFailure = { showToast(it.localizedMessage ?: "Referral failed", isError = true) },
            )
        }
    }

    fun updateSafeguardingStatus(referralId: String, status: String, assignedTo: String, note: String) {
        val guildId = _state.value.activeGuild?.id ?: return
        viewModelScope.launch {
            repository.updateSafeguardingStatus(guildId, referralId, status, assignedTo, note).fold(
                onSuccess = { showToast("Referral updated.") },
                onFailure = { showToast(it.localizedMessage ?: "Update failed", isError = true) },
            )
        }
    }

    fun postNotice(titleEn: String, titleSi: String, bodyEn: String, bodySi: String, priority: String, pinned: Boolean) {
        val guildId = _state.value.activeGuild?.id ?: return
        viewModelScope.launch {
            repository.createNotice(guildId, titleEn, titleSi, bodyEn, bodySi, priority, pinned).fold(
                onSuccess = { showToast("Notice published.") },
                onFailure = { showToast(it.localizedMessage ?: "Notice failed", isError = true) },
            )
        }
    }

    fun deleteNotice(noticeId: String) {
        val guildId = _state.value.activeGuild?.id ?: return
        viewModelScope.launch {
            repository.deleteNotice(guildId, noticeId).fold(
                onSuccess = { showToast("Notice deleted.") },
                onFailure = { showToast(it.localizedMessage ?: "Delete failed", isError = true) },
            )
        }
    }

    fun addDocument(titleEn: String, titleSi: String, category: String, version: String, summary: String, url: String) {
        val guildId = _state.value.activeGuild?.id ?: return
        viewModelScope.launch {
            repository.createDocument(guildId, titleEn, titleSi, category, version, summary, url).fold(
                onSuccess = { showToast("Document added.") },
                onFailure = { showToast(it.localizedMessage ?: "Document failed", isError = true) },
            )
        }
    }

    fun updateSchoolSettings(
        nameEn: String,
        nameSi: String,
        descEn: String,
        descSi: String,
        cutoffHour: Int,
        cutoffMinute: Int,
        approvalMode: String,
        crestPreset: String,
        bannerPreset: String,
    ) {
        val guildId = _state.value.activeGuild?.id ?: return
        viewModelScope.launch {
            repository.updateGuildSettings(guildId, nameEn, nameSi, descEn, descSi, cutoffHour, cutoffMinute, approvalMode, crestPreset, bannerPreset).fold(
                onSuccess = { showToast("School settings saved.") },
                onFailure = { showToast(it.localizedMessage ?: "Settings update failed", isError = true) },
            )
        }
    }

    fun exportCardPng(context: Context, member: Member) {
        val guild = _state.value.activeGuild ?: return
        ExportUtils.exportIndividualCardPng(context, guild, member, _state.value.language).fold(
            onSuccess = { showToast("QR card PNG exported.") },
            onFailure = { showToast(it.localizedMessage ?: "Export failed", isError = true) },
        )
    }

    fun printA4Sheet(context: Context) {
        val guild = _state.value.activeGuild ?: return
        val members = _state.value.members
        ExportUtils.exportAndPrintA4Sheet(context, guild, members, _state.value.language).fold(
            onSuccess = { showToast("Generated A4 QR card print sheet.") },
            onFailure = { showToast(it.localizedMessage ?: "PDF export failed", isError = true) },
        )
    }

    fun exportCsv(context: Context, section: String) {
        val s = _state.value
        val guild = s.activeGuild ?: return
        val res = when (section) {
            "LATE" -> ExportUtils.exportLateCsv(context, guild, s.lateEntries)
            "HOUSES" -> ExportUtils.exportHousesCsv(context, guild, s.houses)
            "DUTIES" -> ExportUtils.exportAttendanceCsv(context, guild, "duty_attendance", s.attendance.filter { it.recordType == "SPECIAL_DUTY" })
            "DAILY" -> ExportUtils.exportAttendanceCsv(context, guild, "daily_attendance", s.attendance.filter { it.dateKey == QrUtils.todayDateKey() })
            else -> ExportUtils.exportAttendanceCsv(context, guild, "monthly_attendance", s.attendance.filter { it.dateKey.startsWith(QrUtils.currentMonthKey()) })
        }
        res.fold(
            onSuccess = { showToast("CSV report exported.") },
            onFailure = { showToast(it.localizedMessage ?: "CSV export failed", isError = true) },
        )
    }

    fun exportBackupJson(context: Context) {
        val s = _state.value
        val guild = s.activeGuild ?: return
        ExportUtils.exportGuildBackupJson(
            context, guild, s.members, s.houses, s.duties, s.attendance, s.notices, s.documents, s.auditLogs
        ).fold(
            onSuccess = { showToast("Guild JSON backup ready to share/save.") },
            onFailure = { showToast(it.localizedMessage ?: "Backup failed", isError = true) },
        )
    }

    fun prepareSignOut() {
        stopGuildListeners()
        offlineStore.clearForSignOut()
    }

    override fun onCleared() {
        super.onCleared()
        stopGuildListeners()
    }
}
