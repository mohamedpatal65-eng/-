package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.PrepSubject
import com.example.data.QuizAttempt
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.ErrorCrimsonSoft
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenSoft
import com.example.ui.theme.WarmGold
import com.example.ui.viewmodel.QuizUiState
import com.example.ui.viewmodel.StreamUiState

@Composable
fun QuizScreen(
    quizState: QuizUiState,
    attemptsState: StreamUiState<List<QuizAttempt>>,
    preselectedSubject: PrepSubject?,
    onConsumePreselected: () -> Unit,
    onGenerateQuiz: (PrepSubject, String) -> Unit,
    onSelectOption: (Int) -> Unit,
    onNextQuestion: () -> Unit,
    onResetQuiz: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedSubject by remember { mutableStateOf(PrepSubject.MATH) }
    var topicHint by remember { mutableStateOf("") }

    LaunchedEffect(preselectedSubject) {
        if (preselectedSubject != null) {
            selectedSubject = preselectedSubject
            topicHint = ""
            onConsumePreselected()
        }
    }

    val attempts = (attemptsState as? StreamUiState.Success)?.data.orEmpty()

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (quizState) {
                is QuizUiState.Idle -> {
                    item(key = "quiz_builder") {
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
                                    text = "اختبر نفسك في 5 أسئلة",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = "اختر المادة والدرس وسيقوم أستاذك بإعداد اختبار سريع بمستوى امتحانات الشهادة الإعدادية مع شرح كل إجابة.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )

                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(PrepSubject.entries, key = { it.code }) { subj ->
                                        FilterChip(
                                            selected = selectedSubject == subj,
                                            onClick = { selectedSubject = subj },
                                            label = { Text(subj.shortName) },
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("quiz_subject_${subj.code.lowercase()}"),
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = topicHint,
                                    onValueChange = { if (it.length <= 120) topicHint = it },
                                    label = { Text("درس محدد (اختياري)") },
                                    placeholder = { Text(selectedSubject.sampleUnits.firstOrNull().orEmpty()) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("quiz_topic_input"),
                                )

                                Button(
                                    onClick = { onGenerateQuiz(selectedSubject, topicHint) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("start_quiz_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("ابدأ الاختبار الذكي")
                                }
                            }
                        }
                    }
                }

                is QuizUiState.Generating -> {
                    item(key = "quiz_loading") {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    text = "جاري إعداد أسئلة ${selectedSubject.arabicName}...",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                        }
                    }
                }

                is QuizUiState.Error -> {
                    item(key = "quiz_error") {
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
                                    text = quizState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                                Button(onClick = onResetQuiz) {
                                    Text("العودة")
                                }
                            }
                        }
                    }
                }

                is QuizUiState.Ready -> {
                    item(key = "active_quiz") {
                        if (quizState.finished) {
                            QuizResultCard(
                                state = quizState,
                                onRetryNew = { onGenerateQuiz(quizState.quiz.subject, "") },
                                onBack = onResetQuiz,
                            )
                        } else {
                            QuizQuestionCard(
                                state = quizState,
                                onSelectOption = onSelectOption,
                                onNext = onNextQuestion,
                                onCancel = onResetQuiz,
                            )
                        }
                    }
                }
            }

            // Recent Quiz History
            item(key = "history_header") {
                Text(
                    text = "سجل اختباراتك السابقة",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            if (attempts.isEmpty()) {
                item(key = "empty_attempts") {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "لم تكمل أي اختبار بعد. ابدأ أول اختبار سريع الآن لتتبع مستواك!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(24.dp),
                        )
                    }
                }
            } else {
                items(attempts, key = { it.id }) { attempt ->
                    val subj = attempt.prepSubject()
                    val pct = attempt.percentage()
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(subj.softColor),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = subj.icon,
                                    contentDescription = null,
                                    tint = subj.color,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = attempt.topic,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                )
                                Text(
                                    text = subj.arabicName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (pct >= 70) SuccessGreenSoft else ErrorCrimsonSoft,
                            ) {
                                Text(
                                    text = "${attempt.score}/${attempt.totalQuestions}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (pct >= 70) SuccessGreen else ErrorCrimson,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuizQuestionCard(
    state: QuizUiState.Ready,
    onSelectOption: (Int) -> Unit,
    onNext: () -> Unit,
    onCancel: () -> Unit,
) {
    val question = state.quiz.questions[state.currentIndex]
    val progress = (state.currentIndex + 1).toFloat() / state.quiz.questions.size.toFloat()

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "سؤال ${state.currentIndex + 1} من ${state.quiz.questions.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Text(
                    text = state.quiz.subject.shortName,
                    style = MaterialTheme.typography.labelMedium,
                    color = state.quiz.subject.color,
                    fontWeight = FontWeight.Bold,
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                strokeCap = StrokeCap.Round,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
            )

            Text(
                text = question.question,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                question.options.forEachIndexed { idx, optionText ->
                    val answered = state.selectedOptionIndex != null
                    val isSelected = state.selectedOptionIndex == idx
                    val isCorrect = idx == question.correctIndex

                    val bgColor = when {
                        !answered -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        isCorrect -> SuccessGreenSoft
                        isSelected && !isCorrect -> ErrorCrimsonSoft
                        else -> MaterialTheme.colorScheme.surface
                    }
                    val borderColor = when {
                        !answered -> MaterialTheme.colorScheme.outlineVariant
                        isCorrect -> SuccessGreen
                        isSelected && !isCorrect -> ErrorCrimson
                        else -> MaterialTheme.colorScheme.outlineVariant
                    }

                    Surface(
                        onClick = { onSelectOption(idx) },
                        enabled = !answered,
                        shape = RoundedCornerShape(14.dp),
                        color = bgColor,
                        border = BorderStroke(1.5.dp, borderColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quiz_option_$idx"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = optionText,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f),
                            )
                            if (answered && isCorrect) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "إجابة صحيحة",
                                    tint = SuccessGreen,
                                )
                            } else if (answered && isSelected && !isCorrect) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "إجابة خاطئة",
                                    tint = ErrorCrimson,
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = state.selectedOptionIndex != null && question.explanation.isNotBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "التفسير: ${question.explanation}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("إنهاء")
                }
                Button(
                    onClick = onNext,
                    enabled = state.selectedOptionIndex != null,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("quiz_next_button"),
                ) {
                    Text(
                        if (state.currentIndex == state.quiz.questions.lastIndex) {
                            "عرض النتيجة"
                        } else {
                            "السؤال التالي"
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun QuizResultCard(
    state: QuizUiState.Ready,
    onRetryNew: () -> Unit,
    onBack: () -> Unit,
) {
    val total = state.quiz.questions.size
    val pct = if (total > 0) (state.correctCount * 100) / total else 0
    val message = when {
        pct >= 80 -> "ممتاز يا بطل! مستوى رائع في ${state.quiz.subject.shortName}"
        pct >= 60 -> "أداء جيد جداً! مراجعة سريعة وستصل للدرجة النهائية"
        else -> "لا تقلق! اطلب من أستاذك الذكي شرح النقاط الصعبة وجرب مرة أخرى"
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.tertiaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = WarmGold,
                    modifier = Modifier.size(38.dp),
                )
            }
            Text(
                text = "نتيجتك: ${state.correctCount} من $total ($pct%)",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onBack,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Text("اختيار مادة")
                }
                Button(
                    onClick = onRetryNew,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("اختبار جديد")
                }
            }
        }
    }
}
