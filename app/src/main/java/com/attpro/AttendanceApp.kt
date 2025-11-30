package com.attpro

import android.app.Application
import com.attpro.data.AttendanceDatabase
import com.attpro.data.AttendanceRepository
import com.attpro.excel.ExcelExporter

class AttendanceApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

class AppContainer(app: Application) {
    private val database = AttendanceDatabase.build(app)
    private val dao = database.attendanceDao()

    val repository = AttendanceRepository(dao)
    val excelExporter = ExcelExporter()
}

