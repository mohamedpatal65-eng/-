package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PrepSubject
import com.example.data.ScheduleSession
import com.example.data.StudyDay
import com.example.ui.theme.SuccessGreen
import com.example.ui.viewmodel.ScheduleGenState
import com.example.ui.viewmodel.StreamUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    scheduleState: StreamUiState<List<ScheduleSession>>,
    scheduleGenState: ScheduleGenState,
    defaultDailyHours: Int,
    onToggleCompleted: (ScheduleSession) -> Unit,
    onAddSession: (StudyDay, String, PrepSubject, String, String, Int) -> Unit,
    onUpdateSession: (String, StudyDay, String, PrepSubject, String, String, Int, Boolean) -> Unit,
    onDeleteSession: (String) -> Unit,
    onGenerateSmartSchedule: (Int, PrepSubject?) -> Unit,
    onRestoreDefaultSchedule: () -> Unit,
    onClearGenError: () -> Unit,
    onExplainTopic: (PrepSubject, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedDay by remember { mutableStateOf<StudyDay?>(null) }
    var editingSession by remember { mutableStateOf<ScheduleSession?>(null) }
    var showEditorSheet by remember { mutableStateOf(false) }
    var showAiDialog by remember { mutableStateOf(false) }

    val sessions = (scheduleState as? StreamUiState.Success)?.data.orEmpty()
    val filteredSessions = if (selectedDay == null) sessions else sessions.filter { it.studyDay() == selectedDay }
    val groupedByDay = filteredSessions.groupBy { it.studyDay() }.toSortedMap(compareBy { it.order })

    val completedCount = sessions.count { it.completed }
    val progress = if (sessions.isNotEmpty()) completedCount.toFloat() / sessions.size.toFloat() else 0f

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
        ) {
            // Top Summary & AI Smart Generator Actions
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = "تقدم المراجعة الأسبوعية",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = "$completedCount من ${sessions.size} حصة مكتملة (${(progress * 100).toInt()}%)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                IconButton(
                                    onClick = onRestoreDefaultSchedule,
                                    enabled = scheduleGenState !is ScheduleGenState.Generating,
                                    modifier = Modifier.testTag("restore_default_schedule_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "استعادة الجدول الافتراضي",
                                    )
                                }
                                FilledTonalButton(
                                    onClick = { showAiDialog = true },
                                    enabled = scheduleGenState !is ScheduleGenState.Generating,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("open_ai_schedule_dialog_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("توليد ذكي")
                                }
                            }
                        }

                        LinearProgressIndicator(
                            progress = { progress },
                            color = SuccessGreen,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape),
                        )

                        AnimatedVisibility(visible = scheduleGenState is ScheduleGenState.Generating) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text(
                                    text = "جاري تصميم جدول مراجعة أسبوعي مخصص لجميع المواد...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                            }
                        }

                        AnimatedVisibility(visible = scheduleGenState is ScheduleGenState.Error) {
                            val err = (scheduleGenState as? ScheduleGenState.Error)?.message.orEmpty()
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = onClearGenError) {
                                        Text("إغلاق")
                                    }
                                }
                            }
                        }
                    }
                }

                // Day filter chips (Saturday to Friday)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item(key = "day_all") {
                        FilterChip(
                            selected = selectedDay == null,
                            onClick = { selectedDay = null },
                            label = { Text("الأسبوع كله") },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("filter_day_all"),
                        )
                    }
                    items(StudyDay.entries, key = { it.code }) { day ->
                        FilterChip(
                            selected = selectedDay == day,
                            onClick = { selectedDay = day },
                            label = { Text(day.arabicName) },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("filter_day_${day.code.lowercase()}"),
                        )
                    }
                }
            }

            // Sessions grouped by day
            when (scheduleState) {
                is StreamUiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }

                is StreamUiState.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    ) {
                        Text(
                            text = scheduleState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }

                is StreamUiState.Success -> {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp, top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (groupedByDay.isEmpty()) {
                            item(key = "empty_schedule") {
                                Surface(
                                    shape = MaterialTheme.shapes.large,
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 24.dp),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = "لا توجد حصص مسجلة لهذا اليوم",
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        Text(
                                            text = "اضغط على زر + لإضافة حصة مراجعة أو استخدم التوليد الذكي.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        } else {
                            groupedByDay.forEach { (day, daySessions) ->
                                item(key = "header_${day.code}") {
                                    val doneToday = daySessions.count { it.completed }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 8.dp, bottom = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = day.arabicName,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Surface(
                                            color = if (doneToday == daySessions.size) {
                                                MaterialTheme.colorScheme.secondaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                        ) {
                                            Text(
                                                text = "$doneToday / ${daySessions.size} منجزة",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            )
                                        }
                                    }
                                }

                                items(daySessions, key = { it.id }) { session ->
                                    ScheduleSessionCard(
                                        session = session,
                                        onToggle = { onToggleCompleted(session) },
                                        onEdit = {
                                            editingSession = session
                                            showEditorSheet = true
                                        },
                                        onDelete = { onDeleteSession(session.id) },
                                        onExplain = {
                                            onExplainTopic(
                                                session.prepSubject(),
                                                session.topic
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingSession = null
                showEditorSheet = true
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_session_fab"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.cd_add_session),
            )
        }
    }

    if (showEditorSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showEditorSheet = false },
            sheetState = sheetState,
        ) {
            SessionEditorSheetContent(
                initial = editingSession,
                defaultDay = selectedDay ?: StudyDay.today(),
                onSave = { day, timeSlot, subject, topic, focusNote, duration ->
                    val current = editingSession
                    if (current == null) {
                        onAddSession(day, timeSlot, subject, topic, focusNote, duration)
                    } else {
                        onUpdateSession(
                            current.id,
                            day,
                            timeSlot,
                            subject,
                            topic,
                            focusNote,
                            duration,
                            current.completed,
                        )
                    }
                    showEditorSheet = false
                },
                onCancel = { showEditorSheet = false },
            )
        }
    }

    if (showAiDialog) {
        AiScheduleGeneratorDialog(
            initialHours = defaultDailyHours,
            onDismiss = { showAiDialog = false },
            onConfirm = { hours, priority ->
                showAiDialog = false
                onGenerateSmartSchedule(hours, priority)
            },
        )
    }
}

@Composable
private fun ScheduleSessionCard(
    session: ScheduleSession,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onExplain: () -> Unit,
) {
    val subject = session.prepSubject()
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = if (session.completed) 0.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("schedule_card_${session.id}"),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onToggle),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (session.completed) {
                            Icons.Rounded.CheckCircle
                        } else {
                            Icons.Rounded.RadioButtonUnchecked
                        },
                        contentDescription = if (session.completed) "تم إنجاز الحصة" else "تحديد كمكتملة",
                        tint = if (session.completed) SuccessGreen else subject.color,
                        modifier = Modifier.size(28.dp),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            color = subject.softColor,
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = subject.shortName,
                                style = MaterialTheme.typography.labelSmall,
                                color = subject.color,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                        Text(
                            text = "${session.durationMinutes} د",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Text(
                        text = session.topic,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (session.completed) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        textDecoration = if (session.completed) TextDecoration.LineThrough else TextDecoration.None,
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = session.timeSlot,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (session.focusNote.isNotBlank()) {
                        Text(
                            text = session.focusNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onExplain,
                    modifier = Modifier.height(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("على السبورة")
                }
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.cd_edit_session),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_session),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
private fun SessionEditorSheetContent(
    initial: ScheduleSession?,
    defaultDay: StudyDay,
    onSave: (StudyDay, String, PrepSubject, String, String, Int) -> Unit,
    onCancel: () -> Unit,
) {
    var day by remember { mutableStateOf(initial?.studyDay() ?: defaultDay) }
    var subject by remember { mutableStateOf(initial?.prepSubject() ?: PrepSubject.ARABIC) }
    var timeSlot by remember { mutableStateOf(initial?.timeSlot ?: "04:00 م - 05:00 م") }
    var topic by remember { mutableStateOf(initial?.topic ?: "") }
    var focusNote by remember { mutableStateOf(initial?.focusNote ?: "") }
    var durationMinutes by remember { mutableIntStateOf(initial?.durationMinutes?.toInt() ?: 60) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = if (initial == null) "إضافة حصة مراجعة جديدة" else "تعديل حصة المراجعة",
            style = MaterialTheme.typography.headlineSmall,
        )

        Text("اليوم", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(StudyDay.entries, key = { it.code }) { item ->
                FilterChip(
                    selected = day == item,
                    onClick = { day = item },
                    label = { Text(item.arabicName) },
                    modifier = Modifier.height(48.dp),
                )
            }
        }

        Text("المادة", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(PrepSubject.entries, key = { it.code }) { item ->
                FilterChip(
                    selected = subject == item,
                    onClick = { subject = item },
                    label = { Text(item.shortName) },
                    modifier = Modifier.height(48.dp),
                )
            }
        }

        OutlinedTextField(
            value = topic,
            onValueChange = { if (it.length <= 140) topic = it },
            label = { Text("الدرس أو الوحدة") },
            placeholder = { Text(subject.sampleUnits.firstOrNull().orEmpty()) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("session_topic_input"),
        )

        OutlinedTextField(
            value = timeSlot,
            onValueChange = { if (it.length <= 40) timeSlot = it },
            label = { Text("الوقت (مثال: 04:00 م - 05:00 م)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = focusNote,
            onValueChange = { if (it.length <= 300) focusNote = it },
            label = { Text("ملاحظة أو تدريب مقترح (اختياري)") },
            maxLines = 2,
            modifier = Modifier.fillMaxWidth(),
        )

        Column {
            Text(
                text = "المدة: $durationMinutes دقيقة",
                style = MaterialTheme.typography.labelLarge,
            )
            Slider(
                value = durationMinutes.toFloat(),
                onValueChange = { durationMinutes = (it / 5f).roundToInt() * 5 },
                valueRange = 20f..120f,
                steps = 19,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp),
            ) {
                Text("إلغاء")
            }
            Button(
                onClick = { onSave(day, timeSlot, subject, topic, focusNote, durationMinutes) },
                enabled = topic.isNotBlank() && timeSlot.isNotBlank(),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("save_session_button"),
            ) {
                Text("حفظ الحصة")
            }
        }
    }
}

@Composable
private fun AiScheduleGeneratorDialog(
    initialHours: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int, PrepSubject?) -> Unit,
) {
    var hours by remember { mutableIntStateOf(initialHours.coerceIn(1, 8)) }
    var priority by remember { mutableStateOf<PrepSubject?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("توليد جدول أسبوعي ذكي") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = "سأبني لك جدولاً مخصصاً من السبت للجمعة يغطي جميع مواد الصف الثالث الإعدادي الترم الأول 2027.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Column {
                    Text(
                        text = "ساعات المذاكرة اليومية: $hours ساعات",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Slider(
                        value = hours.toFloat(),
                        onValueChange = { hours = it.roundToInt() },
                        valueRange = 2f..6f,
                        steps = 3,
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("مادة تحتاج تركيزاً إضافياً:", style = MaterialTheme.typography.titleSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = priority == null,
                                onClick = { priority = null },
                                label = { Text("توزيع متوازن") },
                                modifier = Modifier.height(48.dp),
                            )
                        }
                        items(PrepSubject.entries, key = { it.code }) { subj ->
                            FilterChip(
                                selected = priority == subj,
                                onClick = { priority = subj },
                                label = { Text(subj.shortName) },
                                modifier = Modifier.height(48.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(hours, priority) },
                modifier = Modifier.testTag("confirm_generate_schedule_button"),
            ) {
                Text("إنشاء الجدول")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        },
    )
}
