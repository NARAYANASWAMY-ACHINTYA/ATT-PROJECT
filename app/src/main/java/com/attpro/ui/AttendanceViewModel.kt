package com.attpro.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.attpro.data.AttendanceRepository
import com.attpro.data.AttendanceStatus
import com.attpro.excel.ExcelExporter
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StudentRowState(
    val id: Long,
    val name: String,
    val rollNumber: String,
    val status: AttendanceStatus?,
    val accentColor: Long
)

data class MonthlySnapshot(
    val presentToday: Int,
    val absentToday: Int,
    val excusedToday: Int
) {
    val total: Int get() = presentToday + absentToday + excusedToday
    val fillRate: Float
        get() = if (total == 0) 0f else presentToday / total.toFloat()
}

data class UiMessage(val text: String, val isError: Boolean = false)

data class AttendanceUiState(
    val selectedDate: LocalDate = LocalDate.now(),
    val students: List<StudentRowState> = emptyList(),
    val isLoading: Boolean = true,
    val message: UiMessage? = null,
    val monthlySnapshot: MonthlySnapshot? = null
)

class AttendanceViewModel(
    private val repository: AttendanceRepository,
    private val exporter: ExcelExporter
) : ViewModel() {

    private val _state = MutableStateFlow(AttendanceUiState())
    val state: StateFlow<AttendanceUiState> = _state.asStateFlow()

    private var streamJob: Job? = null

    init {
        observeDate(LocalDate.now())
    }

    fun setDate(date: LocalDate) {
        if (date == _state.value.selectedDate) return
        _state.update { it.copy(selectedDate = date, isLoading = true) }
        observeDate(date)
    }

    private fun observeDate(date: LocalDate) {
        streamJob?.cancel()
        streamJob = viewModelScope.launch {
            repository.observeStudentAttendance(date).collect { rows ->
                val uiRows = rows.map {
                    StudentRowState(
                        id = it.student.id,
                        name = it.student.name,
                        rollNumber = it.student.rollNumber,
                        status = it.status,
                        accentColor = it.student.accentColor
                    )
                }
                val snapshot = MonthlySnapshot(
                    presentToday = uiRows.count { it.status == AttendanceStatus.PRESENT },
                    absentToday = uiRows.count { it.status == AttendanceStatus.ABSENT },
                    excusedToday = uiRows.count { it.status == AttendanceStatus.EXCUSED }
                )
                _state.update { current ->
                    current.copy(
                        students = uiRows,
                        isLoading = false,
                        monthlySnapshot = snapshot
                    )
                }
            }
        }
    }

    fun updateStatus(studentId: Long, status: AttendanceStatus) {
        viewModelScope.launch {
            repository.upsertAttendance(studentId, _state.value.selectedDate, status)
        }
    }

    fun toggleStatus(studentId: Long) {
        val current = _state.value.students.firstOrNull { it.id == studentId } ?: return
        val next = when (current.status) {
            AttendanceStatus.PRESENT -> AttendanceStatus.ABSENT
            AttendanceStatus.ABSENT -> AttendanceStatus.EXCUSED
            else -> AttendanceStatus.PRESENT
        }
        updateStatus(studentId, next)
    }

    fun markAll(status: AttendanceStatus) {
        val rows = _state.value.students
        if (rows.isEmpty()) return
        viewModelScope.launch {
            rows.forEach { student ->
                repository.upsertAttendance(student.id, _state.value.selectedDate, status)
            }
            _state.update {
                it.copy(
                    message = UiMessage(
                        text = "Marked everyone as ${
                            status.name.lowercase().replaceFirstChar { ch ->
                                ch.titlecase(Locale.getDefault())
                            }
                        }"
                    )
                )
            }
        }
    }

    fun acknowledgeMessage() {
        _state.update { it.copy(message = null) }
    }

    fun exportMonth(context: Context) {
        viewModelScope.launch {
            try {
                val yearMonth = YearMonth.of(_state.value.selectedDate.year, _state.value.selectedDate.month)
                val stats = repository.monthlyStats(yearMonth)
                val file = exporter.exportMonthlyReport(context, stats, yearMonth)
                _state.update {
                    it.copy(message = UiMessage("Saved report to ${file.name}"))
                }
            } catch (t: Throwable) {
                _state.update {
                    it.copy(message = UiMessage("Unable to create report: ${t.message}", true))
                }
            }
        }
    }
}

