package com.example.data

import android.content.Context
import com.example.R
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
import com.example.core.MAX_GUILDS_LIMIT
import com.example.core.Member
import com.example.core.Notice
import com.example.core.OperationType
import com.example.core.PointLog
import com.example.core.SUPER_ADMIN_EMAIL
import com.example.core.SafeguardingReferral
import com.example.core.ScanResult
import com.example.core.SystemConfig
import com.example.core.UserMembership
import com.example.core.UserProfile
import com.example.core.handleFirestoreError
import com.example.util.QrUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Calendar
import java.util.UUID

class UniGuildRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun isCurrentSuperAdmin(): Boolean {
        val u = auth.currentUser ?: return false
        return u.email.equals(SUPER_ADMIN_EMAIL, ignoreCase = true) && u.isEmailVerified
    }

    private fun <T> Flow<T>.logFirestoreErrors(op: OperationType, path: String, expectedUid: String? = auth.currentUser?.uid): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && (expectedUid == null || auth.currentUser?.uid == expectedUid)) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // ---------------------------------------------------------
    // User Profile & Memberships
    // ---------------------------------------------------------
    suspend fun ensureUserProfile(preferredLanguage: AppLanguage): Result<UserProfile> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val email = auth.currentUser?.email.orEmpty()
        val displayName = (auth.currentUser?.displayName?.takeIf { it.isNotBlank() } ?: email.substringBefore("@").ifBlank { "Prefect" }).take(120)
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "uid" to uid,
                    "email" to email.take(200),
                    "displayName" to displayName,
                    "language" to preferredLanguage.code,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            }
            val updated = docRef.get().await().toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: UserProfile(id = uid, uid = uid, email = email, displayName = displayName, language = preferredLanguage.code)
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserLanguage(language: AppLanguage): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf("language" to language.code, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateActiveGuildId(guildId: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf("activeGuildId" to guildId, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeMemberships(uid: String): Flow<List<UserMembership>> = flow {
        val path = "users/$uid/memberships"
        emitAll(
            db.collection("users").document(uid).collection("memberships")
                .snapshots()
                .map { snap -> snap.toObjects(UserMembership::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    // ---------------------------------------------------------
    // System Config & Guild Registry (MAX_GUILDS = 30)
    // ---------------------------------------------------------
    fun observeSystemConfig(): Flow<SystemConfig> = flow {
        val path = "system_config/global"
        emitAll(
            db.collection("system_config").document("global")
                .snapshots()
                .map { snap ->
                    snap.toObject(SystemConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: SystemConfig(maxGuilds = MAX_GUILDS_LIMIT.toLong(), activeGuildCount = 0L)
                }
                .logFirestoreErrors(OperationType.GET, path)
        )
    }

    fun observeApprovedGuilds(): Flow<List<Guild>> = flow {
        val path = "guilds"
        emitAll(
            db.collection("guilds")
                .whereEqualTo("status", "APPROVED")
                .snapshots()
                .map { snap -> snap.toObjects(Guild::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, path)
        )
    }

    fun observeAllGuildsForSuperAdmin(): Flow<List<Guild>> = flow {
        val path = "guilds"
        emitAll(
            db.collection("guilds")
                .snapshots()
                .map { snap -> snap.toObjects(Guild::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, path)
        )
    }

    fun observeMyOwnedGuilds(uid: String): Flow<List<Guild>> = flow {
        val path = "guilds"
        emitAll(
            db.collection("guilds")
                .whereEqualTo("adminUid", uid)
                .snapshots()
                .map { snap -> snap.toObjects(Guild::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeGuild(guildId: String): Flow<Guild?> = flow {
        val path = "guilds/$guildId"
        emitAll(
            db.collection("guilds").document(guildId)
                .snapshots()
                .map { snap -> snap.toObject(Guild::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.GET, path)
        )
    }

    suspend fun lookupJoinCode(codeRaw: String): Result<JoinCodeIndex?> {
        val code = codeRaw.trim().uppercase()
        if (!Regex("^JOIN-[A-Z0-9]{6}$").matches(code)) {
            return Result.failure(IllegalArgumentException("Enter a valid code like JOIN-ABC123."))
        }
        return try {
            val snap = db.collection("join_codes").document(code).get().await()
            if (!snap.exists()) return Result.success(null)
            Result.success(snap.toObject(JoinCodeIndex::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "join_codes/$code")
            Result.failure(e)
        }
    }

    suspend fun registerSchoolGuild(
        nameEn: String,
        nameSi: String,
        registrationNumber: String,
        descriptionEn: String,
        descriptionSi: String,
        cutoffHour: Int,
        cutoffMinute: Int,
    ): Result<Guild> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val email = auth.currentUser?.email.orEmpty().ifBlank { "admin@school.lk" }
        val cleanNameEn = nameEn.trim()
        val cleanNameSi = nameSi.trim().ifBlank { cleanNameEn }
        val cleanReg = registrationNumber.trim()
        if (cleanNameEn.length < 2 || cleanReg.length < 2) {
            return Result.failure(IllegalArgumentException("School name and registration number are required."))
        }
        val guildId = QrUtils.generateGuildId(cleanNameEn)
        val joinCode = QrUtils.generateJoinCode()

        return try {
            val guildRef = db.collection("guilds").document(guildId)
            val joinCodeRef = db.collection("join_codes").document(joinCode)
            val membershipRef = db.collection("users").document(uid).collection("memberships").document(guildId)
            val batch = db.batch()
            batch.set(
                guildRef,
                mapOf(
                    "nameEn" to cleanNameEn.take(140),
                    "nameSi" to cleanNameSi.take(140),
                    "registrationNumber" to cleanReg.take(64),
                    "descriptionEn" to descriptionEn.trim().take(800),
                    "descriptionSi" to descriptionSi.trim().take(800),
                    "adminUid" to uid,
                    "adminEmail" to email.take(200),
                    "joinCode" to joinCode,
                    "status" to "PENDING",
                    "morningCutoffHour" to cutoffHour.coerceIn(0, 23).toLong(),
                    "morningCutoffMinute" to cutoffMinute.coerceIn(0, 59).toLong(),
                    "crestPreset" to "SHIELD_EMERALD",
                    "bannerPreset" to "ARCHITECTURAL",
                    "primaryHex" to "#0B5D34",
                    "accentHex" to "#F5C518",
                    "approvalMode" to "ADMIN_ONLY",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.set(
                joinCodeRef,
                mapOf(
                    "guildId" to guildId,
                    "status" to "PENDING",
                    "nameEn" to cleanNameEn.take(140),
                    "nameSi" to cleanNameSi.take(140),
                    "ownerUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.set(
                membershipRef,
                mapOf(
                    "guildId" to guildId,
                    "guildNameEn" to cleanNameEn.take(140),
                    "guildNameSi" to cleanNameSi.take(140),
                    "role" to GuildRole.SCHOOL_ADMIN.name,
                    "status" to "ACTIVE",
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()

            // Seed default starter houses & audit log (best-effort)
            appendAuditLog(guildId, "REGISTER_GUILD", "GUILD", guildId, "Registered $cleanNameEn ($joinCode)")
            Result.success(
                Guild(
                    id = guildId,
                    nameEn = cleanNameEn,
                    nameSi = cleanNameSi,
                    registrationNumber = cleanReg,
                    descriptionEn = descriptionEn,
                    descriptionSi = descriptionSi,
                    adminUid = uid,
                    adminEmail = email,
                    joinCode = joinCode,
                    status = "PENDING",
                    morningCutoffHour = cutoffHour.toLong(),
                    morningCutoffMinute = cutoffMinute.toLong(),
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "guilds/$guildId")
            Result.failure(e)
        }
    }

    suspend fun superAdminSetGuildStatus(guild: Guild, newStatus: String): Result<Unit> {
        if (!isCurrentSuperAdmin()) {
            return Result.failure(SecurityException("Only Super Admin can change guild status."))
        }
        return try {
            val configRef = db.collection("system_config").document("global")
            val currentCfg = configRef.get().await()
            val activeCount = (currentCfg.getLong("activeGuildCount") ?: 0L).toInt()
            val delta = when {
                guild.status != "APPROVED" && newStatus == "APPROVED" -> 1
                guild.status == "APPROVED" && newStatus != "APPROVED" -> -1
                else -> 0
            }
            val nextCount = (activeCount + delta).coerceAtLeast(0)
            if (newStatus == "APPROVED" && guild.status != "APPROVED" && nextCount > MAX_GUILDS_LIMIT) {
                return Result.failure(IllegalStateException("MAX_GUILDS limit (30) reached."))
            }

            val batch = db.batch()
            batch.set(
                configRef,
                mapOf(
                    "maxGuilds" to MAX_GUILDS_LIMIT.toLong(),
                    "activeGuildCount" to nextCount.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.update(
                db.collection("guilds").document(guild.id),
                mapOf("status" to newStatus, "updatedAt" to FieldValue.serverTimestamp()),
            )
            batch.update(
                db.collection("join_codes").document(guild.joinCode),
                mapOf("status" to newStatus, "updatedAt" to FieldValue.serverTimestamp()),
            )
            batch.commit().await()
            appendAuditLog(guild.id, "GUILD_STATUS_$newStatus", "GUILD", guild.id, "Set guild status to $newStatus (active: $nextCount/$MAX_GUILDS_LIMIT)")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "guilds/${guild.id}")
            Result.failure(e)
        }
    }

    suspend fun updateGuildSettings(
        guildId: String,
        nameEn: String,
        nameSi: String,
        descriptionEn: String,
        descriptionSi: String,
        cutoffHour: Int,
        cutoffMinute: Int,
        approvalMode: String,
        crestPreset: String,
        bannerPreset: String,
    ): Result<Unit> {
        return try {
            db.collection("guilds").document(guildId).update(
                mapOf(
                    "nameEn" to nameEn.trim().take(140),
                    "nameSi" to nameSi.trim().ifBlank { nameEn.trim() }.take(140),
                    "descriptionEn" to descriptionEn.trim().take(800),
                    "descriptionSi" to descriptionSi.trim().take(800),
                    "morningCutoffHour" to cutoffHour.coerceIn(0, 23).toLong(),
                    "morningCutoffMinute" to cutoffMinute.coerceIn(0, 59).toLong(),
                    "approvalMode" to approvalMode,
                    "crestPreset" to crestPreset,
                    "bannerPreset" to bannerPreset,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            appendAuditLog(guildId, "UPDATE_SETTINGS", "GUILD", guildId, "Updated school settings & cutoff %02d:%02d".format(cutoffHour, cutoffMinute))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "guilds/$guildId")
            Result.failure(e)
        }
    }

    // ---------------------------------------------------------
    // Guild Subcollection Streams
    // ---------------------------------------------------------
    fun observeMembers(guildId: String): Flow<List<Member>> = flow {
        emitAll(
            db.collection("guilds").document(guildId).collection("members")
                .snapshots()
                .map { it.toObjects(Member::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, "guilds/$guildId/members")
        )
    }

    fun observeApplications(guildId: String, isApprover: Boolean, uid: String): Flow<List<JoinApplication>> = flow {
        val base = db.collection("guilds").document(guildId).collection("applications")
        val q = if (isApprover) base else base.whereEqualTo("applicantUid", uid)
        emitAll(
            q.snapshots()
                .map { it.toObjects(JoinApplication::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, "guilds/$guildId/applications")
        )
    }

    fun observeHouses(guildId: String): Flow<List<House>> = flow {
        emitAll(
            db.collection("guilds").document(guildId).collection("houses")
                .snapshots()
                .map { it.toObjects(House::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, "guilds/$guildId/houses")
        )
    }

    fun observePointLogs(guildId: String): Flow<List<PointLog>> = flow {
        emitAll(
            db.collection("guilds").document(guildId).collection("point_logs")
                .snapshots()
                .map { it.toObjects(PointLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, "guilds/$guildId/point_logs")
        )
    }

    fun observeDuties(guildId: String): Flow<List<Duty>> = flow {
        emitAll(
            db.collection("guilds").document(guildId).collection("duties")
                .snapshots()
                .map { it.toObjects(Duty::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, "guilds/$guildId/duties")
        )
    }

    fun observeAttendance(guildId: String): Flow<List<AttendanceRecord>> = flow {
        emitAll(
            db.collection("guilds").document(guildId).collection("attendance")
                .snapshots()
                .map { it.toObjects(AttendanceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, "guilds/$guildId/attendance")
        )
    }

    fun observeLateRegister(guildId: String): Flow<List<LateEntry>> = flow {
        emitAll(
            db.collection("guilds").document(guildId).collection("late_register")
                .snapshots()
                .map { it.toObjects(LateEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, "guilds/$guildId/late_register")
        )
    }

    fun observeSafeguarding(guildId: String, isAdmin: Boolean, uid: String): Flow<List<SafeguardingReferral>> = flow {
        val base = db.collection("guilds").document(guildId).collection("safeguarding")
        val q = if (isAdmin) base else base.whereEqualTo("referredByUid", uid)
        emitAll(
            q.snapshots()
                .map { it.toObjects(SafeguardingReferral::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, "guilds/$guildId/safeguarding")
        )
    }

    fun observeNotices(guildId: String): Flow<List<Notice>> = flow {
        emitAll(
            db.collection("guilds").document(guildId).collection("notices")
                .snapshots()
                .map { it.toObjects(Notice::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, "guilds/$guildId/notices")
        )
    }

    fun observeDocuments(guildId: String): Flow<List<GuildDocument>> = flow {
        emitAll(
            db.collection("guilds").document(guildId).collection("documents")
                .snapshots()
                .map { it.toObjects(GuildDocument::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, "guilds/$guildId/documents")
        )
    }

    fun observeAuditLogs(guildId: String): Flow<List<AuditLog>> = flow {
        emitAll(
            db.collection("guilds").document(guildId).collection("audit_logs")
                .snapshots()
                .map { it.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.LIST, "guilds/$guildId/audit_logs")
        )
    }

    // ---------------------------------------------------------
    // Applications & Members CRUD
    // ---------------------------------------------------------
    suspend fun submitJoinApplication(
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
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val email = auth.currentUser?.email.orEmpty()
        return try {
            val appId = "app_${UUID.randomUUID().toString().take(10)}"
            val batch = db.batch()
            batch.set(
                db.collection("guilds").document(guildId).collection("applications").document(appId),
                mapOf(
                    "applicantUid" to uid,
                    "applicantEmail" to email.take(200),
                    "admissionNo" to admissionNo.trim().take(40),
                    "fullNameEn" to fullNameEn.trim().take(120),
                    "fullNameSi" to fullNameSi.trim().take(120),
                    "grade" to grade.trim().take(40),
                    "className" to className.trim().take(24),
                    "requestedRole" to requestedRole,
                    "houseId" to "",
                    "houseName" to houseName.trim().take(80),
                    "notes" to notes.trim().take(500),
                    "status" to "PENDING",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.set(
                db.collection("users").document(uid).collection("memberships").document(guildId),
                mapOf(
                    "guildId" to guildId,
                    "guildNameEn" to guildNameEn.take(140),
                    "guildNameSi" to guildNameSi.ifBlank { guildNameEn }.take(140),
                    "role" to GuildRole.PREFECT.name,
                    "status" to "PENDING",
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "guilds/$guildId/applications")
            Result.failure(e)
        }
    }

    suspend fun reviewApplication(guild: Guild, app: JoinApplication, approve: Boolean): Result<Unit> {
        val reviewerUid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val batch = db.batch()
            val newStatus = if (approve) "APPROVED" else "REJECTED"
            batch.update(
                db.collection("guilds").document(guild.id).collection("applications").document(app.id),
                mapOf(
                    "status" to newStatus,
                    "reviewedByUid" to reviewerUid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            if (approve) {
                val memberId = "m_${UUID.randomUUID().toString().take(10)}"
                val roleName = GuildRole.fromRaw(app.requestedRole).name
                batch.set(
                    db.collection("guilds").document(guild.id).collection("members").document(memberId),
                    mapOf(
                        "userId" to app.applicantUid,
                        "admissionNo" to app.admissionNo,
                        "fullNameEn" to app.fullNameEn,
                        "fullNameSi" to app.fullNameSi,
                        "grade" to app.grade,
                        "role" to roleName,
                        "houseId" to app.houseId,
                        "houseName" to app.houseName,
                        "notes" to app.notes,
                        "status" to "ACTIVE",
                        "qrToken" to QrUtils.generateMemberQrToken(),
                        "qrTokenExpiryMs" to QrUtils.defaultExpiryMs(),
                        "qrRevoked" to false,
                        "points" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                batch.set(
                    db.collection("users").document(app.applicantUid).collection("memberships").document(guild.id),
                    mapOf(
                        "guildId" to guild.id,
                        "guildNameEn" to guild.nameEn,
                        "guildNameSi" to guild.nameSi,
                        "role" to roleName,
                        "status" to "ACTIVE",
                        "memberId" to memberId,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()
            appendAuditLog(guild.id, "REVIEW_APP_$newStatus", "APPLICATION", app.id, "$newStatus application for ${app.fullNameEn}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "guilds/${guild.id}/applications/${app.id}")
            Result.failure(e)
        }
    }

    suspend fun saveMember(
        guildId: String,
        existingMember: Member?,
        admissionNo: String,
        fullNameEn: String,
        fullNameSi: String,
        grade: String,
        className: String,
        role: GuildRole,
        houseId: String,
        houseName: String,
        notes: String,
    ): Result<Unit> {
        return try {
            val col = db.collection("guilds").document(guildId).collection("members")
            if (existingMember == null) {
                val id = "m_${UUID.randomUUID().toString().take(10)}"
                col.document(id).set(
                    mapOf(
                        "userId" to "",
                        "admissionNo" to admissionNo.trim().take(40),
                        "fullNameEn" to fullNameEn.trim().take(120),
                        "fullNameSi" to fullNameSi.trim().take(120),
                        "grade" to grade.trim().take(40),
                        "className" to className.trim().take(24),
                        "role" to role.name,
                        "houseId" to houseId,
                        "houseName" to houseName,
                        "notes" to notes.trim().take(500),
                        "status" to "ACTIVE",
                        "qrToken" to QrUtils.generateMemberQrToken(),
                        "qrTokenExpiryMs" to QrUtils.defaultExpiryMs(),
                        "qrRevoked" to false,
                        "points" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                appendAuditLog(guildId, "CREATE_MEMBER", "MEMBER", id, "Added ${fullNameEn.trim()} ($admissionNo)")
            } else {
                col.document(existingMember.id).update(
                    mapOf(
                        "admissionNo" to admissionNo.trim().take(40),
                        "fullNameEn" to fullNameEn.trim().take(120),
                        "fullNameSi" to fullNameSi.trim().take(120),
                        "grade" to grade.trim().take(40),
                        "className" to className.trim().take(24),
                        "role" to role.name,
                        "houseId" to houseId,
                        "houseName" to houseName,
                        "notes" to notes.trim().take(500),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                appendAuditLog(guildId, "UPDATE_MEMBER", "MEMBER", existingMember.id, "Updated ${fullNameEn.trim()}")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "guilds/$guildId/members")
            Result.failure(e)
        }
    }

    suspend fun rotateMemberQrToken(guildId: String, member: Member): Result<Unit> {
        return try {
            db.collection("guilds").document(guildId).collection("members").document(member.id).update(
                mapOf(
                    "qrToken" to QrUtils.generateMemberQrToken(),
                    "qrTokenExpiryMs" to QrUtils.defaultExpiryMs(),
                    "qrRevoked" to false,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            appendAuditLog(guildId, "ROTATE_QR_TOKEN", "MEMBER", member.id, "Rotated QR token for ${member.fullNameEn}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "guilds/$guildId/members/${member.id}")
            Result.failure(e)
        }
    }

    suspend fun setMemberQrRevoked(guildId: String, member: Member, revoked: Boolean): Result<Unit> {
        return try {
            db.collection("guilds").document(guildId).collection("members").document(member.id).update(
                mapOf(
                    "qrRevoked" to revoked,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            appendAuditLog(guildId, if (revoked) "REVOKE_QR" else "RESTORE_QR", "MEMBER", member.id, "${if (revoked) "Revoked" else "Restored"} QR for ${member.fullNameEn}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "guilds/$guildId/members/${member.id}")
            Result.failure(e)
        }
    }

    // ---------------------------------------------------------
    // Houses & Audited Points
    // ---------------------------------------------------------
    suspend fun addHouse(guildId: String, nameEn: String, nameSi: String, colorHex: String, captainName: String): Result<Unit> {
        return try {
            val id = "h_${UUID.randomUUID().toString().take(8)}"
            db.collection("guilds").document(guildId).collection("houses").document(id).set(
                mapOf(
                    "nameEn" to nameEn.trim().take(80),
                    "nameSi" to nameSi.trim().ifBlank { nameEn.trim() }.take(80),
                    "colorHex" to colorHex.ifBlank { "#0B5D34" },
                    "captainName" to captainName.trim().take(120),
                    "points" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            appendAuditLog(guildId, "CREATE_HOUSE", "HOUSE", id, "Created house $nameEn")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "guilds/$guildId/houses")
            Result.failure(e)
        }
    }

    suspend fun awardHousePoints(
        guildId: String,
        house: House,
        member: Member?,
        delta: Long,
        reason: String,
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val actorName = auth.currentUser?.displayName ?: auth.currentUser?.email.orEmpty()
        if (delta == 0L || delta !in -500..500) {
            return Result.failure(IllegalArgumentException("Points delta must be between -500 and +500 (non-zero)."))
        }
        return try {
            val batch = db.batch()
            val houseRef = db.collection("guilds").document(guildId).collection("houses").document(house.id)
            batch.update(
                houseRef,
                mapOf(
                    "points" to FieldValue.increment(delta),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            if (member != null) {
                val memberRef = db.collection("guilds").document(guildId).collection("members").document(member.id)
                batch.update(
                    memberRef,
                    mapOf(
                        "points" to FieldValue.increment(delta),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            val logId = "pt_${UUID.randomUUID().toString().take(10)}"
            batch.set(
                db.collection("guilds").document(guildId).collection("point_logs").document(logId),
                mapOf(
                    "houseId" to house.id,
                    "houseName" to house.nameEn,
                    "memberId" to (member?.id ?: ""),
                    "memberName" to (member?.fullNameEn ?: ""),
                    "delta" to delta,
                    "reason" to reason.trim().take(240),
                    "awardedByUid" to uid,
                    "awardedByName" to actorName.take(120),
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            appendAuditLog(guildId, "AWARD_POINTS", "HOUSE", house.id, "${if (delta > 0) "+" else ""}$delta pts to ${house.nameEn}: $reason")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "guilds/$guildId/point_logs")
            Result.failure(e)
        }
    }

    // ---------------------------------------------------------
    // Duty Rosters
    // ---------------------------------------------------------
    suspend fun createDuty(
        guildId: String,
        titleEn: String,
        titleSi: String,
        location: String,
        dutyDate: String,
        startTime: String,
        endTime: String,
        dutyType: String,
        assignedMemberIds: List<String>,
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val id = "d_${UUID.randomUUID().toString().take(10)}"
            db.collection("guilds").document(guildId).collection("duties").document(id).set(
                mapOf(
                    "titleEn" to titleEn.trim().take(120),
                    "titleSi" to titleSi.trim().ifBlank { titleEn.trim() }.take(120),
                    "location" to location.trim().take(120),
                    "dutyDate" to dutyDate.trim(),
                    "startTime" to startTime.trim().take(16),
                    "endTime" to endTime.trim().take(16),
                    "dutyType" to dutyType,
                    "assignedMemberIds" to assignedMemberIds.take(100),
                    "createdByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            appendAuditLog(guildId, "CREATE_DUTY", "DUTY", id, "Created duty: $titleEn ($dutyDate)")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "guilds/$guildId/duties")
            Result.failure(e)
        }
    }

    // ---------------------------------------------------------
    // QR Attendance Verification & Recording
    // ---------------------------------------------------------
    suspend fun verifyAndRecordScan(
        guild: Guild,
        rawToken: String,
        recordType: String, // "MORNING" or "SPECIAL_DUTY"
        duty: Duty?,
        source: String, // "QR", "MANUAL", "OFFLINE_SYNC"
        scanTimeMs: Long = System.currentTimeMillis(),
        dateKey: String = QrUtils.todayDateKey(scanTimeMs),
        offlineClientId: String = "",
    ): ScanResult {
        val uid = auth.currentUser?.uid ?: return ScanResult.Error("Please sign in first.")
        val cleanToken = rawToken.trim()
        if (!QrUtils.isValidTokenFormat(cleanToken)) {
            return ScanResult.Error("වලංගු නොවන QR Token ආකෘතියකි (UGT-...).")
        }
        return try {
            // Pure server-side opaque token lookup inside the active guild ONLY (cross-guild isolated)
            val querySnap = db.collection("guilds").document(guild.id)
                .collection("members")
                .whereEqualTo("qrToken", cleanToken)
                .limit(1)
                .get().await()
            val member = querySnap.documents.firstOrNull()
                ?.toObject(Member::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return ScanResult.Error("මෙම පාසල් සංසදය තුළ වලංගු QR Token හමු නොවීය.")

            if (member.qrRevoked) {
                return ScanResult.Error("මෙම QR Token පරිපාලක විසින් අවලංගු කර ඇත.")
            }
            if (member.qrTokenExpiryMs in 1 until scanTimeMs) {
                return ScanResult.Error("QR Token කල් ඉකුත් වී ඇත. අලුත් කේතයක් නිකුත් කරන්න.")
            }

            if (recordType == "MORNING") {
                val docId = "MORNING_${dateKey}_${member.id}"
                val docRef = db.collection("guilds").document(guild.id).collection("attendance").document(docId)
                val existingSnap = docRef.get().await()
                if (existingSnap.exists()) {
                    return ScanResult.Warning("Duplicate morning check-in blocked for ${member.fullNameEn}.", member.fullNameEn)
                }

                // Evaluate cutoff time
                val cal = Calendar.getInstance().apply { timeInMillis = scanTimeMs }
                val minutesOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
                val cutoffMinutes = guild.morningCutoffHour.toInt() * 60 + guild.morningCutoffMinute.toInt()
                val isLate = minutesOfDay > cutoffMinutes
                val minutesLate = (minutesOfDay - cutoffMinutes).coerceAtLeast(0)
                val status = if (isLate) "LATE" else "PRESENT"

                val batch = db.batch()
                val attData = mutableMapOf<String, Any>(
                    "recordType" to "MORNING",
                    "dateKey" to dateKey,
                    "memberId" to member.id,
                    "admissionNo" to member.admissionNo,
                    "memberName" to member.fullNameEn,
                    "grade" to member.grade,
                    "houseId" to member.houseId,
                    "houseName" to member.houseName,
                    "dutyId" to "",
                    "dutyTitle" to "Morning Attendance",
                    "status" to status,
                    "source" to source,
                    "checkInAtMs" to scanTimeMs,
                    "recordedByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (offlineClientId.isNotBlank()) attData["offlineClientId"] = offlineClientId
                batch.set(docRef, attData)

                if (isLate) {
                    val lateRef = db.collection("guilds").document(guild.id).collection("late_register").document("LATE_${dateKey}_${member.id}")
                    batch.set(
                        lateRef,
                        mapOf(
                            "memberId" to member.id,
                            "admissionNo" to member.admissionNo,
                            "memberName" to member.fullNameEn,
                            "grade" to member.grade,
                            "dateKey" to dateKey,
                            "arrivalTimeText" to QrUtils.formatTime(scanTimeMs),
                            "minutesLate" to minutesLate.toLong().coerceAtLeast(1L),
                            "reasonCategory" to "Unrecorded (Auto)",
                            "confidentialNote" to "Logged automatically past cutoff ${guild.cutoffFormatted}",
                            "recordedByUid" to uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
                batch.commit().await()
                appendAuditLog(guild.id, "SCAN_MORNING_$status", "ATTENDANCE", docId, "${member.fullNameEn} marked $status via $source")
                return ScanResult.Success(
                    message = if (isLate) "Late arrival (+$minutesLate min) logged to confidential register." else "Morning attendance marked on time.",
                    memberName = member.fullNameEn,
                    badge = if (isLate) "LATE +${minutesLate}m" else "PRESENT",
                )
            } else {
                val activeDuty = duty ?: return ScanResult.Error("Select a special duty session first.")
                if (activeDuty.assignedMemberIds.isNotEmpty() && !activeDuty.assignedMemberIds.contains(member.id)) {
                    return ScanResult.Error("${member.fullNameEn} is not assigned to '${activeDuty.titleEn}'.")
                }
                val docId = "DUTY_${activeDuty.id}_${member.id}"
                val docRef = db.collection("guilds").document(guild.id).collection("attendance").document(docId)
                val existingSnap = docRef.get().await()
                if (!existingSnap.exists()) {
                    val attData = mutableMapOf<String, Any>(
                        "recordType" to "SPECIAL_DUTY",
                        "dateKey" to dateKey,
                        "memberId" to member.id,
                        "admissionNo" to member.admissionNo,
                        "memberName" to member.fullNameEn,
                        "grade" to member.grade,
                        "houseId" to member.houseId,
                        "houseName" to member.houseName,
                        "dutyId" to activeDuty.id,
                        "dutyTitle" to activeDuty.titleEn,
                        "status" to "CHECKED_IN",
                        "source" to source,
                        "checkInAtMs" to scanTimeMs,
                        "recordedByUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    if (offlineClientId.isNotBlank()) attData["offlineClientId"] = offlineClientId
                    docRef.set(attData).await()
                    appendAuditLog(guild.id, "DUTY_CHECK_IN", "ATTENDANCE", docId, "${member.fullNameEn} checked IN to ${activeDuty.titleEn}")
                    return ScanResult.Success(
                        message = "Checked in for ${activeDuty.titleEn} at ${QrUtils.formatTime(scanTimeMs)}.",
                        memberName = member.fullNameEn,
                        badge = "CHECKED IN",
                    )
                } else {
                    val currentStatus = existingSnap.getString("status").orEmpty()
                    if (currentStatus == "COMPLETED") {
                        return ScanResult.Warning("${member.fullNameEn} already completed this duty.", member.fullNameEn)
                    }
                    val checkInMs = existingSnap.getLong("checkInAtMs") ?: scanTimeMs
                    val durationMin = ((scanTimeMs - checkInMs) / 60000L).coerceAtLeast(1L).coerceAtMost(1440L)
                    docRef.update(
                        mapOf(
                            "status" to "COMPLETED",
                            "checkOutAtMs" to scanTimeMs.coerceAtLeast(checkInMs),
                            "durationMinutes" to durationMin,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                    appendAuditLog(guild.id, "DUTY_CHECK_OUT", "ATTENDANCE", docId, "${member.fullNameEn} checked OUT ($durationMin min)")
                    return ScanResult.Success(
                        message = "Checked out from ${activeDuty.titleEn}. Duration: $durationMin min.",
                        memberName = member.fullNameEn,
                        badge = "DONE • ${durationMin}m",
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "guilds/${guild.id}/attendance")
            ScanResult.Error(e.localizedMessage ?: "Scan verification failed.")
        }
    }

    // ---------------------------------------------------------
    // Confidential Late Register (manual entry)
    // ---------------------------------------------------------
    suspend fun addManualLateEntry(
        guildId: String,
        member: Member,
        minutesLate: Long,
        reasonCategory: String,
        confidentialNote: String,
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val now = System.currentTimeMillis()
        val dateKey = QrUtils.todayDateKey(now)
        return try {
            val id = "LATE_${dateKey}_${member.id}_${UUID.randomUUID().toString().take(4)}"
            db.collection("guilds").document(guildId).collection("late_register").document(id).set(
                mapOf(
                    "memberId" to member.id,
                    "admissionNo" to member.admissionNo,
                    "memberName" to member.fullNameEn,
                    "grade" to member.grade,
                    "dateKey" to dateKey,
                    "arrivalTimeText" to QrUtils.formatTime(now),
                    "minutesLate" to minutesLate.coerceIn(1L, 600L),
                    "reasonCategory" to reasonCategory.take(60),
                    "confidentialNote" to confidentialNote.trim().take(500),
                    "recordedByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            appendAuditLog(guildId, "LATE_MANUAL", "LATE_REGISTER", id, "Logged late arrival for ${member.fullNameEn} (+${minutesLate}m)")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "guilds/$guildId/late_register")
            Result.failure(e)
        }
    }

    // ---------------------------------------------------------
    // Safeguarding Referrals (Non-Punitive, Least Privilege)
    // ---------------------------------------------------------
    suspend fun submitSafeguardingReferral(
        guildId: String,
        subjectRef: String,
        grade: String,
        category: String,
        urgency: String,
        supportNeeded: String,
        nonPunitiveNote: String,
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val id = "sg_${UUID.randomUUID().toString().take(10)}"
            db.collection("guilds").document(guildId).collection("safeguarding").document(id).set(
                mapOf(
                    "subjectRef" to subjectRef.trim().take(100),
                    "grade" to grade.trim().take(40),
                    "category" to category,
                    "urgency" to urgency,
                    "supportNeeded" to supportNeeded.trim().take(1000),
                    "nonPunitiveNote" to nonPunitiveNote.trim().take(1000),
                    "status" to "OPEN",
                    "referredByUid" to uid,
                    "assignedToName" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            appendAuditLog(guildId, "SAFEGUARDING_CREATED", "SAFEGUARDING", id, "Non-punitive referral submitted ($category / $urgency)")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "guilds/$guildId/safeguarding")
            Result.failure(e)
        }
    }

    suspend fun updateSafeguardingStatus(
        guildId: String,
        referralId: String,
        status: String,
        assignedToName: String,
        note: String,
    ): Result<Unit> {
        return try {
            db.collection("guilds").document(guildId).collection("safeguarding").document(referralId).update(
                mapOf(
                    "status" to status,
                    "assignedToName" to assignedToName.trim().take(120),
                    "nonPunitiveNote" to note.trim().take(1000),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            appendAuditLog(guildId, "SAFEGUARDING_UPDATED", "SAFEGUARDING", referralId, "Updated referral status to $status")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "guilds/$guildId/safeguarding/$referralId")
            Result.failure(e)
        }
    }

    // ---------------------------------------------------------
    // Notices & Official Documents
    // ---------------------------------------------------------
    suspend fun createNotice(
        guildId: String,
        titleEn: String,
        titleSi: String,
        bodyEn: String,
        bodySi: String,
        priority: String,
        pinned: Boolean,
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val authorName = (auth.currentUser?.displayName?.takeIf { it.isNotBlank() } ?: auth.currentUser?.email.orEmpty()).take(120)
        return try {
            val id = "n_${UUID.randomUUID().toString().take(10)}"
            db.collection("guilds").document(guildId).collection("notices").document(id).set(
                mapOf(
                    "titleEn" to titleEn.trim().take(140),
                    "titleSi" to titleSi.trim().ifBlank { titleEn.trim() }.take(140),
                    "bodyEn" to bodyEn.trim().take(2000),
                    "bodySi" to bodySi.trim().ifBlank { bodyEn.trim() }.take(2000),
                    "priority" to priority,
                    "pinned" to pinned,
                    "authorUid" to uid,
                    "authorName" to authorName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            appendAuditLog(guildId, "CREATE_NOTICE", "NOTICE", id, "Posted notice: $titleEn")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "guilds/$guildId/notices")
            Result.failure(e)
        }
    }

    suspend fun deleteNotice(guildId: String, noticeId: String): Result<Unit> =
        try {
            db.collection("guilds").document(guildId).collection("notices").document(noticeId).delete().await()
            appendAuditLog(guildId, "DELETE_NOTICE", "NOTICE", noticeId, "Removed notice")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "guilds/$guildId/notices/$noticeId")
            Result.failure(e)
        }

    suspend fun createDocument(
        guildId: String,
        titleEn: String,
        titleSi: String,
        category: String,
        version: String,
        summary: String,
        externalUrl: String,
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val id = "doc_${UUID.randomUUID().toString().take(10)}"
            db.collection("guilds").document(guildId).collection("documents").document(id).set(
                mapOf(
                    "titleEn" to titleEn.trim().take(140),
                    "titleSi" to titleSi.trim().ifBlank { titleEn.trim() }.take(140),
                    "category" to category,
                    "version" to version.trim().ifBlank { "v1.0" }.take(24),
                    "summary" to summary.trim().take(600),
                    "externalUrl" to externalUrl.trim().take(500),
                    "uploadedByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            appendAuditLog(guildId, "CREATE_DOCUMENT", "DOCUMENT", id, "Added document: $titleEn")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "guilds/$guildId/documents")
            Result.failure(e)
        }
    }

    // ---------------------------------------------------------
    // Append-Only Audit Log
    // ---------------------------------------------------------
    private suspend fun appendAuditLog(
        guildId: String,
        action: String,
        entityType: String,
        entityId: String,
        summary: String,
    ) {
        val uid = auth.currentUser?.uid ?: return
        val email = auth.currentUser?.email.orEmpty().take(200)
        try {
            val logId = "aud_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
            db.collection("guilds").document(guildId).collection("audit_logs").document(logId).set(
                mapOf(
                    "actorUid" to uid,
                    "actorEmail" to email,
                    "action" to action.take(64),
                    "entityType" to entityType.take(64),
                    "entityId" to entityId.take(128),
                    "summary" to summary.take(400),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } catch (_: Exception) {
            // Non-blocking audit best-effort fallback when secondary batch commits
        }
    }
}
