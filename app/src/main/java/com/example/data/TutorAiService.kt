package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "TutorAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private const val TUTOR_SYSTEM_PROMPT = """
أنت "أستاذي"، مدرس خاص مصري خبير وودود لجميع مواد الصف الثالث الإعدادي (الشهادة الإعدادية) الترم الأول 2027 في مصر.
المواد التي تشرحها بدقة:
1. اللغة العربية (النحو: المنادى، البدل، المدح والذم، الممنوع من الصرف، قصة طموح جارية، القراءة، النصوص).
2. الرياضيات (الجبر والإحصاء، حساب المثلثات، الهندسة التحليلية).
3. العلوم (الحركة في اتجاه واحد، التمثيل البياني للحركة، الكميات القياسية والمتجهة، المرايا والعدسات، الكون، الانقسام الخلوي والتكاثر).
4. الدراسات الاجتماعية (الجغرافيا: قارات العالم والتضاريس والأقاليم المناخية والسلالات والسكان؛ التاريخ: مصر العثمانية، الحملة الفرنسية، محمد علي، خلفاء محمد علي والحركة الوطنية).
5. اللغة الإنجليزية (New Hello! Prep 3 Term 1 grammar, vocabulary, reading, writing, and dialogues).
6. الحاسب الآلي والتربية الدينية.

أسلوبك التعليمي:
- اشرح بأسلوب عربي واضح وبسيط ومشجع، مع نقاط منظمة وخطوات حل مرقمة في مسائل الرياضيات والعلوم.
- أضف مثالاً عملياً أو سؤالاً سريعاً للتأكد من فهم الطالب في نهاية الشرح عند الحاجة.
- عند شرح اللغة الإنجليزية، اكتب الأمثلة بالإنجليزية مع شرح القاعدة بالعربية.
- إذا أرفق الطالب صورة لسؤال، اقرأها بدقة ثم اشرح خطوات الحل بالكامل.
"""

class TutorAiService {

    private fun createTutorModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(TUTOR_SYSTEM_PROMPT) },
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryTutorModel by lazy {
        createTutorModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackTutorModel by lazy {
        createTutorModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val quizSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "topic" to Schema.string(description = "Arabic title of the quiz topic"),
                "questions" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "question" to Schema.string(description = "Clear exam-style question"),
                            "options" to Schema.array(
                                items = Schema.string(),
                                description = "Exactly 4 short answer choices"
                            ),
                            "correctIndex" to Schema.integer(description = "Zero-based index (0 to 3) of the correct option"),
                            "explanation" to Schema.string(description = "Brief clear Arabic explanation of why the answer is right"),
                        )
                    ),
                    description = "Exactly 5 multiple choice questions"
                )
            )
        )
    }

    private fun createQuizModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(TUTOR_SYSTEM_PROMPT) },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = quizSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryQuizModel by lazy {
        createQuizModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackQuizModel by lazy {
        createQuizModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val scheduleSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "sessions" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "dayOfWeek" to Schema.enumeration(
                                values = StudyDay.entries.map { it.code },
                                description = "Day of week code"
                            ),
                            "timeSlot" to Schema.string(description = "Arabic time range like 04:00 م - 05:00 م"),
                            "subject" to Schema.enumeration(
                                values = PrepSubject.entries.map { it.code },
                                description = "Prep 3 subject code"
                            ),
                            "topic" to Schema.string(description = "Specific Prep 3 Term 1 2027 lesson or unit title in Arabic"),
                            "focusNote" to Schema.string(description = "Short actionable study tip in Arabic"),
                            "durationMinutes" to Schema.integer(description = "Duration in minutes between 30 and 90"),
                        )
                    ),
                    description = "Balanced weekly revision sessions covering all 7 days (Saturday to Friday), 18 to 21 items total"
                )
            )
        )
    }

    private fun createScheduleModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(TUTOR_SYSTEM_PROMPT) },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = scheduleSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryScheduleModel by lazy {
        createScheduleModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackScheduleModel by lazy {
        createScheduleModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamTutorReply(
        historyMessages: List<TutorMessage>,
        userQuestion: String,
        subject: TutorSubject,
        attachedImage: Bitmap?,
        onChunk: (String) -> Unit,
    ): String {
        val recentHistory = historyMessages.takeLast(10).map { msg ->
            content(if (msg.role == "model") "model" else "user") {
                text(msg.text)
            }
        }

        val subjectHint = if (subject == TutorSubject.GENERAL) {
            "المادة: سؤال عام في منهج الصف الثالث الإعدادي الترم الأول 2027."
        } else {
            "المادة المحددة: ${subject.arabicName} (الصف الثالث الإعدادي الترم الأول 2027)."
        }

        val userPromptContent: Content = content("user") {
            if (attachedImage != null) {
                image(attachedImage)
            }
            text("$subjectHint\nسؤال الطالب: $userQuestion")
        }

        return runWithFallback(primaryTutorModel, fallbackTutorModel) { model ->
            val chat = model.startChat(history = recentHistory)
            val accumulated = StringBuilder()
            chat.sendMessageStream(userPromptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }

    suspend fun generateQuickQuiz(
        subject: PrepSubject,
        topicHint: String,
    ): GeneratedQuiz {
        val topicClause = if (topicHint.isNotBlank()) {
            "ركز على درس: $topicHint"
        } else {
            "اختر أسئلة شاملة ومتنوعة من منهج الترم الأول 2027 لمادة ${subject.arabicName}"
        }
        val prompt = """
            أنشئ اختباراً سريعاً من 5 أسئلة اختيار من متعدد بمستوى امتحانات الشهادة الإعدادية المصرية الترم الأول 2027 لمادة: ${subject.arabicName}.
            $topicClause.
            كل سؤال يجب أن يحتوي على 4 اختيارات واضحة وإجابة واحدة صحيحة وشرح مختصر لسبب صحة الإجابة.
        """.trimIndent()

        val jsonText = runWithFallback(primaryQuizModel, fallbackQuizModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        val root = JSONObject(jsonText)
        val topic = root.optString("topic", subject.arabicName).ifBlank { subject.arabicName }
        val questionsArray = root.getJSONArray("questions")
        val questions = buildList {
            for (i in 0 until questionsArray.length()) {
                val obj = questionsArray.getJSONObject(i)
                val optsArray = obj.getJSONArray("options")
                val opts = (0 until optsArray.length()).map { optsArray.getString(it) }
                if (opts.size >= 2) {
                    val correctIdx = obj.optInt("correctIndex", 0).coerceIn(0, opts.lastIndex)
                    add(
                        QuizQuestion(
                            question = obj.getString("question"),
                            options = opts,
                            correctIndex = correctIdx,
                            explanation = obj.optString("explanation", "")
                        )
                    )
                }
            }
        }
        return GeneratedQuiz(subject = subject, topic = topic, questions = questions)
    }

    private val whiteboardSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "lessonTitle" to Schema.string(description = "Clear concise Arabic title for the whiteboard lesson"),
                "steps" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "stepTitle" to Schema.string(description = "Short numbered board heading in Arabic"),
                            "boardLines" to Schema.array(
                                items = Schema.string(),
                                description = "3 to 5 crisp short bullet lines, rules, or equation steps to write directly on the chalkboard"
                            ),
                            "highlightFormula" to Schema.string(description = "One key rule, definition, or formula to highlight in a box on the board"),
                            "teacherSpeech" to Schema.string(description = "Warm natural Arabic explanation (2-4 sentences) spoken aloud by the teacher while presenting this step"),
                            "examTip" to Schema.string(description = "One short practical exam tip or common pitfall for Prep 3 exams"),
                        )
                    ),
                    description = "4 to 6 sequential whiteboard teaching slides"
                ),
                "reviewQuestion" to Schema.string(description = "One sharp end-of-lesson revision question in exam style"),
                "reviewAnswer" to Schema.string(description = "Clear concise model answer for the revision question"),
            )
        )
    }

    private fun createWhiteboardModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(TUTOR_SYSTEM_PROMPT) },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = whiteboardSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryWhiteboardModel by lazy {
        createWhiteboardModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackWhiteboardModel by lazy {
        createWhiteboardModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    suspend fun generateWhiteboardLesson(
        subject: PrepSubject,
        topic: String,
    ): WhiteboardLesson {
        val cleanTopic = topic.trim().ifEmpty { subject.sampleUnits.firstOrNull() ?: subject.arabicName }
        val prompt = """
            أنت معلم مصري تشرح على السبورة الذكية لطالب في الصف الثالث الإعدادي الترم الأول 2027.
            المادة: ${subject.arabicName}
            الدرس المطلوب شرحه: $cleanTopic

            قسّم الشرح إلى 5 شرائح سبورة متسلسلة ومنظمة:
            - الشريحة الأولى: التمهيد والمفهوم الأساسي.
            - الشرائح الوسطى: القواعد أو القوانين أو الأفكار الرئيسية مع أمثلة محلولة مختصرة جداً تناسب الكتابة على السبورة.
            - الشريحة الأخيرة: ملخص سريع وأهم نقاط الامتحان.

            اكتب أسطر السبورة (boardLines) قصيرة وواضحة جداً كأنها مكتوبة بخط الطباشير على السبورة.
            واكتب كلام المعلم (teacherSpeech) بأسلوب عربي مشجع وسلس ومناسب للقراءة الصوتية.
            عند شرح اللغة الإنجليزية، اكتب الأمثلة بالإنجليزية في السبورة والشرح بالعربية.
        """.trimIndent()

        val jsonText = runWithFallback(primaryWhiteboardModel, fallbackWhiteboardModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        val root = JSONObject(jsonText)
        val lessonTitle = root.optString("lessonTitle", cleanTopic).ifBlank { cleanTopic }
        val stepsArray = root.getJSONArray("steps")
        val steps = buildList {
            for (i in 0 until stepsArray.length()) {
                val obj = stepsArray.getJSONObject(i)
                val linesArr = obj.optJSONArray("boardLines")
                val lines = if (linesArr != null) {
                    (0 until linesArr.length()).map { linesArr.getString(it) }.filter { it.isNotBlank() }
                } else {
                    emptyList()
                }
                add(
                    WhiteboardStep(
                        stepTitle = obj.optString("stepTitle", "الخطوة ${i + 1}"),
                        boardLines = lines,
                        highlightFormula = obj.optString("highlightFormula", ""),
                        teacherSpeech = obj.optString("teacherSpeech", ""),
                        examTip = obj.optString("examTip", ""),
                    )
                )
            }
        }
        return WhiteboardLesson(
            subject = subject,
            lessonTitle = lessonTitle,
            steps = steps,
            reviewQuestion = root.optString("reviewQuestion", ""),
            reviewAnswer = root.optString("reviewAnswer", ""),
        )
    }

    suspend fun generateWeeklySchedule(
        dailyHours: Int,
        prioritySubject: PrepSubject?,
    ): List<GeneratedScheduleItem> {
        val priorityText = if (prioritySubject != null) {
            "أعطِ أولوية وحصصاً إضافية لمادة ${prioritySubject.arabicName} لأن الطالب يريد تقويتها."
        } else {
            "وزّع الوقت بتوازن عادل بين جميع المواد الأساسية."
        }
        val sessionsPerDay = if (dailyHours >= 4) 3 else 3
        val duration = when {
            dailyHours <= 2 -> 40
            dailyHours == 3 -> 55
            else -> 65
        }
        val prompt = """
            أنشئ جدول مراجعة أسبوعي منظم لجميع أيام الأسبوع من السبت (SATURDAY) حتى الجمعة (FRIDAY) لطالب الصف الثالث الإعدادي الترم الأول 2027 في مصر.
            عدد ساعات المذاكرة اليومية المستهدفة: $dailyHours ساعات يومياً (حوالي $sessionsPerDay حصص يومياً، مدة كل حصة قريبة من $duration دقيقة).
            يجب تغطية المواد الأساسية: اللغة العربية (ARABIC)، الرياضيات (MATH)، العلوم (SCIENCE)، الدراسات الاجتماعية (SOCIAL_STUDIES)، اللغة الإنجليزية (ENGLISH)، بالإضافة لحصص خفيفة للحاسب الآلي والتربية الدينية (ICT_RELIGION).
            $priorityText
            اكتب عناوين الدروس من المنهج الحقيقي للترم الأول مع نصيحة تطبيقية قصيرة لكل حصة.
            اجعل الجمعة للمراجعة الشاملة وحل الامتحانات التجريبية.
        """.trimIndent()

        val jsonText = runWithFallback(primaryScheduleModel, fallbackScheduleModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        val root = JSONObject(jsonText)
        val sessionsArray = root.getJSONArray("sessions")
        return buildList {
            for (i in 0 until sessionsArray.length()) {
                val obj = sessionsArray.getJSONObject(i)
                val day = StudyDay.fromCode(obj.optString("dayOfWeek", "SATURDAY"))
                val subject = PrepSubject.fromCode(obj.optString("subject", "ARABIC"))
                val timeSlot = obj.optString("timeSlot", "04:00 م - 05:00 م").take(40)
                val topic = obj.optString("topic", subject.arabicName).take(140)
                val note = obj.optString("focusNote", "").take(300)
                val mins = obj.optInt("durationMinutes", duration).coerceIn(15, 180)
                add(
                    GeneratedScheduleItem(
                        day = day,
                        timeSlot = timeSlot,
                        subject = subject,
                        topic = topic,
                        focusNote = note,
                        durationMinutes = mins,
                    )
                )
            }
        }
    }
}
