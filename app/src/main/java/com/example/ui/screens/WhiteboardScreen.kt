package com.example.ui.screens

import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.PrepSubject
import com.example.data.WhiteboardLesson
import com.example.data.WhiteboardStep
import com.example.ui.theme.ChalkCoral
import com.example.ui.theme.ChalkCyan
import com.example.ui.theme.ChalkGold
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.ChalkboardDeep
import com.example.ui.theme.ChalkboardEdge
import com.example.ui.theme.ChalkboardFrame
import com.example.ui.theme.WhiteboardBlue
import com.example.ui.theme.WhiteboardGreen
import com.example.ui.theme.WhiteboardInk
import com.example.ui.theme.WhiteboardRed
import com.example.ui.theme.WhiteboardSurface
import com.example.ui.viewmodel.WhiteboardUiState
import kotlinx.coroutines.delay
import java.util.Locale

private data class BoardStroke(
    val color: Color,
    val points: List<Offset>,
)

@Composable
fun WhiteboardScreen(
    state: WhiteboardUiState,
    selectedSubject: PrepSubject,
    topicDraft: String,
    onSelectSubject: (PrepSubject) -> Unit,
    onTopicDraftChange: (String) -> Unit,
    onGenerateLesson: (PrepSubject, String) -> Unit,
    onSelectStep: (Int) -> Unit,
    onNextStep: () -> Unit,
    onPrevStep: () -> Unit,
    onToggleReviewAnswer: () -> Unit,
    onResetBoard: () -> Unit,
    onAskTutorAboutStep: (PrepSubject, String) -> Unit,
    onQuizLesson: (PrepSubject) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var isChalkboardMode by remember { mutableStateOf(true) }
    var isSpeaking by remember { mutableStateOf(false) }
    var ttsReady by remember { mutableStateOf(false) }

    val tts = remember {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val arEg = Locale("ar", "EG")
                val res = instance?.setLanguage(arEg)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    instance?.setLanguage(Locale("ar"))
                }
                instance?.setSpeechRate(0.95f)
                ttsReady = true
            }
        }
        instance.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                isSpeaking = true
            }

            override fun onDone(utteranceId: String?) {
                isSpeaking = false
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                isSpeaking = false
            }
        })
        instance
    }

    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    fun stopSpeaking() {
        tts.stop()
        isSpeaking = false
    }

    fun speakText(text: String) {
        if (!ttsReady || text.isBlank()) return
        if (isSpeaking) {
            stopSpeaking()
        } else {
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "board_step_${System.currentTimeMillis()}")
        }
    }

    LaunchedEffect(state) {
        stopSpeaking()
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (state) {
                is WhiteboardUiState.Idle -> {
                    item(key = "board_setup") {
                        WhiteboardSetupCard(
                            selectedSubject = selectedSubject,
                            topicDraft = topicDraft,
                            isChalkboardMode = isChalkboardMode,
                            onToggleBoardMode = { isChalkboardMode = !isChalkboardMode },
                            onSelectSubject = onSelectSubject,
                            onTopicDraftChange = onTopicDraftChange,
                            onStartLesson = { onGenerateLesson(selectedSubject, topicDraft) },
                        )
                    }
                }

                is WhiteboardUiState.Generating -> {
                    item(key = "board_generating") {
                        GeneratingBoardStage(
                            subject = selectedSubject,
                            topic = topicDraft,
                            isChalkboardMode = isChalkboardMode,
                        )
                    }
                }

                is WhiteboardUiState.Error -> {
                    item(key = "board_error") {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(onClick = { onGenerateLesson(selectedSubject, topicDraft) }) {
                                        Text("إعادة المحاولة")
                                    }
                                    OutlinedButton(onClick = onResetBoard) {
                                        Text("اختيار درس آخر")
                                    }
                                }
                            }
                        }
                    }
                }

                is WhiteboardUiState.Ready -> {
                    item(key = "board_active") {
                        ActiveWhiteboardStudio(
                            lesson = state.lesson,
                            currentStepIndex = state.currentStepIndex,
                            showReviewAnswer = state.showReviewAnswer,
                            isChalkboardMode = isChalkboardMode,
                            isSpeaking = isSpeaking,
                            ttsReady = ttsReady,
                            onToggleBoardMode = { isChalkboardMode = !isChalkboardMode },
                            onSpeak = ::speakText,
                            onSelectStep = { idx ->
                                stopSpeaking()
                                onSelectStep(idx)
                            },
                            onNextStep = {
                                stopSpeaking()
                                onNextStep()
                            },
                            onPrevStep = {
                                stopSpeaking()
                                onPrevStep()
                            },
                            onToggleReviewAnswer = onToggleReviewAnswer,
                            onNewLesson = {
                                stopSpeaking()
                                onResetBoard()
                            },
                            onAskFollowUp = { prompt ->
                                stopSpeaking()
                                onAskTutorAboutStep(state.lesson.subject, prompt)
                            },
                            onQuizLesson = {
                                stopSpeaking()
                                onQuizLesson(state.lesson.subject)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WhiteboardSetupCard(
    selectedSubject: PrepSubject,
    topicDraft: String,
    isChalkboardMode: Boolean,
    onToggleBoardMode: () -> Unit,
    onSelectSubject: (PrepSubject) -> Unit,
    onTopicDraftChange: (String) -> Unit,
    onStartLesson: () -> Unit,
) {
    val boardBg = if (isChalkboardMode) ChalkboardDeep else WhiteboardSurface
    val boardText = if (isChalkboardMode) ChalkWhite else WhiteboardInk
    val boardAccent = if (isChalkboardMode) ChalkGold else selectedSubject.color

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Live mini-preview chalkboard banner
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = boardBg,
            border = BorderStroke(6.dp, ChalkboardFrame),
            shadowElevation = 4.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        if (isChalkboardMode) {
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color.White.copy(alpha = 0.08f), Color.Transparent),
                                    center = Offset(size.width * 0.35f, size.height * 0.25f),
                                    radius = size.maxDimension * 0.7f,
                                )
                            )
                        }
                    }
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "السبورة الذكية • معلم يشرح خطوة بخطوة",
                        style = MaterialTheme.typography.titleSmall,
                        color = boardAccent,
                        fontWeight = FontWeight.Bold,
                    )
                    IconButton(
                        onClick = onToggleBoardMode,
                        modifier = Modifier.testTag("toggle_board_theme_setup"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Contrast,
                            contentDescription = stringResource(R.string.cd_switch_board_theme),
                            tint = boardText,
                        )
                    }
                }
                Text(
                    text = "اختر أي درس من منهج الصف الثالث الإعدادي الترم الأول 2027 وسأشرحه لك على السبورة بشرائح منظمة، وصوت عربي، وقلم تفاعلي للتخطيط.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = boardText.copy(alpha = 0.92f),
                )
            }
        }

        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "اختر المادة",
                    style = MaterialTheme.typography.titleMedium,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PrepSubject.entries, key = { it.code }) { subj ->
                        FilterChip(
                            selected = selectedSubject == subj,
                            onClick = { onSelectSubject(subj) },
                            label = { Text(subj.shortName) },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("board_subject_${subj.code.lowercase()}"),
                        )
                    }
                }

                OutlinedTextField(
                    value = topicDraft,
                    onValueChange = onTopicDraftChange,
                    label = { Text("اكتب اسم الدرس المطلوب شرحه") },
                    placeholder = { Text(selectedSubject.sampleUnits.firstOrNull().orEmpty()) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("board_topic_input"),
                )

                Text(
                    text = "دروس مقترحة من الترم الأول:",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    selectedSubject.sampleUnits.forEachIndexed { idx, unit ->
                        Surface(
                            onClick = { onTopicDraftChange(unit) },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("board_suggested_unit_$idx"),
                        ) {
                            Text(
                                text = unit,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            )
                        }
                    }
                }

                Button(
                    onClick = onStartLesson,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("start_whiteboard_lesson_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("اشرح الدرس على السبورة")
                }
            }
        }
    }
}

@Composable
private fun GeneratingBoardStage(
    subject: PrepSubject,
    topic: String,
    isChalkboardMode: Boolean,
) {
    val boardBg = if (isChalkboardMode) ChalkboardDeep else WhiteboardSurface
    val boardText = if (isChalkboardMode) ChalkWhite else WhiteboardInk
    val boardAccent = if (isChalkboardMode) ChalkGold else subject.color

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = boardBg,
        border = BorderStroke(6.dp, ChalkboardFrame),
        shadowElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 280.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            CircularProgressIndicator(color = boardAccent, strokeWidth = 3.dp)
            Text(
                text = "المعلم الذكي يجهز السبورة...",
                style = MaterialTheme.typography.titleLarge,
                color = boardAccent,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "${subject.arabicName}: $topic",
                style = MaterialTheme.typography.bodyMedium,
                color = boardText.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ActiveWhiteboardStudio(
    lesson: WhiteboardLesson,
    currentStepIndex: Int,
    showReviewAnswer: Boolean,
    isChalkboardMode: Boolean,
    isSpeaking: Boolean,
    ttsReady: Boolean,
    onToggleBoardMode: () -> Unit,
    onSpeak: (String) -> Unit,
    onSelectStep: (Int) -> Unit,
    onNextStep: () -> Unit,
    onPrevStep: () -> Unit,
    onToggleReviewAnswer: () -> Unit,
    onNewLesson: () -> Unit,
    onAskFollowUp: (String) -> Unit,
    onQuizLesson: () -> Unit,
) {
    val totalSlides = lesson.steps.size + 1 // +1 for final revision question slide
    val isReviewSlide = currentStepIndex >= lesson.steps.size
    val activeStep: WhiteboardStep? = if (isReviewSlide) null else lesson.steps[currentStepIndex]

    // Drawing overlay state cleared automatically when moving to a new slide
    var drawMode by remember { mutableStateOf(false) }
    val strokes = remember(currentStepIndex) { mutableStateListOf<BoardStroke>() }
    var activeStrokePoints by remember(currentStepIndex) { mutableStateOf<List<Offset>>(emptyList()) }
    val penColors = if (isChalkboardMode) {
        listOf(ChalkWhite, ChalkGold, ChalkCyan, ChalkCoral)
    } else {
        listOf(WhiteboardInk, WhiteboardBlue, WhiteboardRed, WhiteboardGreen)
    }
    var selectedPenIndex by remember(isChalkboardMode) { mutableIntStateOf(1) }
    val activePenColor = penColors.getOrElse(selectedPenIndex) { penColors.first() }

    val boardBg = if (isChalkboardMode) ChalkboardDeep else WhiteboardSurface
    val boardBorder = ChalkboardFrame
    val boardInk = if (isChalkboardMode) ChalkWhite else WhiteboardInk
    val boardHighlight = if (isChalkboardMode) ChalkGold else lesson.subject.color
    val boardHighlightBg = if (isChalkboardMode) Color.White.copy(alpha = 0.09f) else lesson.subject.softColor
    val boardTipColor = if (isChalkboardMode) ChalkCyan else WhiteboardGreen

    // Reveal bullet lines sequentially when step changes for an authentic chalkboard feel
    var visibleLineCount by remember(currentStepIndex) { mutableIntStateOf(0) }
    LaunchedEffect(currentStepIndex, activeStep?.boardLines?.size) {
        val target = activeStep?.boardLines?.size ?: 0
        visibleLineCount = 0
        for (i in 1..target) {
            delay(220L)
            visibleLineCount = i
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Header row: Lesson title + Board controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = lesson.subject.arabicName,
                    style = MaterialTheme.typography.labelMedium,
                    color = lesson.subject.color,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = lesson.lessonTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            Row {
                IconButton(
                    onClick = onToggleBoardMode,
                    modifier = Modifier.testTag("toggle_board_theme_active"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Contrast,
                        contentDescription = stringResource(R.string.cd_switch_board_theme),
                    )
                }
                IconButton(
                    onClick = onNewLesson,
                    modifier = Modifier.testTag("new_board_lesson_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "درس جديد",
                    )
                }
            }
        }

        // Slide indicator chips
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(lesson.steps) { idx, _ ->
                FilterChip(
                    selected = currentStepIndex == idx,
                    onClick = { onSelectStep(idx) },
                    label = { Text("${idx + 1}") },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("board_step_chip_$idx"),
                )
            }
            item(key = "review_chip") {
                FilterChip(
                    selected = isReviewSlide,
                    onClick = { onSelectStep(lesson.steps.size) },
                    label = { Text("سؤال مراجعة") },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("board_step_review"),
                )
            }
        }

        // THE SMART CHALKBOARD / WHITEBOARD CANVAS
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = boardBg,
            border = BorderStroke(7.dp, boardBorder),
            shadowElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 320.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        if (isChalkboardMode) {
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color.White.copy(alpha = 0.08f), ChalkboardEdge.copy(alpha = 0.35f)),
                                    center = Offset(size.width * 0.5f, size.height * 0.3f),
                                    radius = size.maxDimension * 0.75f,
                                )
                            )
                        }
                    }
                    .then(
                        if (drawMode) {
                            Modifier.pointerInput(currentStepIndex, activePenColor) {
                                detectDragGestures(
                                    onDragStart = { offset -> activeStrokePoints = listOf(offset) },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        activeStrokePoints = activeStrokePoints + change.position
                                    },
                                    onDragEnd = {
                                        if (activeStrokePoints.size > 1) {
                                            strokes.add(BoardStroke(activePenColor, activeStrokePoints))
                                        }
                                        activeStrokePoints = emptyList()
                                    },
                                    onDragCancel = { activeStrokePoints = emptyList() },
                                )
                            }
                        } else {
                            Modifier
                        }
                    ),
            ) {
                AnimatedContent(
                    targetState = currentStepIndex,
                    transitionSpec = {
                        (fadeIn() + slideInVertically { it / 12 }).togetherWith(fadeOut())
                    },
                    label = "board_slide_transition",
                ) { slideIdx ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (slideIdx < lesson.steps.size) {
                            val step = lesson.steps[slideIdx]
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = step.stepTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = boardHighlight,
                                    modifier = Modifier.weight(1f),
                                )
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = boardHighlightBg,
                                ) {
                                    Text(
                                        text = "${slideIdx + 1}/$totalSlides",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = boardHighlight,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }

                            // Divider resembling a chalk line
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.5.dp)
                                    .background(boardHighlight.copy(alpha = 0.45f)),
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                step.boardLines.forEachIndexed { lineIdx, line ->
                                    AnimatedVisibility(
                                        visible = lineIdx < visibleLineCount || slideIdx != currentStepIndex,
                                        enter = fadeIn() + slideInVertically { it / 3 },
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.Top,
                                        ) {
                                            Text(
                                                text = "•",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = boardHighlight,
                                            )
                                            Text(
                                                text = line,
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = boardInk,
                                                fontWeight = FontWeight.Medium,
                                            )
                                        }
                                    }
                                }
                            }

                            if (step.highlightFormula.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = boardHighlightBg,
                                    border = BorderStroke(1.5.dp, boardHighlight.copy(alpha = 0.7f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = step.highlightFormula,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = boardHighlight,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(14.dp),
                                    )
                                }
                            }

                            if (step.examTip.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(top = 4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lightbulb,
                                        contentDescription = null,
                                        tint = boardTipColor,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "تريك امتحان: ${step.examTip}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = boardTipColor,
                                    )
                                }
                            }
                        } else {
                            // Final Slide: End-of-lesson Revision Question
                            Text(
                                text = "سؤال مراجعة سريعة على السبورة",
                                style = MaterialTheme.typography.titleLarge,
                                color = boardHighlight,
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.5.dp)
                                    .background(boardHighlight.copy(alpha = 0.45f)),
                            )
                            Text(
                                text = lesson.reviewQuestion,
                                style = MaterialTheme.typography.titleMedium,
                                color = boardInk,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            if (!showReviewAnswer) {
                                Button(
                                    onClick = onToggleReviewAnswer,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("reveal_board_answer_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Visibility,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("أظهر الإجابة النموذجية")
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = boardHighlightBg,
                                    border = BorderStroke(1.5.dp, boardTipColor),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = lesson.reviewAnswer,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = boardInk,
                                        modifier = Modifier.padding(14.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // Interactive Freehand Chalk/Marker Drawing Layer
                Canvas(modifier = Modifier.matchParentSize()) {
                    fun drawPathFromPoints(pts: List<Offset>, color: Color) {
                        if (pts.size < 2) return
                        val path = Path().apply {
                            moveTo(pts.first().x, pts.first().y)
                            for (i in 1 until pts.size) {
                                lineTo(pts[i].x, pts[i].y)
                            }
                        }
                        drawPath(
                            path = path,
                            color = color,
                            style = Stroke(
                                width = 6f,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                            ),
                        )
                    }
                    strokes.forEach { stroke -> drawPathFromPoints(stroke.points, stroke.color) }
                    if (activeStrokePoints.size > 1) {
                        drawPathFromPoints(activeStrokePoints, activePenColor)
                    }
                }
            }
        }

        // Chalk Pen & Eraser Toolbar (Wooden Ledge feel)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FilterChip(
                        selected = drawMode,
                        onClick = { drawMode = !drawMode },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Draw,
                                contentDescription = stringResource(R.string.cd_toggle_draw),
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        label = { Text(if (drawMode) "إيقاف القلم" else "اكتب بيدك") },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("board_draw_toggle"),
                    )
                    if (drawMode) {
                        penColors.forEachIndexed { idx, color ->
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { selectedPenIndex = idx },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(if (idx == selectedPenIndex) 26.dp else 20.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .border(
                                            width = if (idx == selectedPenIndex) 2.5.dp else 1.dp,
                                            color = MaterialTheme.colorScheme.outline,
                                            shape = CircleShape,
                                        ),
                                )
                            }
                        }
                    }
                }

                if (strokes.isNotEmpty()) {
                    Row {
                        IconButton(onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Undo,
                                contentDescription = "تراجع عن الخط",
                            )
                        }
                        IconButton(onClick = { strokes.clear() }) {
                            Icon(
                                imageVector = Icons.Rounded.CleaningServices,
                                contentDescription = "مسح السبورة",
                            )
                        }
                    }
                }
            }
        }

        // SMART TEACHER NARRATION CARD (with Arabic Voice TTS)
        val previewPainter = if (LocalInspectionMode.current) {
            painterResource(R.drawable.img_tutor_avatar)
        } else {
            null
        }
        val speechText = if (isReviewSlide) {
            if (showReviewAnswer) lesson.reviewAnswer else lesson.reviewQuestion
        } else {
            activeStep?.teacherSpeech.orEmpty()
        }

        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AsyncImage(
                        model = R.drawable.img_tutor_avatar,
                        contentDescription = stringResource(R.string.cd_tutor_avatar),
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isSpeaking) "المعلم الذكي يشرح الآن..." else "شرح المعلم الذكي",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (ttsReady) "اضغط للاستماع بصوت عربي" else "جاري تجهيز الصوت العربي...",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                        )
                    }
                    Surface(
                        onClick = { onSpeak(speechText) },
                        shape = CircleShape,
                        color = if (isSpeaking) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("speak_board_step_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isSpeaking) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = stringResource(R.string.cd_speak_step),
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
                Text(
                    text = speechText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }

        // Prev / Next Step Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = onPrevStep,
                enabled = currentStepIndex > 0,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("board_prev_step_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("الخطوة السابقة")
            }
            Button(
                onClick = {
                    if (isReviewSlide) onQuizLesson() else onNextStep()
                },
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("board_next_step_button"),
            ) {
                Text(
                    when {
                        isReviewSlide -> "اختبرني في الدرس"
                        currentStepIndex == lesson.steps.lastIndex -> "سؤال المراجعة"
                        else -> "الخطوة التالية"
                    }
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = if (isReviewSlide) Icons.Rounded.Quiz else Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // Follow-up Tutor Shortcut
        OutlinedButton(
            onClick = {
                val contextLabel = activeStep?.stepTitle ?: lesson.lessonTitle
                onAskFollowUp("في درس (${lesson.lessonTitle})، أريد شرحاً إضافياً ومثالاً آخر على جزء: ($contextLabel).")
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("board_ask_followup_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("اسأل المعلم الذكي سؤالاً عن هذه الخطوة")
        }
    }
}
