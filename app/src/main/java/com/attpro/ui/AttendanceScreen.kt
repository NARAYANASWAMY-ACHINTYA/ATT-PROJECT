package com.attpro.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.attpro.data.AttendanceStatus
import com.attpro.data.MonthlyAttendanceStat
import com.attpro.ui.theme.Coral
import com.attpro.ui.theme.Malibu
import com.attpro.ui.theme.Mint
import com.attpro.ui.theme.Sunflower
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

enum class HomeSection {
    ATTENDANCE,
    HISTORY
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceRoute(
    viewModel: AttendanceViewModel
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val zoneId = remember { ZoneId.systemDefault() }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var editingStudent by remember { mutableStateOf<StudentRowState?>(null) }
    var creatingStudent by remember { mutableStateOf(false) }
    var showExportRange by rememberSaveable { mutableStateOf(false) }
    var currentSection by rememberSaveable { mutableStateOf(HomeSection.ATTENDANCE) }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(
            message = message.text,
            withDismissAction = true,
            duration = if (message.isError) SnackbarDuration.Long else SnackbarDuration.Short
        )
        viewModel.acknowledgeMessage()
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.selectedDate.startOfDayMillis(zoneId)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis
                            ?.let { millis ->
                                val newDate = Instant.ofEpochMilli(millis).atZone(zoneId).toLocalDate()
                                viewModel.setDate(newDate)
                            }
                        showDatePicker = false
                    }
                ) {
                    Text("Set date")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(
                state = pickerState,
                showModeToggle = false
            )
        }
    }

    LaunchedEffect(currentSection, state.selectedClass, state.startTime, state.endTime) {
        if (currentSection == HomeSection.HISTORY) {
            viewModel.loadHistory()
        }
    }

    AttendanceScreen(
        state = state,
        snackbarHostState = snackbarHostState,
        section = currentSection,
        onSectionChange = { currentSection = it },
        onDateClick = { showDatePicker = true },
        onStatusChange = { id, status -> viewModel.updateStatus(id, status) },
        onToggleStatus = viewModel::toggleStatus,
        onExport = { showExportRange = true },
        onEditStudent = { editingStudent = it },
        onAddStudent = { creatingStudent = true },
        onClassSelected = { viewModel.setClass(it) },
        onStartTimeSelected = { viewModel.setStartTime(it) },
        onEndTimeSelected = { viewModel.setEndTime(it) },
        onMarkHoliday = { viewModel.markHoliday() }
    )

    editingStudent?.let { student ->
        StudentEditorDialog(
            initial = student,
            onDismiss = { editingStudent = null },
            onDelete = {
                viewModel.deleteStudent(student.id)
                editingStudent = null
            }
        ) { name, roll, className, batch, subject, teacher ->
            viewModel.updateStudent(
                id = student.id,
                name = name,
                rollNumber = roll,
                className = className,
                batch = batch,
                subject = subject,
                teacherName = teacher
            )
            editingStudent = null
        }
    }

    if (creatingStudent) {
        StudentEditorDialog(
            initial = null,
            onDismiss = { creatingStudent = false }
        ) { name, roll, className, batch, subject, teacher ->
            viewModel.createStudent(
                name = name,
                rollNumber = roll,
                className = className,
                batch = batch,
                subject = subject,
                teacherName = teacher
            )
            creatingStudent = false
        }
    }

    if (showExportRange) {
        ExportRangeDialog(
            initialStart = state.selectedDate,
            initialEnd = state.selectedDate,
            onDismiss = { showExportRange = false }
        ) { start, end ->
            viewModel.exportRange(context, start, end)
            showExportRange = false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceScreen(
    state: AttendanceUiState,
    snackbarHostState: SnackbarHostState,
    section: HomeSection,
    onSectionChange: (HomeSection) -> Unit,
    onDateClick: () -> Unit,
    onStatusChange: (Long, AttendanceStatus) -> Unit,
    onToggleStatus: (Long) -> Unit,
    onExport: () -> Unit,
    onEditStudent: (StudentRowState) -> Unit,
    onAddStudent: () -> Unit,
    onClassSelected: (String?) -> Unit,
    onStartTimeSelected: (String) -> Unit,
    onEndTimeSelected: (String) -> Unit,
    onMarkHoliday: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "AttPro",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Daily presence dashboard",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onAddStudent) {
                        Icon(
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = "Add student"
                        )
                    }
                    IconButton(onClick = onExport) {
                        Icon(
                            imageVector = Icons.Rounded.CloudDownload,
                            contentDescription = "Export month"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                NavigationBarItem(
                    selected = section == HomeSection.ATTENDANCE,
                    onClick = { onSectionChange(HomeSection.ATTENDANCE) },
                    icon = { Icon(Icons.Rounded.CheckCircle, contentDescription = null) },
                    label = { Text("Attendance") }
                )
                NavigationBarItem(
                    selected = section == HomeSection.HISTORY,
                    onClick = { onSectionChange(HomeSection.HISTORY) },
                    icon = { Icon(Icons.Rounded.List, contentDescription = null) },
                    label = { Text("History") }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.background,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.06f)
                        )
                    )
                )
                .padding(innerPadding)
        ) {
            when (section) {
                HomeSection.ATTENDANCE -> {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(
                            horizontal = 24.dp,
                            vertical = 16.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        item {
                            AttendanceHeroCard(
                                date = state.selectedDate,
                                snapshot = state.monthlySnapshot,
                                onDateClick = onDateClick,
                                selectedClass = state.selectedClass,
                                startTime = state.startTime,
                                endTime = state.endTime
                            )
                        }
                        item {
                            ClassAndTimeSelector(
                                selectedClass = state.selectedClass,
                                availableClasses = state.availableClasses,
                                startTime = state.startTime,
                                endTime = state.endTime,
                                onClassSelected = onClassSelected,
                                onStartTimeSelected = onStartTimeSelected,
                                onEndTimeSelected = onEndTimeSelected,
                                onMarkHoliday = onMarkHoliday
                            )
                        }
                        if (!state.isLoading && state.students.isEmpty()) {
                            item {
                                EmptyStateCard()
                            }
                        } else {
                            items(
                                items = state.students,
                                key = { it.id }
                            ) { student ->
                                StudentCard(
                                    student = student,
                                    onToggle = { onToggleStatus(student.id) },
                                    onStatusChange = { status -> onStatusChange(student.id, status) },
                                    onEdit = { onEditStudent(student) }
                                )
                            }
                        }
                        item { Spacer(modifier = Modifier.height(96.dp)) }
                    }
                    if (state.isLoading && state.students.isEmpty()) {
                        CircularBackdropProgress()
                    }
                }
                HomeSection.HISTORY -> {
                    ClassHistorySection(
                        history = state.history,
                        isLoading = state.isHistoryLoading
                    )
                }
            }
        }
    }
}

@Composable
private fun AttendanceHeroCard(
    date: LocalDate,
    snapshot: MonthlySnapshot?,
    onDateClick: () -> Unit,
    selectedClass: String?,
    startTime: String,
    endTime: String
) {
    val formatter = remember { DateTimeFormatter.ofPattern("EEEE, d MMM") }
    val presencePercent by animateFloatAsState(
        targetValue = snapshot?.fillRate ?: 0f,
        label = "fillRate"
    )
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
        ),
        elevation = CardDefaults.cardElevation(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
                        )
                    )
                )
                .padding(24.dp)
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.08f),
                    radius = size.minDimension * 0.6f,
                    center = center.copy(x = center.x * 0.2f)
                )
            }
            Column {
                AssistChip(
                    onClick = onDateClick,
                    label = { Text(formatter.format(date)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Event,
                            contentDescription = null
                        )
                    },
                    colors = androidx.compose.material3.AssistChipDefaults.assistChipColors(
                        containerColor = Color.White.copy(alpha = 0.15f),
                        labelColor = Color.White
                    ),
                    border = null
                )
                Spacer(modifier = Modifier.height(16.dp))
                if (selectedClass != null) {
                    Text(
                        text = selectedClass,
                        style = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
                Text(
                    text = "From $startTime to $endTime",
                    style = MaterialTheme.typography.bodySmall.copy(color = Color.White.copy(alpha = 0.9f))
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Today's attendance",
                    style = MaterialTheme.typography.bodyLarge.copy(color = Color.White.copy(alpha = 0.82f))
                )
                Text(
                    text = NumberFormat.getPercentInstance().format(presencePercent.toDouble()),
                    style = MaterialTheme.typography.displayMedium.copy(color = Color.White)
                )
                Spacer(modifier = Modifier.height(20.dp))
                LinearProgressIndicator(
                    progress = { presencePercent },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(16.dp)),
                    trackColor = Color.White.copy(alpha = 0.2f),
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(24.dp))
                SnapshotRow(snapshot = snapshot)
            }
        }
    }
}

@Composable
private fun SnapshotRow(snapshot: MonthlySnapshot?) {
    val present = snapshot?.presentToday ?: 0
    val absent = snapshot?.absentToday ?: 0
    val excused = snapshot?.excusedToday ?: 0
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        SnapshotItem(
            label = "Present",
            value = present,
            color = Mint,
            icon = Icons.Rounded.CheckCircle
        )
        SnapshotItem(
            label = "Absent",
            value = absent,
            color = Coral,
            icon = Icons.Rounded.Refresh
        )
        SnapshotItem(
            label = "Excused",
            value = excused,
            color = Sunflower,
            icon = Icons.Rounded.Flag
        )
    }
}

@Composable
private fun SnapshotItem(
    label: String,
    value: Int,
    color: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = color)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.titleLarge.copy(color = Color.White)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(color = Color.White.copy(alpha = 0.8f))
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudentCard(
    student: StudentRowState,
    onToggle: () -> Unit,
    onStatusChange: (AttendanceStatus) -> Unit,
    onEdit: () -> Unit
) {
    val accent = Color(student.accentColor)
    val gradient = Brush.linearGradient(
        colors = listOf(
            accent.copy(alpha = 0.25f),
            accent.copy(alpha = 0.05f)
        )
    )
    Card(
        modifier = Modifier
            .fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.2f)),
        onClick = onToggle
    ) {
        Box(
            modifier = Modifier
                .background(gradient)
                .padding(20.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = student.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = student.rollNumber,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                        val meta = listOf(
                            student.className.takeIf { it.isNotBlank() },
                            student.batch.takeIf { it.isNotBlank() },
                            student.subject.takeIf { it.isNotBlank() },
                            student.teacherName.takeIf { it.isNotBlank() }
                        ).filterNotNull()
                        if (meta.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = meta.joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusBadge(status = student.status)
                        IconButton(onClick = onEdit) {
                            Icon(
                                imageVector = Icons.Rounded.List,
                                contentDescription = "Edit student"
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                AttendanceStatusSelector(
                    selected = student.status,
                    onStatusChange = onStatusChange
                )
            }
        }
    }
}

@Composable
private fun StatusBadge(status: AttendanceStatus?) {
    val (label, color) = when (status) {
        AttendanceStatus.PRESENT -> "Present" to Mint
        AttendanceStatus.ABSENT -> "Absent" to Coral
        AttendanceStatus.EXCUSED -> "Excused" to Sunflower
        null -> "Pending" to Malibu
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.15f))
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = color,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
private fun AttendanceStatusSelector(
    selected: AttendanceStatus?,
    onStatusChange: (AttendanceStatus) -> Unit
) {
    val statuses = listOf(
        AttendanceStatus.PRESENT,
        AttendanceStatus.ABSENT,
        AttendanceStatus.EXCUSED
    )
    Row(modifier = Modifier.fillMaxWidth()) {
        SegmentedButtonRow(statuses = statuses, selected = selected, onStatusChange = onStatusChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SegmentedButtonRow(
    statuses: List<AttendanceStatus>,
    selected: AttendanceStatus?,
    onStatusChange: (AttendanceStatus) -> Unit
) {
    androidx.compose.material3.SingleChoiceSegmentedButtonRow {
        statuses.forEachIndexed { index, status ->
            val selectedState = selected == status
            SegmentedButton(
                selected = selectedState,
                onClick = { onStatusChange(status) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = statuses.size),
                label = {
                    Text(
                        text = status.name.lowercase().replaceFirstChar { it.uppercase() },
                        color = if (selectedState) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    )
                },
                icon = {
                    Icon(
                        imageVector = when (status) {
                            AttendanceStatus.PRESENT -> Icons.Rounded.CheckCircle
                            AttendanceStatus.ABSENT -> Icons.Rounded.List
                            AttendanceStatus.EXCUSED -> Icons.Rounded.Flag
                        },
                        contentDescription = null
                    )
                },
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = statusColor(status),
                    activeContentColor = Color.White
                )
            )
        }
    }
}

@Composable
private fun statusColor(status: AttendanceStatus): Color = when (status) {
    AttendanceStatus.PRESENT -> Mint
    AttendanceStatus.ABSENT -> Coral
    AttendanceStatus.EXCUSED -> Sunflower
}

@Composable
private fun EmptyStateCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        ),
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(
            modifier = Modifier.padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Rounded.Groups,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Add students to begin",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Any student you add appears here instantly. Use the overflow menu to seed data.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

@Composable
private fun CircularBackdropProgress() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.6f)),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.material3.CircularProgressIndicator()
    }
}

private fun LocalDate.startOfDayMillis(zoneId: ZoneId): Long =
    this.atStartOfDay(zoneId).toInstant().toEpochMilli()

@Composable
private fun ClassAndTimeSelector(
    selectedClass: String?,
    availableClasses: List<String>,
    startTime: String,
    endTime: String,
    onClassSelected: (String?) -> Unit,
    onStartTimeSelected: (String) -> Unit,
    onEndTimeSelected: (String) -> Unit,
    onMarkHoliday: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Class & time",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (availableClasses.isNotEmpty()) {
            Text(
                text = "Class",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    AssistChip(
                        onClick = { onClassSelected(null) },
                        label = { Text("All") },
                        colors = androidx.compose.material3.AssistChipDefaults.assistChipColors(
                            containerColor = if (selectedClass == null) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else Color.Transparent,
                            labelColor = MaterialTheme.colorScheme.onSurface
                        )
                    )
                }
                items(availableClasses) { clazz ->
                    val isSelected = clazz == selectedClass
                    AssistChip(
                        onClick = { onClassSelected(clazz) },
                        label = { Text(clazz) },
                        colors = androidx.compose.material3.AssistChipDefaults.assistChipColors(
                            containerColor = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else Color.Transparent,
                            labelColor = MaterialTheme.colorScheme.onSurface
                        )
                    )
                }
            }
        }
        Text(
            text = "Start time",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(AttendanceViewModel.DEFAULT_TIMES) { time ->
                val isSelected = time == startTime
                AssistChip(
                    onClick = { onStartTimeSelected(time) },
                    label = { Text(time) },
                    colors = androidx.compose.material3.AssistChipDefaults.assistChipColors(
                        containerColor = if (isSelected) MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f) else Color.Transparent,
                        labelColor = MaterialTheme.colorScheme.onSurface
                    )
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "End time",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(AttendanceViewModel.DEFAULT_TIMES) { time ->
                val isSelected = time == endTime
                AssistChip(
                    onClick = { onEndTimeSelected(time) },
                    label = { Text(time) },
                    colors = androidx.compose.material3.AssistChipDefaults.assistChipColors(
                        containerColor = if (isSelected) MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f) else Color.Transparent,
                        labelColor = MaterialTheme.colorScheme.onSurface
                    )
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        AssistChip(
            onClick = onMarkHoliday,
            label = { Text("Mark as holiday") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Flag,
                    contentDescription = null
                )
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExportRangeDialog(
    initialStart: LocalDate,
    initialEnd: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate, LocalDate) -> Unit
) {
    val zoneId = remember { ZoneId.systemDefault() }
    val startState = rememberDatePickerState(
        initialSelectedDateMillis = initialStart.startOfDayMillis(zoneId)
    )
    val endState = rememberDatePickerState(
        initialSelectedDateMillis = initialEnd.startOfDayMillis(zoneId)
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Export attendance") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Choose start and end date",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Start date",
                    style = MaterialTheme.typography.labelMedium
                )
                DatePicker(
                    state = startState,
                    showModeToggle = false
                )
                Text(
                    text = "End date",
                    style = MaterialTheme.typography.labelMedium
                )
                DatePicker(
                    state = endState,
                    showModeToggle = false
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val startMillis = startState.selectedDateMillis
                    val endMillis = endState.selectedDateMillis
                    if (startMillis != null && endMillis != null) {
                        val start = Instant.ofEpochMilli(startMillis).atZone(zoneId).toLocalDate()
                        val end = Instant.ofEpochMilli(endMillis).atZone(zoneId).toLocalDate()
                        if (!start.isAfter(end)) {
                            onConfirm(start, end)
                        }
                    }
                }
            ) {
                Text("Export")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun ClassHistorySection(
    history: List<MonthlyAttendanceStat>,
    isLoading: Boolean
) {
    when {
        isLoading -> {
            CircularBackdropProgress()
        }
        history.isEmpty() -> {
            EmptyStateCard()
        }
        else -> {
            Card(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp)
                ) {
                    Text(
                        text = "Class attendance overview",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Student", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(2f))
                        Text("Roll", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                        Text("Present", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                        Text("Sessions", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                        Text("%", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    history.forEach { stat ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stat.studentName,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(2f)
                            )
                            Text(
                                text = stat.rollNumber,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = stat.presentCount.toString(),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = stat.totalSessions.toString(),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "%.1f".format(stat.percentage),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudentEditorDialog(
    initial: StudentRowState?,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onSave: (name: String, roll: String, className: String, batch: String, subject: String, teacher: String) -> Unit
) {
    val title = if (initial == null) "Add student" else "Edit student"
    val initialName = initial?.name.orEmpty()
    val initialRoll = initial?.rollNumber.orEmpty()
    val initialClass = initial?.className.orEmpty()
    val initialBatch = initial?.batch.orEmpty()
    val initialSubject = initial?.subject.orEmpty()
    val initialTeacher = initial?.teacherName.orEmpty()

    var name by remember { mutableStateOf(initialName) }
    var roll by remember { mutableStateOf(initialRoll) }
    var className by remember { mutableStateOf(initialClass) }
    var batch by remember { mutableStateOf(initialBatch) }
    var subject by remember { mutableStateOf(initialSubject) }
    var teacher by remember { mutableStateOf(initialTeacher) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Student name") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = roll,
                    onValueChange = { roll = it },
                    label = { Text("Roll number") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = className,
                    onValueChange = { className = it },
                    label = { Text("Class") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = batch,
                    onValueChange = { batch = it },
                    label = { Text("Batch") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = teacher,
                    onValueChange = { teacher = it },
                    label = { Text("Subject teacher") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isNotBlank() && roll.isNotBlank()) {
                        onSave(name, roll, className, batch, subject, teacher)
                    }
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                onDelete?.let {
                    TextButton(onClick = it) {
                        Text("Delete")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}

