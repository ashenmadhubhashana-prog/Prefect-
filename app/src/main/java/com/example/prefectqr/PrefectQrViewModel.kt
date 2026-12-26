package com.example.prefectqr

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppLanguage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PqrUiState(
    val language: AppLanguage = AppLanguage.SI,
    val isLoading: Boolean = true,
    val school: PqrSchool? = null,
    val leaders: List<StudentLeader> = emptyList(),
    val auditLogs: List<PqrAuditLog> = emptyList(),
    val lastScanResult: PqrScanResult? = null,
    val toastMessage: String? = null,
)

class PrefectQrViewModel(
    private val repository: PrefectQrRepository,
    initialLanguage: AppLanguage = AppLanguage.SI,
) : ViewModel() {
    private val _state = MutableStateFlow(PqrUiState(language = initialLanguage))
    val state: StateFlow<PqrUiState> = _state.asStateFlow()

    private var childJobs = mutableListOf<Job>()
    private var observedSchoolId: String? = null

    init {
        viewModelScope.launch {
            repository.observeMySchool()
                .catch { e ->
                    if (e !is FirebaseFirestoreException && e is CancellationException) throw e
                    Log.w("PrefectQR", "School stream error: ${e.message}")
                    _state.update { it.copy(isLoading = false) }
                }
                .collect { school ->
                    _state.update { it.copy(school = school, isLoading = false) }
                    if (school != null && observedSchoolId != school.schoolId) {
                        observeSchoolData(school.schoolId)
                    }
                }
        }
    }

    private fun observeSchoolData(schoolId: String) {
        childJobs.forEach { it.cancel() }
        childJobs.clear()
        observedSchoolId = schoolId

        childJobs += viewModelScope.launch {
            repository.observeLeaders(schoolId)
                .catch { e ->
                    if (e !is FirebaseFirestoreException && e is CancellationException) throw e
                    Log.w("PrefectQR", "Leaders stream error: ${e.message}")
                }
                .collect { list -> _state.update { it.copy(leaders = list) } }
        }
        childJobs += viewModelScope.launch {
            repository.observeAuditLogs(schoolId)
                .catch { e ->
                    if (e !is FirebaseFirestoreException && e is CancellationException) throw e
                    Log.w("PrefectQR", "Audit stream error: ${e.message}")
                }
                .collect { logs -> _state.update { it.copy(auditLogs = logs) } }
        }
    }

    fun setLanguage(lang: AppLanguage) = _state.update { it.copy(language = lang) }
    fun clearToast() = _state.update { it.copy(toastMessage = null) }
    fun clearScan() = _state.update { it.copy(lastScanResult = null) }
    private fun toast(msg: String) = _state.update { it.copy(toastMessage = msg) }

    fun saveSchool(nameSi: String, nameEn: String, logoBase64: String, primaryHex: String, accentHex: String) {
        viewModelScope.launch {
            repository.saveSchool(_state.value.school, nameSi, nameEn, logoBase64, primaryHex, accentHex).fold(
                onSuccess = { saved ->
                    _state.update { it.copy(school = saved) }
                    toast("School profile saved!")
                },
                onFailure = { toast(it.localizedMessage ?: "Failed to save school.") },
            )
        }
    }

    fun saveLeader(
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
    ) {
        val sid = _state.value.school?.schoolId ?: return
        viewModelScope.launch {
            repository.saveLeader(sid, existing, fullName, admissionNo, grade, className, position, house, phone, notes, photoBase64).fold(
                onSuccess = { toast(if (existing == null) "Student leader added & QR generated!" else "Updated student leader.") },
                onFailure = { toast(it.localizedMessage ?: "Failed to save leader.") },
            )
        }
    }

    fun regenerateQr(leader: StudentLeader) {
        val sid = _state.value.school?.schoolId ?: return
        viewModelScope.launch {
            repository.regenerateQr(sid, leader).fold(
                onSuccess = { toast("New opaque QR token issued!") },
                onFailure = { toast(it.localizedMessage ?: "Failed to regenerate QR.") },
            )
        }
    }

    fun setLeaderStatus(leader: StudentLeader, status: String) {
        val sid = _state.value.school?.schoolId ?: return
        viewModelScope.launch {
            repository.setLeaderStatus(sid, leader, status).fold(
                onSuccess = { toast("Status updated to $status.") },
                onFailure = { toast(it.localizedMessage ?: "Failed to update status.") },
            )
        }
    }

    fun verifyQr(rawToken: String) {
        val sid = _state.value.school?.schoolId ?: return
        viewModelScope.launch {
            val res = repository.verifyQrToken(sid, rawToken)
            _state.update { it.copy(lastScanResult = res) }
        }
    }

    fun exportPng(context: Context, leader: StudentLeader) {
        val school = _state.value.school ?: return
        PrefectQrExportUtils.exportSingleCardPng(context, school, leader, _state.value.language).fold(
            onSuccess = { toast("ID Card PNG ready to share/save.") },
            onFailure = { toast(it.localizedMessage ?: "PNG export failed.") },
        )
    }

    fun exportPdf(context: Context, leader: StudentLeader) {
        val school = _state.value.school ?: return
        PrefectQrExportUtils.exportSingleCardPdf(context, school, leader, _state.value.language).fold(
            onSuccess = { toast("ID Card PDF ready to share/save.") },
            onFailure = { toast(it.localizedMessage ?: "PDF export failed.") },
        )
    }

    fun exportAllA4(context: Context, openPrint: Boolean) {
        val school = _state.value.school ?: return
        PrefectQrExportUtils.exportAllCardsA4Pdf(context, school, _state.value.leaders, _state.value.language, openPrint).fold(
            onSuccess = { toast(if (openPrint) "Opening A4 Print preview..." else "Bulk A4 PDF ready to share/save.") },
            onFailure = { toast(it.localizedMessage ?: "A4 export failed.") },
        )
    }

    override fun onCleared() {
        childJobs.forEach { it.cancel() }
        super.onCleared()
    }
}
