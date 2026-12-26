package com.example.core

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val SUPER_ADMIN_EMAIL = "ashenmadhubhashana@gmail.com"
const val MAX_GUILDS_LIMIT = 30

@Keep
enum class GuildRole(val displayEn: String, val displaySi: String) {
    SCHOOL_ADMIN("School Admin", "පාසල් පරිපාලක"),
    TEACHER("Teacher", "ගුරුතුමා / ගුරුතුමිය"),
    HEAD_PREFECT("Head Prefect", "ප්‍රධාන ශිෂ්‍ය නායක"),
    DEPUTY_HEAD_PREFECT("Deputy Head Prefect", "නියෝජ්‍ය ප්‍රධාන ශිෂ්‍ය නායක"),
    PREFECT("Prefect", "ශිෂ්‍ය නායක");

    fun label(lang: AppLanguage): String = if (lang == AppLanguage.SI) displaySi else displayEn
    val isAdmin: Boolean get() = this == SCHOOL_ADMIN || this == TEACHER
    val isOfficer: Boolean get() = isAdmin || this == HEAD_PREFECT || this == DEPUTY_HEAD_PREFECT

    companion object {
        fun fromRaw(raw: String?): GuildRole =
            when (raw) {
                "GUILD_ADMIN" -> SCHOOL_ADMIN
                "TEACHER_IN_CHARGE" -> TEACHER
                "SENIOR_PREFECT" -> DEPUTY_HEAD_PREFECT
                else -> entries.firstOrNull { it.name == raw } ?: PREFECT
            }
    }
}

@Keep
@IgnoreExtraProperties
data class SystemConfig(
    val maxGuilds: Long = MAX_GUILDS_LIMIT.toLong(),
    val activeGuildCount: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val language: String = "SI",
    val activeGuildId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserMembership(
    @DocumentId val id: String = "",
    val guildId: String = "",
    val guildNameEn: String = "",
    val guildNameSi: String = "",
    val role: String = GuildRole.PREFECT.name,
    val status: String = "PENDING",
    val memberId: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedRole: GuildRole get() = GuildRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class Guild(
    @DocumentId val id: String = "",
    val nameEn: String = "",
    val nameSi: String = "",
    val registrationNumber: String = "",
    val descriptionEn: String = "",
    val descriptionSi: String = "",
    val adminUid: String = "",
    val adminEmail: String = "",
    val joinCode: String = "",
    val status: String = "PENDING",
    val morningCutoffHour: Long = 7L,
    val morningCutoffMinute: Long = 30L,
    val crestPreset: String = "SHIELD_EMERALD",
    val bannerPreset: String = "ARCHITECTURAL",
    val primaryHex: String = "#0B5D34",
    val accentHex: String = "#F5C518",
    val approvalMode: String = "ADMIN_ONLY",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun displayName(lang: AppLanguage): String =
        if (lang == AppLanguage.SI && nameSi.isNotBlank()) nameSi else nameEn

    val cutoffFormatted: String
        get() = "%02d:%02d".format(morningCutoffHour.toInt(), morningCutoffMinute.toInt())
}

@Keep
@IgnoreExtraProperties
data class JoinCodeIndex(
    @DocumentId val code: String = "",
    val guildId: String = "",
    val status: String = "PENDING",
    val nameEn: String = "",
    val nameSi: String = "",
    val ownerUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Member(
    @DocumentId val id: String = "",
    val userId: String = "",
    val admissionNo: String = "",
    val fullNameEn: String = "",
    val fullNameSi: String = "",
    val grade: String = "",
    val className: String = "",
    val role: String = GuildRole.PREFECT.name,
    val houseId: String = "",
    val houseName: String = "",
    val notes: String = "",
    val status: String = "ACTIVE",
    val qrToken: String = "", // Pure opaque secure token (NO PII)
    val qrTokenExpiryMs: Long = 0L,
    val qrRevoked: Boolean = false,
    val points: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedRole: GuildRole get() = GuildRole.fromRaw(role)
    fun displayName(lang: AppLanguage): String =
        if (lang == AppLanguage.SI && fullNameSi.isNotBlank()) fullNameSi else fullNameEn
    val gradeAndClass: String
        get() = if (className.isNotBlank()) "$grade-$className" else grade
}

@Keep
@IgnoreExtraProperties
data class JoinApplication(
    @DocumentId val id: String = "",
    val applicantUid: String = "",
    val applicantEmail: String = "",
    val admissionNo: String = "",
    val fullNameEn: String = "",
    val fullNameSi: String = "",
    val grade: String = "",
    val className: String = "",
    val requestedRole: String = GuildRole.PREFECT.name,
    val houseId: String = "",
    val houseName: String = "",
    val notes: String = "",
    val status: String = "PENDING",
    val reviewedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class House(
    @DocumentId val id: String = "",
    val nameEn: String = "",
    val nameSi: String = "",
    val colorHex: String = "#0B5D34",
    val captainName: String = "",
    val points: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun displayName(lang: AppLanguage): String =
        if (lang == AppLanguage.SI && nameSi.isNotBlank()) nameSi else nameEn
}

@Keep
@IgnoreExtraProperties
data class PointLog(
    @DocumentId val id: String = "",
    val houseId: String = "",
    val houseName: String = "",
    val memberId: String = "",
    val memberName: String = "",
    val delta: Long = 0L,
    val reason: String = "",
    val awardedByUid: String = "",
    val awardedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Duty(
    @DocumentId val id: String = "",
    val titleEn: String = "",
    val titleSi: String = "",
    val location: String = "",
    val dutyDate: String = "",
    val startTime: String = "",
    val endTime: String = "",
    val dutyType: String = "SPECIAL",
    val assignedMemberIds: List<String> = emptyList(),
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun displayTitle(lang: AppLanguage): String =
        if (lang == AppLanguage.SI && titleSi.isNotBlank()) titleSi else titleEn
}

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val recordType: String = "MORNING",
    val dateKey: String = "",
    val memberId: String = "",
    val admissionNo: String = "",
    val memberName: String = "",
    val grade: String = "",
    val houseId: String = "",
    val houseName: String = "",
    val dutyId: String = "",
    val dutyTitle: String = "",
    val status: String = "PRESENT",
    val source: String = "QR", // QR, MANUAL, OFFLINE_SYNC
    val checkInAtMs: Long = 0L,
    val checkOutAtMs: Long = 0L,
    val durationMinutes: Long = 0L,
    val offlineClientId: String = "",
    val recordedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LateEntry(
    @DocumentId val id: String = "",
    val memberId: String = "",
    val admissionNo: String = "",
    val memberName: String = "",
    val grade: String = "",
    val dateKey: String = "",
    val arrivalTimeText: String = "",
    val minutesLate: Long = 0L,
    val reasonCategory: String = "Transport",
    val confidentialNote: String = "",
    val recordedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SafeguardingReferral(
    @DocumentId val id: String = "",
    val subjectRef: String = "",
    val grade: String = "",
    val category: String = "WELLBEING",
    val urgency: String = "ROUTINE",
    val supportNeeded: String = "",
    val nonPunitiveNote: String = "",
    val status: String = "OPEN",
    val referredByUid: String = "",
    val assignedToName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Notice(
    @DocumentId val id: String = "",
    val titleEn: String = "",
    val titleSi: String = "",
    val bodyEn: String = "",
    val bodySi: String = "",
    val priority: String = "NORMAL",
    val pinned: Boolean = false,
    val authorUid: String = "",
    val authorName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun displayTitle(lang: AppLanguage): String =
        if (lang == AppLanguage.SI && titleSi.isNotBlank()) titleSi else titleEn

    fun displayBody(lang: AppLanguage): String =
        if (lang == AppLanguage.SI && bodySi.isNotBlank()) bodySi else bodyEn
}

@Keep
@IgnoreExtraProperties
data class GuildDocument(
    @DocumentId val id: String = "",
    val titleEn: String = "",
    val titleSi: String = "",
    val category: String = "CHARTER",
    val version: String = "v1.0",
    val summary: String = "",
    val externalUrl: String = "",
    val uploadedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun displayTitle(lang: AppLanguage): String =
        if (lang == AppLanguage.SI && titleSi.isNotBlank()) titleSi else titleEn
}

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val action: String = "",
    val entityType: String = "",
    val entityId: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
data class OfflineScanEvent(
    val clientEventId: String,
    val guildId: String,
    val rawToken: String,
    val recordType: String, // MORNING or SPECIAL_DUTY
    val dutyId: String = "",
    val source: String = "QR", // QR, MANUAL
    val scannedAtMs: Long,
    val dateKey: String,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface ScanResult {
    data class Success(val message: String, val memberName: String, val badge: String) : ScanResult
    data class Warning(val message: String, val memberName: String = "") : ScanResult
    data class Error(val message: String) : ScanResult
}
