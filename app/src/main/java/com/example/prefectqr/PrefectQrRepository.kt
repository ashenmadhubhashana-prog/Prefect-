package com.example.prefectqr

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

class PrefectQrRepository(private val db: FirebaseFirestore) {
    private val auth get() = Firebase.auth
    private val uid get() = auth.currentUser?.uid.orEmpty()
    private val email get() = auth.currentUser?.email.orEmpty()

    private fun schoolDoc(schoolId: String) = db.collection("pqr_schools").document(schoolId)
    private fun leadersCol(schoolId: String) = schoolDoc(schoolId).collection("leaders")
    private fun tokensCol(schoolId: String) = schoolDoc(schoolId).collection("qr_tokens")
    private fun auditCol(schoolId: String) = schoolDoc(schoolId).collection("audit_logs")

    fun observeMySchool(): Flow<PqrSchool?> = callbackFlow {
        val reg: ListenerRegistration = db.collection("pqr_schools")
            .whereEqualTo("adminUid", uid)
            .limit(1)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(err)
                    return@addSnapshotListener
                }
                val doc = snap?.documents?.firstOrNull()
                if (doc == null) {
                    trySend(null)
                } else {
                    trySend(
                        PqrSchool(
                            schoolId = doc.getString("schoolId") ?: doc.id,
                            adminUid = doc.getString("adminUid").orEmpty(),
                            adminEmail = doc.getString("adminEmail").orEmpty(),
                            nameSi = doc.getString("nameSi").orEmpty(),
                            nameEn = doc.getString("nameEn").orEmpty(),
                            logoBase64 = doc.getString("logoBase64").orEmpty(),
                            primaryHex = doc.getString("primaryHex") ?: "#0B5D34",
                            accentHex = doc.getString("accentHex") ?: "#F5C518",
                            createdAt = doc.getTimestamp("createdAt"),
                            updatedAt = doc.getTimestamp("updatedAt"),
                        )
                    )
                }
            }
        awaitClose { reg.remove() }
    }

    fun observeLeaders(schoolId: String): Flow<List<StudentLeader>> = callbackFlow {
        val reg = leadersCol(schoolId).addSnapshotListener { snap, err ->
            if (err != null) {
                close(err)
                return@addSnapshotListener
            }
            val list = snap?.documents?.mapNotNull { d ->
                val status = d.getString("status") ?: "ACTIVE"
                if (status == "DELETED") return@mapNotNull null
                StudentLeader(
                    id = d.id,
                    schoolId = d.getString("schoolId") ?: schoolId,
                    fullName = d.getString("fullName").orEmpty(),
                    admissionNo = d.getString("admissionNo").orEmpty(),
                    grade = d.getString("grade").orEmpty(),
                    className = d.getString("className").orEmpty(),
                    position = d.getString("position") ?: PrefectPosition.PREFECT.name,
                    house = d.getString("house").orEmpty(),
                    phone = d.getString("phone").orEmpty(),
                    notes = d.getString("notes").orEmpty(),
                    photoBase64 = d.getString("photoBase64").orEmpty(),
                    qrToken = d.getString("qrToken").orEmpty(),
                    qrStatus = d.getString("qrStatus") ?: "ACTIVE",
                    status = status,
                    createdAt = d.getTimestamp("createdAt"),
                    updatedAt = d.getTimestamp("updatedAt"),
                )
            }?.sortedByDescending { it.createdAt?.seconds ?: 0L }.orEmpty()
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    fun observeAuditLogs(schoolId: String): Flow<List<PqrAuditLog>> = callbackFlow {
        val reg = auditCol(schoolId).addSnapshotListener { snap, err ->
            if (err != null) {
                close(err)
                return@addSnapshotListener
            }
            val list = snap?.documents?.map { d ->
                PqrAuditLog(
                    id = d.id,
                    schoolId = d.getString("schoolId") ?: schoolId,
                    actorUid = d.getString("actorUid").orEmpty(),
                    actorEmail = d.getString("actorEmail").orEmpty(),
                    action = d.getString("action").orEmpty(),
                    entityType = d.getString("entityType").orEmpty(),
                    entityId = d.getString("entityId").orEmpty(),
                    summary = d.getString("summary").orEmpty(),
                    createdAt = d.getTimestamp("createdAt"),
                )
            }?.sortedByDescending { it.createdAt?.seconds ?: 0L }.orEmpty()
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    private suspend fun writeAudit(schoolId: String, action: String, entityType: String, entityId: String, summary: String) {
        val id = "aud_${UUID.randomUUID().toString().take(12)}"
        auditCol(schoolId).document(id).set(
            mapOf(
                "schoolId" to schoolId,
                "actorUid" to uid,
                "actorEmail" to email,
                "action" to action.take(64),
                "entityType" to entityType.take(40),
                "entityId" to entityId.take(128),
                "summary" to summary.take(400),
                "createdAt" to Timestamp.now(),
            )
        ).await()
    }

    suspend fun saveSchool(
        existing: PqrSchool?,
        nameSi: String,
        nameEn: String,
        logoBase64: String,
        primaryHex: String,
        accentHex: String,
    ): Result<PqrSchool> = runCatching {
        val now = Timestamp.now()
        val safeSi = nameSi.trim().ifBlank { nameEn.trim() }
        val safeEn = nameEn.trim().ifBlank { nameSi.trim() }
        require(safeSi.isNotBlank()) { "School name is required." }

        val schoolId = existing?.schoolId ?: PrefectQrImageUtils.generateSchoolId(safeEn)
        val data = hashMapOf<String, Any>(
            "schoolId" to schoolId,
            "adminUid" to (existing?.adminUid ?: uid),
            "adminEmail" to (existing?.adminEmail ?: email),
            "nameSi" to safeSi,
            "nameEn" to safeEn,
            "logoBase64" to logoBase64.ifBlank { existing?.logoBase64.orEmpty() },
            "primaryHex" to primaryHex.ifBlank { "#0B5D34" },
            "accentHex" to accentHex.ifBlank { "#F5C518" },
            "createdAt" to (existing?.createdAt ?: now),
            "updatedAt" to now,
        )
        schoolDoc(schoolId).set(data).await()
        writeAudit(schoolId, if (existing == null) "SCHOOL_CREATED" else "SCHOOL_UPDATED", "SCHOOL", schoolId, "Saved $safeSi")
        PqrSchool(
            schoolId = schoolId,
            adminUid = data["adminUid"] as String,
            adminEmail = data["adminEmail"] as String,
            nameSi = safeSi,
            nameEn = safeEn,
            logoBase64 = data["logoBase64"] as String,
            primaryHex = data["primaryHex"] as String,
            accentHex = data["accentHex"] as String,
            createdAt = data["createdAt"] as Timestamp,
            updatedAt = now,
        )
    }

    suspend fun saveLeader(
        schoolId: String,
        existing: StudentLeader?,
        fullName: String,
        admissionNo: String,
        grade: String,
        className: String,
        position: PrefectPosition,
        house: String,
        phone: String,
        notes: String,
        photoBase64: String,
    ): Result<Unit> = runCatching {
        val now = Timestamp.now()
        require(fullName.trim().length >= 2) { "Full name is required." }
        require(admissionNo.isNotBlank()) { "Admission number is required." }
        require(grade.isNotBlank()) { "Grade is required." }

        val leaderId = existing?.id ?: "ldr_${UUID.randomUUID().toString().take(12)}"
        val qrToken = existing?.qrToken?.takeIf { it.startsWith("PQR-") } ?: PrefectQrImageUtils.generateOpaqueToken()
        val qrStatus = existing?.qrStatus ?: "ACTIVE"
        val data = hashMapOf<String, Any>(
            "schoolId" to schoolId,
            "fullName" to fullName.trim(),
            "admissionNo" to admissionNo.trim(),
            "grade" to grade.trim(),
            "className" to className.trim(),
            "position" to position.name,
            "house" to house.trim(),
            "phone" to phone.trim(),
            "notes" to notes.trim(),
            "photoBase64" to photoBase64.ifBlank { existing?.photoBase64.orEmpty() },
            "qrToken" to qrToken,
            "qrStatus" to qrStatus,
            "status" to (existing?.status ?: "ACTIVE"),
            "createdAt" to (existing?.createdAt ?: now),
            "updatedAt" to now,
        )
        leadersCol(schoolId).document(leaderId).set(data).await()

        if (existing == null) {
            val tokId = "tok_${UUID.randomUUID().toString().take(12)}"
            tokensCol(schoolId).document(tokId).set(
                mapOf(
                    "schoolId" to schoolId,
                    "leaderId" to leaderId,
                    "token" to qrToken,
                    "status" to "ACTIVE",
                    "issuedAt" to now,
                    "updatedAt" to now,
                )
            ).await()
        }
        writeAudit(
            schoolId,
            if (existing == null) "LEADER_ADDED" else "LEADER_UPDATED",
            "LEADER",
            leaderId,
            "${fullName.trim()} (${admissionNo.trim()})",
        )
    }

    suspend fun regenerateQr(schoolId: String, leader: StudentLeader): Result<String> = runCatching {
        val now = Timestamp.now()
        // Revoke old tokens
        val oldTokens = tokensCol(schoolId).whereEqualTo("leaderId", leader.id).get().await()
        val batch = db.batch()
        oldTokens.documents.forEach { d ->
            if (d.getString("status") == "ACTIVE") {
                batch.update(d.reference, mapOf("status" to "REVOKED", "updatedAt" to now))
            }
        }
        val newToken = PrefectQrImageUtils.generateOpaqueToken()
        val tokId = "tok_${UUID.randomUUID().toString().take(12)}"
        batch.set(
            tokensCol(schoolId).document(tokId),
            mapOf(
                "schoolId" to schoolId,
                "leaderId" to leader.id,
                "token" to newToken,
                "status" to "ACTIVE",
                "issuedAt" to now,
                "updatedAt" to now,
            ),
        )
        batch.update(
            leadersCol(schoolId).document(leader.id),
            mapOf("qrToken" to newToken, "qrStatus" to "ACTIVE", "updatedAt" to now),
        )
        batch.commit().await()
        writeAudit(schoolId, "QR_REGENERATED", "LEADER", leader.id, "Regenerated QR for ${leader.fullName}")
        newToken
    }

    suspend fun setLeaderStatus(schoolId: String, leader: StudentLeader, newStatus: String): Result<Unit> = runCatching {
        val now = Timestamp.now()
        val revokeQr = newStatus == "INACTIVE" || newStatus == "DELETED"
        val batch = db.batch()
        batch.update(
            leadersCol(schoolId).document(leader.id),
            mapOf(
                "status" to newStatus,
                "qrStatus" to if (revokeQr) "REVOKED" else "ACTIVE",
                "updatedAt" to now,
            ),
        )
        val tokens = tokensCol(schoolId).whereEqualTo("leaderId", leader.id).get().await()
        tokens.documents.forEach { d ->
            batch.update(d.reference, mapOf("status" to if (revokeQr) "REVOKED" else "ACTIVE", "updatedAt" to now))
        }
        batch.commit().await()
        writeAudit(schoolId, "LEADER_$newStatus", "LEADER", leader.id, "${leader.fullName} -> $newStatus")
    }

    suspend fun verifyQrToken(schoolId: String, rawToken: String): PqrScanResult {
        val clean = rawToken.trim().uppercase()
        if (!PrefectQrImageUtils.isValidToken(clean)) {
            return PqrScanResult.Invalid("Invalid PrefectQR token format (expected PQR-...).")
        }
        return try {
            val snap = leadersCol(schoolId)
                .whereEqualTo("qrToken", clean)
                .limit(1)
                .get()
                .await()
            val d = snap.documents.firstOrNull()
                ?: return PqrScanResult.Invalid("QR token not recognized in your school.")
            val status = d.getString("status") ?: "ACTIVE"
            val qrStatus = d.getString("qrStatus") ?: "ACTIVE"
            if (status != "ACTIVE" || qrStatus != "ACTIVE") {
                return PqrScanResult.Invalid("This QR code has been revoked or the student leader is inactive.")
            }
            val leader = StudentLeader(
                id = d.id,
                schoolId = schoolId,
                fullName = d.getString("fullName").orEmpty(),
                admissionNo = d.getString("admissionNo").orEmpty(),
                grade = d.getString("grade").orEmpty(),
                className = d.getString("className").orEmpty(),
                position = d.getString("position") ?: PrefectPosition.PREFECT.name,
                house = d.getString("house").orEmpty(),
                phone = d.getString("phone").orEmpty(),
                notes = d.getString("notes").orEmpty(),
                photoBase64 = d.getString("photoBase64").orEmpty(),
                qrToken = clean,
                qrStatus = qrStatus,
                status = status,
            )
            writeAudit(schoolId, "QR_VERIFIED", "LEADER", leader.id, "Verified ${leader.fullName}")
            PqrScanResult.Verified(leader)
        } catch (e: Exception) {
            PqrScanResult.Invalid(e.localizedMessage ?: "Verification failed.")
        }
    }
}
