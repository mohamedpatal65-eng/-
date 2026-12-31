package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DefaultWeeklySchedule
import com.example.data.GeneratedQuiz
import com.example.data.PrepSubject
import com.example.data.QuizAttempt
import com.example.data.ScheduleSession
import com.example.data.StudentProfile
import com.example.data.StudyDay
import com.example.data.StudyRepository
import com.example.data.TutorAiService
import com.example.data.TutorMessage
import com.example.data.TutorSubject
import com.example.data.WhiteboardLesson
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "StudyViewModel"
private const val STOP_TIMEOUT_MS = 5000L

sealed interface StreamUiState<out T> {
    data object Loading : StreamUiState<Nothing>
    data class Success<T>(val data: T) : StreamUiState<T>
    data class Error(val message: String) : StreamUiState<Nothing>
}

sealed interface TutorReplyState {
    data object Idle : TutorReplyState
    data object Thinking : TutorReplyState
    data class Streaming(val partialText: String) : TutorReplyState
    data class Error(val message: String) : TutorReplyState
}

sealed interface QuizUiState {
    data object Idle : QuizUiState
    data object Generating : QuizUiState
    data class Ready(
        val quiz: GeneratedQuiz,
        val currentIndex: Int = 0,
        val selectedOptionIndex: Int? = null,
        val correctCount: Int = 0,
        val finished: Boolean = false,
        val saved: Boolean = false,
    ) : QuizUiState
    data class Error(val message: String) : QuizUiState
}

sealed interface ScheduleGenState {
    data object Idle : ScheduleGenState
    data object Generating : ScheduleGenState
    data class Error(val message: String) : ScheduleGenState
}

sealed interface WhiteboardUiState {
    data object Idle : WhiteboardUiState
    data object Generating : WhiteboardUiState
    data class Ready(
        val lesson: WhiteboardLesson,
        val currentStepIndex: Int = 0,
        val showReviewAnswer: Boolean = false,
    ) : WhiteboardUiState
    data class Error(val message: String) : WhiteboardUiState
}

class StudyViewModel(
    private val repository: StudyRepository,
    private val aiService: TutorAiService,
    private val currentUserId: String,
    private val userDisplayName: String,
) : ViewModel() {

    val profileState: StateFlow<StreamUiState<StudentProfile?>> =
        repository.observeProfile(currentUserId)
            .map<StudentProfile?, StreamUiState<StudentProfile?>> { StreamUiState.Success(it) }
            .catch { error -> handleStreamCatch(error, "profile") { emit(it) } }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = StreamUiState.Loading,
            )

    val scheduleState: StateFlow<StreamUiState<List<ScheduleSession>>> =
        repository.observeSchedule(currentUserId)
            .map<List<ScheduleSession>, StreamUiState<List<ScheduleSession>>> { StreamUiState.Success(it) }
            .catch { error -> handleStreamCatch(error, "schedule") { emit(it) } }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = StreamUiState.Loading,
            )

    val tutorMessagesState: StateFlow<StreamUiState<List<TutorMessage>>> =
        repository.observeTutorMessages(currentUserId)
            .map<List<TutorMessage>, StreamUiState<List<TutorMessage>>> { StreamUiState.Success(it) }
            .catch { error -> handleStreamCatch(error, "tutor_messages") { emit(it) } }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = StreamUiState.Loading,
            )

    val quizAttemptsState: StateFlow<StreamUiState<List<QuizAttempt>>> =
        repository.observeQuizAttempts(currentUserId)
            .map<List<QuizAttempt>, StreamUiState<List<QuizAttempt>>> { StreamUiState.Success(it) }
            .catch { error -> handleStreamCatch(error, "quiz_attempts") { emit(it) } }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = StreamUiState.Loading,
            )

    private val _selectedTutorSubject = MutableStateFlow(TutorSubject.GENERAL)
    val selectedTutorSubject: StateFlow<TutorSubject> = _selectedTutorSubject.asStateFlow()

    private val _tutorReplyState = MutableStateFlow<TutorReplyState>(TutorReplyState.Idle)
    val tutorReplyState: StateFlow<TutorReplyState> = _tutorReplyState.asStateFlow()

    private val _pendingTutorDraft = MutableStateFlow<String?>(null)
    val pendingTutorDraft: StateFlow<String?> = _pendingTutorDraft.asStateFlow()

    private val _quizState = MutableStateFlow<QuizUiState>(QuizUiState.Idle)
    val quizState: StateFlow<QuizUiState> = _quizState.asStateFlow()

    private val _scheduleGenState = MutableStateFlow<ScheduleGenState>(ScheduleGenState.Idle)
    val scheduleGenState: StateFlow<ScheduleGenState> = _scheduleGenState.asStateFlow()

    private val _whiteboardState = MutableStateFlow<WhiteboardUiState>(WhiteboardUiState.Idle)
    val whiteboardState: StateFlow<WhiteboardUiState> = _whiteboardState.asStateFlow()

    private val _whiteboardSubject = MutableStateFlow(PrepSubject.ARABIC)
    val whiteboardSubject: StateFlow<PrepSubject> = _whiteboardSubject.asStateFlow()

    private val _whiteboardTopicDraft = MutableStateFlow("")
    val whiteboardTopicDraft: StateFlow<String> = _whiteboardTopicDraft.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        viewModelScope.launch {
            val result = repository.ensureProfileAndDefaultSchedule(currentUserId, userDisplayName)
            result.onFailure { e ->
                Log.w(TAG, "Failed to initialize profile/default schedule", e)
                _snackbarMessage.value = e.localizedMessage ?: "تعذر تجهيز الجدول الافتراضي."
            }
        }
    }

    private suspend fun handleStreamCatch(
        error: Throwable,
        source: String,
        emitter: suspend (StreamUiState.Error) -> Unit,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) {
            throw error
        }
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing $source", rootError)
        emitter(StreamUiState.Error(rootError.localizedMessage ?: "تعذر تحميل البيانات."))
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun consumeTutorDraft() {
        _pendingTutorDraft.value = null
    }

    fun selectTutorSubject(subject: TutorSubject) {
        _selectedTutorSubject.value = subject
    }

    fun openTutorWithPrompt(subject: TutorSubject, prompt: String) {
        _selectedTutorSubject.value = subject
        _pendingTutorDraft.value = prompt
    }

    fun resetTutorError() {
        if (_tutorReplyState.value is TutorReplyState.Error) {
            _tutorReplyState.value = TutorReplyState.Idle
        }
    }

    fun sendTutorQuestion(questionText: String, attachedImage: Bitmap?) {
        val cleanQuestion = questionText.trim()
        if (cleanQuestion.isEmpty()) return
        if (_tutorReplyState.value is TutorReplyState.Thinking ||
            _tutorReplyState.value is TutorReplyState.Streaming
        ) {
            return
        }

        val currentSubject = _selectedTutorSubject.value
        val existingHistory = (tutorMessagesState.value as? StreamUiState.Success)?.data.orEmpty()

        viewModelScope.launch {
            _tutorReplyState.value = TutorReplyState.Thinking
            val saveUserResult = repository.saveTutorMessage(
                userId = currentUserId,
                role = "user",
                subject = currentSubject,
                text = cleanQuestion,
                hasAttachment = attachedImage != null,
            )
            saveUserResult.onFailure {
                _snackbarMessage.value = "تعذر حفظ سؤالك، سيتم محاولة الإجابة رغم ذلك."
            }

            try {
                val reply = aiService.streamTutorReply(
                    historyMessages = existingHistory,
                    userQuestion = cleanQuestion,
                    subject = currentSubject,
                    attachedImage = attachedImage,
                    onChunk = { partial ->
                        _tutorReplyState.value = TutorReplyState.Streaming(partial)
                    },
                )
                if (reply.isNotBlank()) {
                    repository.saveTutorMessage(
                        userId = currentUserId,
                        role = "model",
                        subject = currentSubject,
                        text = reply,
                        hasAttachment = false,
                    ).onFailure {
                        _snackbarMessage.value = "تم الرد لكن تعذر حفظ الإجابة في السجل."
                    }
                    _tutorReplyState.value = TutorReplyState.Idle
                } else {
                    _tutorReplyState.value = TutorReplyState.Error("لم يصل رد من المدرس الذكي، حاول مجدداً.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Tutor AI timed out", e)
                _tutorReplyState.value = TutorReplyState.Error("انتهى وقت الانتظار، يرجى إعادة المحاولة.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Tutor AI failed", e)
                _tutorReplyState.value = TutorReplyState.Error(
                    e.localizedMessage ?: "حدث خطأ أثناء الاتصال بالمدرس الذكي."
                )
            }
        }
    }

    fun clearTutorChat() {
        viewModelScope.launch {
            repository.clearTutorMessages(currentUserId)
                .onSuccess { _snackbarMessage.value = "تم مسح سجل المحادثة." }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "تعذر مسح المحادثة." }
        }
    }

    fun toggleSessionCompleted(session: ScheduleSession) {
        viewModelScope.launch {
            repository.toggleSessionCompleted(currentUserId, session.id, !session.completed)
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "تعذر تحديث حالة الحصة." }
        }
    }

    fun addSession(
        day: StudyDay,
        timeSlot: String,
        subject: PrepSubject,
        topic: String,
        focusNote: String,
        durationMinutes: Int,
    ) {
        viewModelScope.launch {
            repository.addSession(
                userId = currentUserId,
                day = day,
                timeSlot = timeSlot,
                subject = subject,
                topic = topic,
                focusNote = focusNote,
                durationMinutes = durationMinutes,
            ).onSuccess {
                _snackbarMessage.value = "تمت إضافة الحصة إلى جدولك."
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "تعذر إضافة الحصة."
            }
        }
    }

    fun updateSession(
        sessionId: String,
        day: StudyDay,
        timeSlot: String,
        subject: PrepSubject,
        topic: String,
        focusNote: String,
        durationMinutes: Int,
        completed: Boolean,
    ) {
        viewModelScope.launch {
            repository.updateSession(
                userId = currentUserId,
                sessionId = sessionId,
                day = day,
                timeSlot = timeSlot,
                subject = subject,
                topic = topic,
                focusNote = focusNote,
                durationMinutes = durationMinutes,
                completed = completed,
            ).onSuccess {
                _snackbarMessage.value = "تم تحديث الحصة بنجاح."
            }.onFailure {
                _snackbarMessage.value = it.localizedMessage ?: "تعذر تحديث الحصة."
            }
        }
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            repository.deleteSession(currentUserId, sessionId)
                .onSuccess { _snackbarMessage.value = "تم حذف الحصة." }
                .onFailure { _snackbarMessage.value = it.localizedMessage ?: "تعذر حذف الحصة." }
        }
    }

    fun restoreDefaultWeeklySchedule() {
        viewModelScope.launch {
            _scheduleGenState.value = ScheduleGenState.Generating
            repository.replaceWeeklySchedule(currentUserId, DefaultWeeklySchedule.buildPrep3Term1Plan())
                .onSuccess {
                    _scheduleGenState.value = ScheduleGenState.Idle
                    _snackbarMessage.value = "تمت استعادة الجدول الأسبوعي المتوازن."
                }
                .onFailure {
                    _scheduleGenState.value = ScheduleGenState.Error(it.localizedMessage ?: "تعذر استعادة الجدول.")
                }
        }
    }

    fun generateSmartWeeklySchedule(dailyHours: Int, prioritySubject: PrepSubject?) {
        viewModelScope.launch {
            _scheduleGenState.value = ScheduleGenState.Generating
            try {
                val items = aiService.generateWeeklySchedule(dailyHours, prioritySubject)
                if (items.isEmpty()) {
                    _scheduleGenState.value = ScheduleGenState.Error("لم يتم إنشاء حصص صالحة، يرجى المحاولة مجدداً.")
                    return@launch
                }
                repository.updateDailyHours(
                    currentUserId,
                    dailyHours,
                    prioritySubject?.code.orEmpty()
                )
                repository.replaceWeeklySchedule(currentUserId, items)
                    .onSuccess {
                        _scheduleGenState.value = ScheduleGenState.Idle
                        _snackbarMessage.value = "تم إنشاء جدولك الأسبوعي الذكي بنجاح!"
                    }
                    .onFailure {
                        _scheduleGenState.value = ScheduleGenState.Error(
                            it.localizedMessage ?: "تعذر حفظ الجدول الجديد."
                        )
                    }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Schedule AI timed out", e)
                _scheduleGenState.value = ScheduleGenState.Error("انتهى وقت إنشاء الجدول، حاول مجدداً.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Schedule AI failed", e)
                _scheduleGenState.value = ScheduleGenState.Error(
                    e.localizedMessage ?: "تعذر توليد الجدول الذكي حالياً."
                )
            }
        }
    }

    fun clearScheduleGenError() {
        if (_scheduleGenState.value is ScheduleGenState.Error) {
            _scheduleGenState.value = ScheduleGenState.Idle
        }
    }

    fun generateQuiz(subject: PrepSubject, topicHint: String) {
        viewModelScope.launch {
            _quizState.value = QuizUiState.Generating
            try {
                val quiz = aiService.generateQuickQuiz(subject, topicHint)
                if (quiz.questions.isEmpty()) {
                    _quizState.value = QuizUiState.Error("لم تُرجع الخدمة أسئلة، يرجى المحاولة مجدداً.")
                } else {
                    _quizState.value = QuizUiState.Ready(quiz = quiz)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Quiz AI timed out", e)
                _quizState.value = QuizUiState.Error("انتهى وقت إعداد الاختبار، حاول مجدداً.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Quiz AI failed", e)
                _quizState.value = QuizUiState.Error(
                    e.localizedMessage ?: "تعذر إنشاء الاختبار حالياً."
                )
            }
        }
    }

    fun selectQuizOption(optionIndex: Int) {
        val state = _quizState.value as? QuizUiState.Ready ?: return
        if (state.selectedOptionIndex != null || state.finished) return
        val currentQuestion = state.quiz.questions[state.currentIndex]
        val isCorrect = optionIndex == currentQuestion.correctIndex
        _quizState.value = state.copy(
            selectedOptionIndex = optionIndex,
            correctCount = if (isCorrect) state.correctCount + 1 else state.correctCount,
        )
    }

    fun nextQuizQuestion() {
        val state = _quizState.value as? QuizUiState.Ready ?: return
        if (state.selectedOptionIndex == null) return
        if (state.currentIndex < state.quiz.questions.lastIndex) {
            _quizState.value = state.copy(
                currentIndex = state.currentIndex + 1,
                selectedOptionIndex = null,
            )
        } else {
            val finishedState = state.copy(finished = true)
            _quizState.value = finishedState
            if (!state.saved) {
                viewModelScope.launch {
                    repository.saveQuizAttempt(
                        userId = currentUserId,
                        subject = state.quiz.subject,
                        topic = state.quiz.topic,
                        score = finishedState.correctCount,
                        totalQuestions = state.quiz.questions.size,
                    ).onSuccess {
                        val latest = _quizState.value as? QuizUiState.Ready
                        if (latest != null && latest.finished) {
                            _quizState.value = latest.copy(saved = true)
                        }
                        _snackbarMessage.value = "تم حفظ نتيجتك في سجل الاختبارات!"
                    }.onFailure {
                        _snackbarMessage.value = "تعذر حفظ نتيجة الاختبار."
                    }
                }
            }
        }
    }

    fun resetQuiz() {
        _quizState.value = QuizUiState.Idle
    }

    fun selectWhiteboardSubject(subject: PrepSubject) {
        _whiteboardSubject.value = subject
    }

    fun updateWhiteboardTopicDraft(topic: String) {
        _whiteboardTopicDraft.value = topic.take(140)
    }

    fun openWhiteboardForLesson(subject: PrepSubject, topic: String, autoStart: Boolean = true) {
        _whiteboardSubject.value = subject
        _whiteboardTopicDraft.value = topic.take(140)
        if (autoStart) {
            generateWhiteboardLesson(subject, topic)
        } else {
            _whiteboardState.value = WhiteboardUiState.Idle
        }
    }

    fun generateWhiteboardLesson(subject: PrepSubject, topic: String) {
        val cleanTopic = topic.trim().ifEmpty { subject.sampleUnits.firstOrNull() ?: subject.arabicName }
        _whiteboardSubject.value = subject
        _whiteboardTopicDraft.value = cleanTopic
        viewModelScope.launch {
            _whiteboardState.value = WhiteboardUiState.Generating
            try {
                val lesson = aiService.generateWhiteboardLesson(subject, cleanTopic)
                if (lesson.steps.isEmpty()) {
                    _whiteboardState.value = WhiteboardUiState.Error("لم يتم إنشاء خطوات السبورة، حاول مجدداً.")
                } else {
                    _whiteboardState.value = WhiteboardUiState.Ready(lesson = lesson)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Whiteboard AI timed out", e)
                _whiteboardState.value = WhiteboardUiState.Error("انتهى وقت تجهيز السبورة، يرجى إعادة المحاولة.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Whiteboard AI failed", e)
                _whiteboardState.value = WhiteboardUiState.Error(
                    e.localizedMessage ?: "تعذر تجهيز شرح السبورة حالياً."
                )
            }
        }
    }

    fun selectBoardStep(index: Int) {
        val ready = _whiteboardState.value as? WhiteboardUiState.Ready ?: return
        val maxIndex = ready.lesson.steps.size // Last index = Review Question slide
        _whiteboardState.value = ready.copy(
            currentStepIndex = index.coerceIn(0, maxIndex),
            showReviewAnswer = false,
        )
    }

    fun nextBoardStep() {
        val ready = _whiteboardState.value as? WhiteboardUiState.Ready ?: return
        selectBoardStep(ready.currentStepIndex + 1)
    }

    fun prevBoardStep() {
        val ready = _whiteboardState.value as? WhiteboardUiState.Ready ?: return
        selectBoardStep(ready.currentStepIndex - 1)
    }

    fun toggleBoardReviewAnswer() {
        val ready = _whiteboardState.value as? WhiteboardUiState.Ready ?: return
        _whiteboardState.value = ready.copy(showReviewAnswer = !ready.showReviewAnswer)
    }

    fun resetWhiteboard() {
        _whiteboardState.value = WhiteboardUiState.Idle
    }
}
