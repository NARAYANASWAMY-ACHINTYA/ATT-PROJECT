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

class AttendanceRepository(
    private val dao: AttendanceDao
) {

    fun observeStudentAttendance(date: LocalDate): Flow<List<StudentAttendance>> {
        val epochDay = date.toEpochDay()
        return combine(
            dao.observeStudents(),
            dao.observeAttendanceForDate(epochDay)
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

    suspend fun upsertAttendance(studentId: Long, date: LocalDate, status: AttendanceStatus) =
        withContext(Dispatchers.IO) {
            val record = AttendanceEntity(
                studentId = studentId,
                dateEpochDay = date.toEpochDay(),
                status = status
            )
            dao.upsertAttendance(record)
        }

    suspend fun addStudent(name: String, rollNumber: String, accentColor: Long) =
        withContext(Dispatchers.IO) {
            dao.upsertStudent(
                StudentEntity(
                    name = name,
                    rollNumber = rollNumber,
                    accentColor = accentColor
                )
            )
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

    private suspend fun ensureSeedData() = withContext(Dispatchers.IO) {
        if (dao.getStudentsOnce().isNotEmpty()) return@withContext
        val palette = listOf(
            0xFF7F5AF0,
            0xFF2CB67D,
            0xFFF25F4C,
            0xFFFAC748,
            0xFF3D63DD
        ).map { it.toLong() }
        val samples = (1..12).map { index ->
            StudentEntity(
                name = "Student $index",
                rollNumber = "R%03d".format(index),
                accentColor = palette.random(Random(index))
            )
        }
        dao.upsertStudents(samples)
    }
}

