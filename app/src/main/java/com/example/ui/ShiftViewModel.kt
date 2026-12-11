package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.RosterOcrService
import com.example.data.firebase.ShiftRepository
import com.example.data.model.CurrencyOption
import com.example.data.model.JOB_COLOR_PALETTE
import com.example.data.model.Job
import com.example.data.model.OcrExtractedShift
import com.example.data.model.OcrScanResult
import com.example.data.model.Shift
import com.example.data.model.ShiftSource
import com.example.data.model.UserProfile
import com.example.util.ShiftTimeUtils
import com.example.util.YearMonthKey
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DataState<out T> {
    data object Loading : DataState<Nothing>
    data class Success<T>(val data: T) : DataState<T>
    data class Error(val message: String) : DataState<Nothing>
}

sealed interface OcrUiState {
    data object Idle : OcrUiState
    data object Scanning : OcrUiState
    data class Ready(val result: OcrScanResult) : OcrUiState
    data class Error(val message: String) : OcrUiState
}

enum class MainTab(val route: String, val label: String) {
    CLOCK("clock", "Clock"),
    JOBS("jobs", "Jobs"),
    CALENDAR("calendar", "Calendar"),
    REPORT("report", "Report"),
    SETTINGS("settings", "Settings")
}

class ShiftViewModel(
    private val repository: ShiftRepository,
    private val ocrService: RosterOcrService,
    private val currentUserId: String,
    private val googleDisplayName: String
) : ViewModel() {

    val profileState: StateFlow<DataState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, DataState<UserProfile?>> { DataState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing user profile", rootError)
            emit(DataState.Error(rootError.message ?: "Erro ao carregar perfil."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = DataState.Loading
        )

    val jobsState: StateFlow<DataState<List<Job>>> = repository.observeJobs(currentUserId)
        .map<List<Job>, DataState<List<Job>>> { DataState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing jobs", rootError)
            emit(DataState.Error(rootError.message ?: "Erro ao carregar locais de trabalho."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = DataState.Loading
        )

    val shiftsState: StateFlow<DataState<List<Shift>>> = repository.observeShifts(currentUserId)
        .map<List<Shift>, DataState<List<Shift>>> { DataState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing shifts", rootError)
            emit(DataState.Error(rootError.message ?: "Erro ao carregar turnos."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = DataState.Loading
        )

    private val _selectedMonth = MutableStateFlow(YearMonthKey.current())
    val selectedMonth: StateFlow<YearMonthKey> = _selectedMonth.asStateFlow()

    private val _selectedJobFilterId = MutableStateFlow<String?>(null)
    val selectedJobFilterId: StateFlow<String?> = _selectedJobFilterId.asStateFlow()

    private val _calendarGridMode = MutableStateFlow(false)
    val calendarGridMode: StateFlow<Boolean> = _calendarGridMode.asStateFlow()

    private val _darkTheme = MutableStateFlow(true)
    val darkTheme: StateFlow<Boolean> = _darkTheme.asStateFlow()

    private val _language = MutableStateFlow("pt")
    val language: StateFlow<String> = _language.asStateFlow()

    private val _nowMillis = MutableStateFlow(System.currentTimeMillis())
    val nowMillis: StateFlow<Long> = _nowMillis.asStateFlow()

    private val _ocrState = MutableStateFlow<OcrUiState>(OcrUiState.Idle)
    val ocrState: StateFlow<OcrUiState> = _ocrState.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUserId, googleDisplayName)
        }
        viewModelScope.launch {
            repository.observeUserProfile(currentUserId).collect { prof ->
                prof?.language?.let { code ->
                    if (code.isNotBlank()) _language.value = code
                }
            }
        }
        viewModelScope.launch {
            while (true) {
                delay(1000L)
                _nowMillis.value = System.currentTimeMillis()
            }
        }
    }

    fun showMessage(message: String) {
        _actionMessage.value = message
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun setSelectedMonth(month: YearMonthKey) {
        _selectedMonth.value = month
    }

    fun previousMonth() {
        _selectedMonth.value = _selectedMonth.value.previous()
    }

    fun nextMonth() {
        _selectedMonth.value = _selectedMonth.value.next()
    }

    fun setJobFilter(jobId: String?) {
        _selectedJobFilterId.value = jobId
        if (jobId != null) {
            viewModelScope.launch {
                repository.updateDefaultJob(currentUserId, jobId)
            }
        }
    }

    fun toggleCalendarGridMode() {
        _calendarGridMode.value = !_calendarGridMode.value
    }

    fun setDarkTheme(enabled: Boolean) {
        _darkTheme.value = enabled
    }

    fun updateLanguage(langCode: String) {
        _language.value = langCode
        viewModelScope.launch {
            repository.updateLanguage(currentUserId, langCode)
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Erro ao salvar idioma." }
        }
    }

    fun completeOnboarding(
        workerName: String,
        currency: CurrencyOption,
        initialJobName: String?,
        initialHourlyRate: Double,
        initialBreakMinutes: Long,
        languageCode: String = _language.value
    ) {
        viewModelScope.launch {
            val result = repository.completeWorkerOnboarding(
                userId = currentUserId,
                workerName = workerName,
                currency = currency,
                initialJobName = initialJobName,
                initialHourlyRate = initialHourlyRate,
                initialBreakMinutes = initialBreakMinutes,
                language = languageCode
            )
            result.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Erro ao salvar configuração inicial."
            }
        }
    }

    fun updateWorkerName(name: String) {
        viewModelScope.launch {
            repository.updateWorkerName(currentUserId, name)
                .onSuccess { _actionMessage.value = "Nome na escala atualizado." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Erro ao atualizar nome." }
        }
    }

    fun updateCurrency(currency: CurrencyOption) {
        viewModelScope.launch {
            repository.updateCurrency(currentUserId, currency)
                .onSuccess { _actionMessage.value = "Moeda alterada para ${currency.code} (${currency.symbol})." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Erro ao alterar moeda." }
        }
    }

    fun addOrUpdateJob(
        existingJobId: String?,
        name: String,
        hourlyRate: Double,
        defaultBreakMinutes: Long,
        unpaidBreak: Boolean,
        colorHex: Long = JOB_COLOR_PALETTE.first(),
        dayRates: Map<String, Double> = emptyMap()
    ) {
        viewModelScope.launch {
            if (existingJobId == null) {
                repository.addJob(
                    userId = currentUserId,
                    name = name,
                    hourlyRate = hourlyRate,
                    defaultBreakMinutes = defaultBreakMinutes,
                    unpaidBreak = unpaidBreak,
                    colorHex = colorHex,
                    dayRates = dayRates
                ).onSuccess { newId ->
                    repository.updateDefaultJob(currentUserId, newId)
                    _actionMessage.value = "Local \"$name\" adicionado."
                }.onFailure {
                    _actionMessage.value = it.localizedMessage ?: "Erro ao adicionar local."
                }
            } else {
                repository.updateJob(
                    userId = currentUserId,
                    jobId = existingJobId,
                    name = name,
                    hourlyRate = hourlyRate,
                    defaultBreakMinutes = defaultBreakMinutes,
                    unpaidBreak = unpaidBreak,
                    colorHex = colorHex,
                    dayRates = dayRates
                ).onSuccess {
                    _actionMessage.value = "Local \"$name\" atualizado."
                }.onFailure {
                    _actionMessage.value = it.localizedMessage ?: "Erro ao atualizar local."
                }
            }
        }
    }

    fun deleteJob(jobId: String) {
        viewModelScope.launch {
            repository.deleteJob(currentUserId, jobId)
                .onSuccess {
                    if (_selectedJobFilterId.value == jobId) {
                        _selectedJobFilterId.value = null
                    }
                    _actionMessage.value = "Local removido."
                }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Erro ao remover local." }
        }
    }

    fun clockIn(job: Job) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            repository.updateClockState(
                userId = currentUserId,
                activeClockJobId = job.id,
                activeClockStartMillis = now,
                activeClockBreakMinutes = 0L,
                activeBreakStartMillis = 0L
            ).onFailure {
                _actionMessage.value = it.localizedMessage ?: "Erro ao iniciar ponto."
            }
        }
    }

    fun toggleBreak(profile: UserProfile) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            if (!profile.isClockedIn) return@launch
            if (profile.isOnBreak) {
                val addedMinutes = ((now - profile.activeBreakStartMillis).coerceAtLeast(0L) / 60_000L)
                    .coerceAtLeast(1L)
                repository.updateClockState(
                    userId = currentUserId,
                    activeClockJobId = profile.activeClockJobId,
                    activeClockStartMillis = profile.activeClockStartMillis,
                    activeClockBreakMinutes = profile.activeClockBreakMinutes + addedMinutes,
                    activeBreakStartMillis = 0L
                ).onFailure {
                    _actionMessage.value = it.localizedMessage ?: "Erro ao encerrar pausa."
                }
            } else {
                repository.updateClockState(
                    userId = currentUserId,
                    activeClockJobId = profile.activeClockJobId,
                    activeClockStartMillis = profile.activeClockStartMillis,
                    activeClockBreakMinutes = profile.activeClockBreakMinutes,
                    activeBreakStartMillis = now
                ).onFailure {
                    _actionMessage.value = it.localizedMessage ?: "Erro ao iniciar pausa."
                }
            }
        }
    }

    fun clockOut(profile: UserProfile, job: Job, tips: Double, notes: String) {
        viewModelScope.launch {
            if (!profile.isClockedIn) return@launch
            val endMillis = System.currentTimeMillis()
            val extraBreak = if (profile.isOnBreak) {
                ((endMillis - profile.activeBreakStartMillis).coerceAtLeast(0L) / 60_000L)
            } else 0L
            val totalBreak = (profile.activeClockBreakMinutes + extraBreak)
                .let { recorded -> if (recorded == 0L) job.defaultBreakMinutes else recorded }

            val dateIso = ShiftTimeUtils.millisToIsoDate(profile.activeClockStartMillis)
            val startTime = ShiftTimeUtils.millisToTime(profile.activeClockStartMillis)
            val endTime = ShiftTimeUtils.millisToTime(endMillis)

            val saveResult = repository.addShift(
                userId = currentUserId,
                job = job,
                dateIso = dateIso,
                startTime = startTime,
                endTime = endTime,
                breakMinutes = totalBreak,
                unpaidBreak = job.unpaidBreak,
                hourlyRate = job.getRateForDate(dateIso),
                tips = tips,
                notes = notes,
                source = ShiftSource.CLOCK
            )
            saveResult.onSuccess {
                repository.updateClockState(
                    userId = currentUserId,
                    activeClockJobId = "",
                    activeClockStartMillis = 0L,
                    activeClockBreakMinutes = 0L,
                    activeBreakStartMillis = 0L
                )
                _actionMessage.value = "Turno finalizado e salvo."
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Erro ao encerrar turno."
            }
        }
    }

    fun saveShift(
        existingShiftId: String?,
        job: Job,
        dateIso: String,
        startTime: String,
        endTime: String,
        breakMinutes: Long,
        unpaidBreak: Boolean,
        hourlyRate: Double,
        tips: Double,
        notes: String
    ) {
        viewModelScope.launch {
            val result = if (existingShiftId == null) {
                repository.addShift(
                    userId = currentUserId,
                    job = job,
                    dateIso = dateIso,
                    startTime = startTime,
                    endTime = endTime,
                    breakMinutes = breakMinutes,
                    unpaidBreak = unpaidBreak,
                    hourlyRate = hourlyRate,
                    tips = tips,
                    notes = notes,
                    source = ShiftSource.MANUAL
                )
            } else {
                repository.updateShift(
                    userId = currentUserId,
                    shiftId = existingShiftId,
                    job = job,
                    dateIso = dateIso,
                    startTime = startTime,
                    endTime = endTime,
                    breakMinutes = breakMinutes,
                    unpaidBreak = unpaidBreak,
                    hourlyRate = hourlyRate,
                    tips = tips,
                    notes = notes
                )
            }
            result.onSuccess {
                _actionMessage.value = if (existingShiftId == null) "Turno adicionado." else "Turno atualizado."
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Erro ao salvar turno."
            }
        }
    }

    fun deleteShift(shiftId: String) {
        viewModelScope.launch {
            repository.deleteShift(currentUserId, shiftId)
                .onSuccess { _actionMessage.value = "Turno removido." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Erro ao remover turno." }
        }
    }

    fun scanRosterImage(
        context: Context,
        imageUri: Uri,
        workerName: String,
        defaultBreakMinutes: Int
    ) {
        viewModelScope.launch {
            _ocrState.value = OcrUiState.Scanning
            try {
                val bitmap = ocrService.decodeScaledBitmap(context, imageUri)
                val result = ocrService.scanRosterBitmap(
                    bitmap = bitmap,
                    workerName = workerName,
                    referenceYearMonth = _selectedMonth.value.toIsoPrefix(),
                    defaultBreakMinutes = defaultBreakMinutes
                )
                _ocrState.value = OcrUiState.Ready(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Roster OCR timed out", e)
                _ocrState.value = OcrUiState.Error(
                    "A leitura da escala demorou mais que o esperado. Tente novamente com uma foto mais nítida."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Roster OCR failed", e)
                _ocrState.value = OcrUiState.Error(
                    e.localizedMessage ?: "Falha ao ler a imagem da escala."
                )
            }
        }
    }

    fun toggleOcrShiftSelection(tempId: String) {
        val current = _ocrState.value as? OcrUiState.Ready ?: return
        val updated = current.result.shifts.map {
            if (it.tempId == tempId) it.copy(selected = !it.selected) else it
        }
        _ocrState.value = OcrUiState.Ready(current.result.copy(shifts = updated))
    }

    fun updateOcrShiftItem(updatedItem: OcrExtractedShift) {
        val current = _ocrState.value as? OcrUiState.Ready ?: return
        val updated = current.result.shifts.map {
            if (it.tempId == updatedItem.tempId) updatedItem else it
        }
        _ocrState.value = OcrUiState.Ready(current.result.copy(shifts = updated))
    }

    fun importConfirmedOcrShifts(job: Job, onDone: () -> Unit) {
        val current = _ocrState.value as? OcrUiState.Ready ?: return
        viewModelScope.launch {
            repository.addShiftsBatch(currentUserId, job, current.result.shifts)
                .onSuccess { count ->
                    _ocrState.value = OcrUiState.Idle
                    _actionMessage.value = if (count > 0) {
                        "$count turnos importados da escala para ${job.name}."
                    } else {
                        "Nenhum turno selecionado."
                    }
                    onDone()
                }
                .onFailure {
                    _actionMessage.value = it.localizedMessage ?: "Erro ao importar turnos."
                }
        }
    }

    fun resetOcrState() {
        _ocrState.value = OcrUiState.Idle
    }

    private companion object {
        const val TAG = "ShiftViewModel"
    }
}
