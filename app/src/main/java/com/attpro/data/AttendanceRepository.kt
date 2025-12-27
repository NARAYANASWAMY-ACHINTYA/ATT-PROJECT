package com.attpro.data

import java.time.LocalDate
import java.time.YearMonth
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext

data class StudentAttendance(
    val student: StudentEntity,
    val status: AttendanceStatus?
)

data class MonthlyAttendanceStat(
    val studentName: String,
    val rollNumber: String,
    val presentCount: Int,
    val totalSessions: Int
) {
    val percentage: Float
        get() = if (totalSessions == 0) 0f else (presentCount / totalSessions.toFloat()) * 100f
}

private val DefaultAccentPalette: List<Long> = listOf(
    0xFF7F5AF0,
    0xFF2CB67D,
    0xFFF25F4C,
    0xFFFAC748,
    0xFF3D63DD
).map { it.toLong() }

class AttendanceRepository(
    private val dao: AttendanceDao
) {

    fun observeStudentAttendance(date: LocalDate, timeSlot: String): Flow<List<StudentAttendance>> {
        val epochDay = date.toEpochDay()
        return combine(
            dao.observeStudents(),
            dao.observeAttendanceForDate(epochDay, timeSlot)
        ) { students, attendance ->
            val statusByStudent = attendance.associateBy { it.studentId }
            students.map { student ->
                StudentAttendance(
                    student = student,
                    status = statusByStudent[student.id]?.status
                )
            }
        }
            .onStart { ensureSeedData() }
            .flowOn(Dispatchers.IO)
    }

    suspend fun upsertAttendance(studentId: Long, date: LocalDate, timeSlot: String, status: AttendanceStatus) =
        withContext(Dispatchers.IO) {
            val record = AttendanceEntity(
                studentId = studentId,
                dateEpochDay = date.toEpochDay(),
                timeSlot = timeSlot,
                status = status
            )
            dao.upsertAttendance(record)
        }

    suspend fun addStudent(
        name: String,
        rollNumber: String,
        className: String,
        batch: String,
        subject: String,
        teacherName: String
    ): Long = withContext(Dispatchers.IO) {
        dao.upsertStudent(
            StudentEntity(
                name = name,
                rollNumber = rollNumber,
                accentColor = DefaultAccentPalette.random(),
                className = className,
                batch = batch,
                subject = subject,
                teacherName = teacherName
            )
        )
    }

    suspend fun updateStudent(
        id: Long,
        name: String,
        rollNumber: String,
        className: String,
        batch: String,
        subject: String,
        teacherName: String
    ) = withContext(Dispatchers.IO) {
        val existing = dao.getStudentById(id) ?: return@withContext
        dao.upsertStudent(
            existing.copy(
                name = name,
                rollNumber = rollNumber,
                className = className,
                batch = batch,
                subject = subject,
                teacherName = teacherName
            )
        )
    }

    suspend fun deleteStudent(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteStudentById(id)
    }

    suspend fun monthlyStats(yearMonth: YearMonth): List<MonthlyAttendanceStat> =
        withContext(Dispatchers.IO) {
            val start = yearMonth.atDay(1).toEpochDay()
            val end = yearMonth.atEndOfMonth().toEpochDay()
            val attendance = dao.getAttendanceBetween(start, end)
            val sessionDays = attendance.map { it.dateEpochDay }.toSet()
            val totalSessions = sessionDays.size
            val attendanceByStudent = attendance.groupBy { it.studentId }
            val students = dao.getStudentsOnce()
            students.map { student ->
                val records = attendanceByStudent[student.id].orEmpty()
                MonthlyAttendanceStat(
                    studentName = student.name,
                    rollNumber = student.rollNumber,
                    presentCount = records.count { it.status == AttendanceStatus.PRESENT },
                    totalSessions = totalSessions
                )
            }
        }

    suspend fun statsBetween(
        startDate: LocalDate,
        endDate: LocalDate,
        className: String?,
        timeSlot: String?
    ): List<MonthlyAttendanceStat> = withContext(Dispatchers.IO) {
        val start = startDate.toEpochDay()
        val end = endDate.toEpochDay()
        val allAttendance = dao.getAttendanceBetween(start, end)
        val filteredAttendance = if (timeSlot != null) {
            allAttendance.filter { it.timeSlot == timeSlot }
        } else {
            allAttendance
        }
        if (filteredAttendance.isEmpty()) return@withContext emptyList()

        val sessionDays = filteredAttendance.map { it.dateEpochDay }.toSet()
        val totalSessions = sessionDays.size
        val attendanceByStudent = filteredAttendance.groupBy { it.studentId }
        val allStudents = dao.getStudentsOnce()
        val students = if (className != null) {
            allStudents.filter { it.className == className }
        } else {
            allStudents
        }
        students.map { student ->
            val records = attendanceByStudent[student.id].orEmpty()
            MonthlyAttendanceStat(
                studentName = student.name,
                rollNumber = student.rollNumber,
                presentCount = records.count { it.status == AttendanceStatus.PRESENT },
                totalSessions = totalSessions
            )
        }
    }

    suspend fun fullHistoryForClass(
        className: String?,
        timeSlot: String?
    ): List<MonthlyAttendanceStat> {
        val start = LocalDate.of(2000, 1, 1)
        val end = LocalDate.now()
        return statsBetween(start, end, className, timeSlot)
    }

    private suspend fun ensureSeedData() = withContext(Dispatchers.IO) {
        if (dao.getStudentsOnce().isNotEmpty()) return@withContext
        val samples = (1..12).map { index ->
            StudentEntity(
                name = "Student $index",
                rollNumber = "R%03d".format(index),
                accentColor = DefaultAccentPalette.random(Random(index)),
                className = "Class A",
                batch = "Batch 1",
                subject = "Subject ${(index % 3) + 1}",
                teacherName = "Teacher ${(index % 4) + 1}"
            )
        }
        dao.upsertStudents(samples)
    }
}

