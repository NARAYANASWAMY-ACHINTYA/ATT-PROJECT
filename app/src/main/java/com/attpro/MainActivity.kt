package com.attpro

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.attpro.data.AttendanceRepository
import com.attpro.excel.ExcelExporter
import com.attpro.ui.AttendanceRoute
import com.attpro.ui.AttendanceViewModel
import com.attpro.ui.theme.AttproTheme

class MainActivity : ComponentActivity() {

    private val viewModel: AttendanceViewModel by viewModels {
        val app = application as AttendanceApp
        AttendanceViewModelFactory(app.container.repository, app.container.excelExporter)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent {
            AttproTheme {
                AttendanceRoute(viewModel)
            }
        }
    }
}

class AttendanceViewModelFactory(
    private val repository: AttendanceRepository,
    private val excelExporter: ExcelExporter
) : ViewModelProvider.Factory {

    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AttendanceViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return AttendanceViewModel(repository, excelExporter) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}


