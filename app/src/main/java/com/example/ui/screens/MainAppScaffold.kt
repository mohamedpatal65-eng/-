package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.PrepSubject
import com.example.data.TutorSubject
import com.example.ui.auth.signOutUser
import com.example.ui.viewmodel.StreamUiState
import com.example.ui.viewmodel.StudyViewModel

enum class AppDestination(
    val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    HOME(R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    SCHEDULE(R.string.nav_schedule, Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_schedule"),
    BOARD(R.string.nav_board, Icons.Rounded.Draw, Icons.Outlined.Draw, "nav_board"),
    TUTOR(R.string.nav_tutor, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_tutor"),
    QUIZ(R.string.nav_quiz, Icons.Rounded.Quiz, Icons.Outlined.Quiz, "nav_quiz"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppScaffold(
    viewModel: StudyViewModel,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentDestination by remember { mutableStateOf(AppDestination.HOME) }
    var preselectedQuizSubject by remember { mutableStateOf<PrepSubject?>(null) }

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val scheduleState by viewModel.scheduleState.collectAsStateWithLifecycle()
    val tutorMessagesState by viewModel.tutorMessagesState.collectAsStateWithLifecycle()
    val quizAttemptsState by viewModel.quizAttemptsState.collectAsStateWithLifecycle()
    val selectedTutorSubject by viewModel.selectedTutorSubject.collectAsStateWithLifecycle()
    val tutorReplyState by viewModel.tutorReplyState.collectAsStateWithLifecycle()
    val pendingTutorDraft by viewModel.pendingTutorDraft.collectAsStateWithLifecycle()
    val quizState by viewModel.quizState.collectAsStateWithLifecycle()
    val scheduleGenState by viewModel.scheduleGenState.collectAsStateWithLifecycle()
    val whiteboardState by viewModel.whiteboardState.collectAsStateWithLifecycle()
    val whiteboardSubject by viewModel.whiteboardSubject.collectAsStateWithLifecycle()
    val whiteboardTopicDraft by viewModel.whiteboardTopicDraft.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    // Back press on secondary tabs returns cleanly to Home dashboard.
    BackHandler(enabled = currentDestination != AppDestination.HOME) {
        currentDestination = AppDestination.HOME
    }

    val topTitle = when (currentDestination) {
        AppDestination.HOME -> "أستاذي"
        AppDestination.SCHEDULE -> "جدول المراجعة الأسبوعي"
        AppDestination.BOARD -> "السبورة الذكية"
        AppDestination.TUTOR -> "المعلم الذكي"
        AppDestination.QUIZ -> "الاختبارات السريعة"
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = topTitle,
                            style = MaterialTheme.typography.titleLarge,
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                    actions = {
                        IconButton(
                            onClick = {
                                signOutUser(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onSignOutComplete = onSignedOut,
                                )
                            },
                            modifier = Modifier.testTag("sign_out_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = stringResource(R.string.sign_out),
                            )
                        }
                    },
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        AppDestination.entries.forEach { dest ->
                            val selected = currentDestination == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentDestination = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.titleRes),
                                    )
                                },
                                label = { Text(stringResource(dest.titleRes)) },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail {
                        AppDestination.entries.forEach { dest ->
                            val selected = currentDestination == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentDestination = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.titleRes),
                                    )
                                },
                                label = { Text(stringResource(dest.titleRes)) },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }

                when (currentDestination) {
                    AppDestination.HOME -> HomeDashboardScreen(
                        profileState = profileState,
                        scheduleState = scheduleState,
                        quizAttemptsState = quizAttemptsState,
                        onToggleSession = viewModel::toggleSessionCompleted,
                        onOpenSchedule = { currentDestination = AppDestination.SCHEDULE },
                        onOpenTutorForSubject = { subject ->
                            viewModel.openWhiteboardForLesson(
                                subject,
                                subject.sampleUnits.firstOrNull() ?: subject.arabicName,
                                autoStart = false,
                            )
                            currentDestination = AppDestination.BOARD
                        },
                        onOpenBoardForSession = { subject, topic ->
                            viewModel.openWhiteboardForLesson(subject, topic, autoStart = true)
                            currentDestination = AppDestination.BOARD
                        },
                        onOpenQuizForSubject = { subject ->
                            preselectedQuizSubject = subject
                            currentDestination = AppDestination.QUIZ
                        },
                        modifier = Modifier.weight(1f),
                    )

                    AppDestination.SCHEDULE -> ScheduleScreen(
                        scheduleState = scheduleState,
                        scheduleGenState = scheduleGenState,
                        defaultDailyHours = (profileState as? StreamUiState.Success)
                            ?.data?.dailyStudyHours?.toInt() ?: 3,
                        onToggleCompleted = viewModel::toggleSessionCompleted,
                        onAddSession = viewModel::addSession,
                        onUpdateSession = viewModel::updateSession,
                        onDeleteSession = viewModel::deleteSession,
                        onGenerateSmartSchedule = viewModel::generateSmartWeeklySchedule,
                        onRestoreDefaultSchedule = viewModel::restoreDefaultWeeklySchedule,
                        onClearGenError = viewModel::clearScheduleGenError,
                        onExplainTopic = { subject, topic ->
                            viewModel.openWhiteboardForLesson(subject, topic, autoStart = true)
                            currentDestination = AppDestination.BOARD
                        },
                        modifier = Modifier.weight(1f),
                    )

                    AppDestination.BOARD -> WhiteboardScreen(
                        state = whiteboardState,
                        selectedSubject = whiteboardSubject,
                        topicDraft = whiteboardTopicDraft,
                        onSelectSubject = viewModel::selectWhiteboardSubject,
                        onTopicDraftChange = viewModel::updateWhiteboardTopicDraft,
                        onGenerateLesson = viewModel::generateWhiteboardLesson,
                        onSelectStep = viewModel::selectBoardStep,
                        onNextStep = viewModel::nextBoardStep,
                        onPrevStep = viewModel::prevBoardStep,
                        onToggleReviewAnswer = viewModel::toggleBoardReviewAnswer,
                        onResetBoard = viewModel::resetWhiteboard,
                        onAskTutorAboutStep = { subject, prompt ->
                            viewModel.openTutorWithPrompt(
                                TutorSubject.fromPrepSubject(subject),
                                prompt,
                            )
                            currentDestination = AppDestination.TUTOR
                        },
                        onQuizLesson = { subject ->
                            preselectedQuizSubject = subject
                            currentDestination = AppDestination.QUIZ
                        },
                        modifier = Modifier.weight(1f),
                    )

                    AppDestination.TUTOR -> TutorChatScreen(
                        messagesState = tutorMessagesState,
                        selectedSubject = selectedTutorSubject,
                        replyState = tutorReplyState,
                        pendingDraft = pendingTutorDraft,
                        onConsumeDraft = viewModel::consumeTutorDraft,
                        onSelectSubject = viewModel::selectTutorSubject,
                        onSendQuestion = viewModel::sendTutorQuestion,
                        onClearChat = viewModel::clearTutorChat,
                        onDismissError = viewModel::resetTutorError,
                        modifier = Modifier.weight(1f),
                    )

                    AppDestination.QUIZ -> QuizScreen(
                        quizState = quizState,
                        attemptsState = quizAttemptsState,
                        preselectedSubject = preselectedQuizSubject,
                        onConsumePreselected = { preselectedQuizSubject = null },
                        onGenerateQuiz = viewModel::generateQuiz,
                        onSelectOption = viewModel::selectQuizOption,
                        onNextQuestion = viewModel::nextQuizQuestion,
                        onResetQuiz = viewModel::resetQuiz,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
