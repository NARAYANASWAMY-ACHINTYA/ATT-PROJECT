package com.attpro.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.attpro.data.AttendanceRepository
import com.attpro.data.AttendanceStatus
import com.attpro.data.MonthlyAttendanceStat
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

private val DEFAULT_TIME_POINTS = listOf(
    "09:30",
    "10:30",
    "11:30",
    "12:30",
    "14:00",
    "15:00",
    "16:00",
    "17:00"
)

data class StudentRowState(
    val id: Long,
    val name: String,
    val rollNumber: String,
    val status: AttendanceStatus?,
    val accentColor: Long,
    val className: String,
    val batch: String,
    val subject: String,
    val teacherName: String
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
    val monthlySnapshot: MonthlySnapshot? = null,
    val selectedClass: String? = null,
    val availableClasses: List<String> = emptyList(),
    val startTime: String = DEFAULT_TIME_POINTS.first(),
    val endTime: String = DEFAULT_TIME_POINTS.getOrElse(1) { DEFAULT_TIME_POINTS.first() },
    val history: List<MonthlyAttendanceStat> = emptyList(),
    val isHistoryLoading: Boolean = false
)

class AttendanceViewModel(
    private val repository: AttendanceRepository,
    private val exporter: ExcelExporter
) : ViewModel() {

    private val _state = MutableStateFlow(AttendanceUiState())
    val state: StateFlow<AttendanceUiState> = _state.asStateFlow()

    private var streamJob: Job? = null

    init {
        val defaultStart = DEFAULT_TIME_POINTS.first()
        val defaultEnd = DEFAULT_TIME_POINTS.getOrElse(1) { DEFAULT_TIME_POINTS.first() }
        observe(LocalDate.now(), defaultStart, defaultEnd)
    }

    fun setDate(date: LocalDate) {
        if (date == _state.value.selectedDate) return
        val current = _state.value
        _state.update { it.copy(selectedDate = date, isLoading = true) }
        observe(date, current.startTime, current.endTime)
    }

    private fun observe(date: LocalDate, startTime: String, endTime: String) {
        val timeSlot = toTimeSlot(startTime, endTime)
        streamJob?.cancel()
        streamJob = viewModelScope.launch {
            repository.observeStudentAttendance(date, timeSlot).collect { rows ->
                val allClasses = rows.mapNotNull { it.student.className.takeIf(String::isNotBlank) }
                    .distinct()
                    .sorted()
                val currentSelectedClass = _state.value.selectedClass
                val effectiveClass = currentSelectedClass ?: allClasses.firstOrNull()
                val filteredRows = if (effectiveClass == null) {
                    rows
                } else {
                    rows.filter { it.student.className == effectiveClass }
                }
                val uiRows = filteredRows.map {
                    StudentRowState(
                        id = it.student.id,
                        name = it.student.name,
                        rollNumber = it.student.rollNumber,
                        status = it.status,
                        accentColor = it.student.accentColor,
                        className = it.student.className,
                        batch = it.student.batch,
                        subject = it.student.subject,
                        teacherName = it.student.teacherName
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
                        monthlySnapshot = snapshot,
                        availableClasses = allClasses,
                        selectedClass = effectiveClass,
                        startTime = startTime,
                        endTime = endTime
                    )
                }
            }
        }
    }

    fun updateStatus(studentId: Long, status: AttendanceStatus) {
        viewModelScope.launch {
            repository.upsertAttendance(
                studentId,
                _state.value.selectedDate,
                toTimeSlot(_state.value.startTime, _state.value.endTime),
                status
            )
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
                repository.upsertAttendance(
                    student.id,
                    _state.value.selectedDate,
                    toTimeSlot(_state.value.startTime, _state.value.endTime),
                    status
                )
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

    fun markHoliday() {
        val rows = _state.value.students
        if (rows.isEmpty()) return
        viewModelScope.launch {
            rows.forEach { student ->
                repository.upsertAttendance(
                    student.id,
                    _state.value.selectedDate,
                    toTimeSlot(_state.value.startTime, _state.value.endTime),
                    AttendanceStatus.EXCUSED
                )
            }
            _state.update {
                it.copy(
                    message = UiMessage("Marked holiday for ${_state.value.selectedDate}")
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

    fun exportRange(context: Context, start: LocalDate, end: LocalDate) {
        viewModelScope.launch {
            try {
                val current = _state.value
                val className = current.selectedClass
                val slot = toTimeSlot(current.startTime, current.endTime)
                val stats = repository.statsBetween(start, end, className, slot)
                val file = exporter.exportRangeReport(context, stats, start, end, className, slot)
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

    fun loadHistory() {
        viewModelScope.launch {
            val current = _state.value
            _state.update { it.copy(isHistoryLoading = true) }
            val className = current.selectedClass
            val slot = toTimeSlot(current.startTime, current.endTime)
            val stats = repository.fullHistoryForClass(className, slot)
            _state.update {
                it.copy(history = stats, isHistoryLoading = false)
            }
        }
    }

    fun createStudent(
        name: String,
        rollNumber: String,
        className: String,
        batch: String,
        subject: String,
        teacherName: String
    ) {
        viewModelScope.launch {
            repository.addStudent(
                name = name,
                rollNumber = rollNumber,
                className = className,
                batch = batch,
                subject = subject,
                teacherName = teacherName
            )
            _state.update {
                it.copy(
                    message = UiMessage("Added student $name")
                )
            }
        }
    }

    fun updateStudent(
        id: Long,
        name: String,
        rollNumber: String,
        className: String,
        batch: String,
        subject: String,
        teacherName: String
    ) {
        viewModelScope.launch {
            repository.updateStudent(
                id = id,
                name = name,
                rollNumber = rollNumber,
                className = className,
                batch = batch,
                subject = subject,
                teacherName = teacherName
            )
            _state.update {
                it.copy(
                    message = UiMessage("Updated student $name")
                )
            }
        }
    }

    fun deleteStudent(id: Long) {
        viewModelScope.launch {
            repository.deleteStudent(id)
            _state.update {
                it.copy(
                    message = UiMessage("Removed student")
                )
            }
        }
    }

    fun setClass(className: String?) {
        val current = _state.value
        _state.update { it.copy(selectedClass = className) }
        observe(current.selectedDate, current.startTime, current.endTime)
    }

    fun setStartTime(time: String) {
        if (time == _state.value.startTime) return
        val current = _state.value
        val adjustedEnd = if (compareTimes(time, current.endTime) < 0) {
            current.endTime
        } else {
            // pick the next time point after start, or keep current if none
            DEFAULT_TIME_POINTS.firstOrNull { compareTimes(it, time) > 0 } ?: current.endTime
        }
        _state.update { it.copy(startTime = time, endTime = adjustedEnd, isLoading = true) }
        observe(current.selectedDate, time, adjustedEnd)
    }

    fun setEndTime(time: String) {
        val current = _state.value
        if (time == current.endTime) return
        if (compareTimes(time, current.startTime) <= 0) return // ignore invalid end
        _state.update { it.copy(endTime = time, isLoading = true) }
        observe(current.selectedDate, current.startTime, time)
    }

    companion object {
        val DEFAULT_TIMES: List<String> = DEFAULT_TIME_POINTS

        private fun toTimeSlot(start: String, end: String): String = "$start-$end"

        private fun compareTimes(a: String, b: String): Int =
            a.replace(":", "").toInt().compareTo(b.replace(":", "").toInt())
    }
}

