package com.attpro.data

import androidx.room.TypeConverter

class AttendanceConverters {
    @TypeConverter
    fun toStatus(value: String): AttendanceStatus = AttendanceStatus.valueOf(value)

    @TypeConverter
    fun fromStatus(status: AttendanceStatus): String = status.name
}

