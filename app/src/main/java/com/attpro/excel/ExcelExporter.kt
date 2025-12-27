package com.attpro.excel

import android.content.Context
import android.os.Environment
import com.attpro.data.MonthlyAttendanceStat
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.poi.ss.usermodel.BorderStyle
import org.apache.poi.ss.usermodel.FillPatternType
import org.apache.poi.ss.usermodel.HorizontalAlignment
import org.apache.poi.ss.usermodel.IndexedColors
import org.apache.poi.xssf.usermodel.XSSFWorkbook

class ExcelExporter {

    suspend fun exportMonthlyReport(
        context: Context,
        stats: List<MonthlyAttendanceStat>,
        yearMonth: YearMonth
    ): File = withContext(Dispatchers.IO) {
        if (stats.isEmpty()) {
            throw IllegalStateException("No attendance recorded for ${yearMonth.month}")
        }
        val workbook = XSSFWorkbook()
        val sheet = workbook.createSheet("${yearMonth.monthValue}-${yearMonth.year}")
        sheet.setColumnWidth(0, 18 * 256)
        sheet.setColumnWidth(1, 10 * 256)
        sheet.setColumnWidth(2, 12 * 256)
        sheet.setColumnWidth(3, 12 * 256)
        sheet.setColumnWidth(4, 14 * 256)

        val headerStyle = workbook.createCellStyle().apply {
            fillForegroundColor = IndexedColors.DARK_BLUE.index
            fillPattern = FillPatternType.SOLID_FOREGROUND
            alignment = HorizontalAlignment.CENTER
            setFont(workbook.createFont().apply {
                color = IndexedColors.WHITE.index
                bold = true
            })
            borderBottom = BorderStyle.THIN
            borderTop = BorderStyle.THIN
            borderLeft = BorderStyle.THIN
            borderRight = BorderStyle.THIN
        }

        val bodyStyle = workbook.createCellStyle().apply {
            borderBottom = BorderStyle.HAIR
            borderTop = BorderStyle.HAIR
            borderLeft = BorderStyle.HAIR
            borderRight = BorderStyle.HAIR
        }

        val percentageStyle = workbook.createCellStyle().apply {
            cloneStyleFrom(bodyStyle)
            dataFormat = workbook.createDataFormat().getFormat("0.0%")
        }

        val headerRow = sheet.createRow(0)
        listOf("Student", "Roll", "Present", "Sessions", "Attendance").forEachIndexed { index, text ->
            headerRow.createCell(index).apply {
                setCellValue(text)
                cellStyle = headerStyle
            }
        }

        stats.forEachIndexed { idx, stat ->
            val row = sheet.createRow(idx + 1)
            row.createCell(0).apply {
                setCellValue(stat.studentName)
                cellStyle = bodyStyle
            }
            row.createCell(1).apply {
                setCellValue(stat.rollNumber)
                cellStyle = bodyStyle
            }
            row.createCell(2).apply {
                setCellValue(stat.presentCount.toDouble())
                cellStyle = bodyStyle
            }
            row.createCell(3).apply {
                setCellValue(stat.totalSessions.toDouble())
                cellStyle = bodyStyle
            }
            row.createCell(4).apply {
                val ratio = if (stat.totalSessions == 0) 0.0 else stat.presentCount.toDouble() / stat.totalSessions
                setCellValue(ratio)
                cellStyle = percentageStyle
            }
        }

        val rootDir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
            ?: context.filesDir
        val reportsDir = File(rootDir, "AttendanceReports").apply { mkdirs() }
        val file = File(reportsDir, "attendance_${yearMonth.year}_${yearMonth.monthValue}.xlsx")
        FileOutputStream(file).use { workbook.write(it) }
        workbook.close()
        file
    }

    suspend fun exportRangeReport(
        context: Context,
        stats: List<MonthlyAttendanceStat>,
        startDate: LocalDate,
        endDate: LocalDate,
        className: String?,
        timeSlot: String
    ): File = withContext(Dispatchers.IO) {
        if (stats.isEmpty()) {
            throw IllegalStateException("No attendance recorded for selected range")
        }
        val workbook = XSSFWorkbook()
        val sheet = workbook.createSheet(
            "${startDate.monthValue}-${startDate.dayOfMonth}_to_${endDate.monthValue}-${endDate.dayOfMonth}"
        )
        sheet.setColumnWidth(0, 18 * 256)
        sheet.setColumnWidth(1, 10 * 256)
        sheet.setColumnWidth(2, 12 * 256)
        sheet.setColumnWidth(3, 12 * 256)
        sheet.setColumnWidth(4, 14 * 256)

        val headerStyle = workbook.createCellStyle().apply {
            fillForegroundColor = IndexedColors.DARK_BLUE.index
            fillPattern = FillPatternType.SOLID_FOREGROUND
            alignment = HorizontalAlignment.CENTER
            setFont(workbook.createFont().apply {
                color = IndexedColors.WHITE.index
                bold = true
            })
            borderBottom = BorderStyle.THIN
            borderTop = BorderStyle.THIN
            borderLeft = BorderStyle.THIN
            borderRight = BorderStyle.THIN
        }

        val bodyStyle = workbook.createCellStyle().apply {
            borderBottom = BorderStyle.HAIR
            borderTop = BorderStyle.HAIR
            borderLeft = BorderStyle.HAIR
            borderRight = BorderStyle.HAIR
        }

        val percentageStyle = workbook.createCellStyle().apply {
            cloneStyleFrom(bodyStyle)
            dataFormat = workbook.createDataFormat().getFormat("0.0%")
        }

        val headerRow = sheet.createRow(0)
        val titleParts = buildList {
            add("From $startDate to $endDate")
            className?.let { add("Class: $it") }
            add("Slot: $timeSlot")
        }
        headerRow.createCell(0).apply {
            setCellValue(titleParts.joinToString(" | "))
        }
        sheet.addMergedRegion(org.apache.poi.ss.util.CellRangeAddress(0, 0, 0, 4))

        val secondRow = sheet.createRow(1)
        listOf("Student", "Roll", "Present", "Sessions", "Attendance").forEachIndexed { index, text ->
            secondRow.createCell(index).apply {
                setCellValue(text)
                cellStyle = headerStyle
            }
        }

        stats.forEachIndexed { idx, stat ->
            val row = sheet.createRow(idx + 2)
            row.createCell(0).apply {
                setCellValue(stat.studentName)
                cellStyle = bodyStyle
            }
            row.createCell(1).apply {
                setCellValue(stat.rollNumber)
                cellStyle = bodyStyle
            }
            row.createCell(2).apply {
                setCellValue(stat.presentCount.toDouble())
                cellStyle = bodyStyle
            }
            row.createCell(3).apply {
                setCellValue(stat.totalSessions.toDouble())
                cellStyle = bodyStyle
            }
            row.createCell(4).apply {
                val ratio = if (stat.totalSessions == 0) 0.0 else stat.presentCount.toDouble() / stat.totalSessions
                setCellValue(ratio)
                cellStyle = percentageStyle
            }
        }

        val rootDir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
            ?: context.filesDir
        val reportsDir = File(rootDir, "AttendanceReports").apply { mkdirs() }
        val safeSlot = timeSlot.replace(":", "").replace("-", "_")
        val file = File(
            reportsDir,
            "attendance_${startDate}_${endDate}_${safeSlot}.xlsx"
        )
        FileOutputStream(file).use { workbook.write(it) }
        workbook.close()
        file
    }
}

