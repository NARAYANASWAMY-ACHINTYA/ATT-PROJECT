package com.attpro.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "students")
data class StudentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val rollNumber: String,
    val accentColor: Long,
    val className: String = "",
    val batch: String = "",
    val subject: String = "",
    val teacherName: String = ""
)

