package com.attpro.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        StudentEntity::class,
        AttendanceEntity::class
    ],
    version = 3,
    exportSchema = true
)
@TypeConverters(AttendanceConverters::class)
abstract class AttendanceDatabase : RoomDatabase() {

    abstract fun attendanceDao(): AttendanceDao

    companion object {
        fun build(context: Context): AttendanceDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                AttendanceDatabase::class.java,
                "attendance.db"
            ).fallbackToDestructiveMigration()
                .build()
    }
}

