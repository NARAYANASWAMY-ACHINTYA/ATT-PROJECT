package com.attpro.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AttendanceDao {

    @Query("SELECT * FROM students ORDER BY rollNumber")
    fun observeStudents(): Flow<List<StudentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudent(student: StudentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudents(students: List<StudentEntity>)

    @Query("SELECT * FROM students ORDER BY rollNumber")
    suspend fun getStudentsOnce(): List<StudentEntity>

    @Query("SELECT * FROM students WHERE id = :id")
    suspend fun getStudentById(id: Long): StudentEntity?

    @Query("DELETE FROM students WHERE id = :id")
    suspend fun deleteStudentById(id: Long)

    @Query("SELECT * FROM attendance WHERE dateEpochDay = :epochDay AND timeSlot = :timeSlot")
    fun observeAttendanceForDate(epochDay: Long, timeSlot: String): Flow<List<AttendanceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttendance(record: AttendanceEntity)

    @Query("SELECT * FROM attendance WHERE dateEpochDay BETWEEN :startEpoch AND :endEpoch")
    suspend fun getAttendanceBetween(startEpoch: Long, endEpoch: Long): List<AttendanceEntity>
}

