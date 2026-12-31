package com.example.data

import androidx.annotation.Keep
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.theme.AcademicTeal
import com.example.ui.theme.AcademicTealSoft
import com.example.ui.theme.SubjectArabicColor
import com.example.ui.theme.SubjectArabicSoft
import com.example.ui.theme.SubjectEnglishColor
import com.example.ui.theme.SubjectEnglishSoft
import com.example.ui.theme.SubjectIctColor
import com.example.ui.theme.SubjectIctSoft
import com.example.ui.theme.SubjectMathColor
import com.example.ui.theme.SubjectMathSoft
import com.example.ui.theme.SubjectScienceColor
import com.example.ui.theme.SubjectScienceSoft
import com.example.ui.theme.SubjectSocialColor
import com.example.ui.theme.SubjectSocialSoft
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Calendar

enum class StudyDay(val code: String, val arabicName: String, val shortName: String, val order: Int) {
    SATURDAY("SATURDAY", "السبت", "السبت", 0),
    SUNDAY("SUNDAY", "الأحد", "الأحد", 1),
    MONDAY("MONDAY", "الاثنين", "الاثنين", 2),
    TUESDAY("TUESDAY", "الثلاثاء", "الثلاثاء", 3),
    WEDNESDAY("WEDNESDAY", "الأربعاء", "الأربعاء", 4),
    THURSDAY("THURSDAY", "الخميس", "الخميس", 5),
    FRIDAY("FRIDAY", "الجمعة", "الجمعة", 6);

    companion object {
        fun fromCode(raw: String): StudyDay =
            entries.firstOrNull { it.code == raw } ?: SATURDAY

        fun today(): StudyDay = when (Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) {
            Calendar.SATURDAY -> SATURDAY
            Calendar.SUNDAY -> SUNDAY
            Calendar.MONDAY -> MONDAY
            Calendar.TUESDAY -> TUESDAY
            Calendar.WEDNESDAY -> WEDNESDAY
            Calendar.THURSDAY -> THURSDAY
            else -> FRIDAY
        }
    }
}

enum class PrepSubject(
    val code: String,
    val arabicName: String,
    val shortName: String,
    val color: Color,
    val softColor: Color,
    val icon: ImageVector,
    val sampleUnits: List<String>,
    val starterPrompt: String,
) {
    ARABIC(
        code = "ARABIC",
        arabicName = "اللغة العربية",
        shortName = "العربي",
        color = SubjectArabicColor,
        softColor = SubjectArabicSoft,
        icon = Icons.Rounded.AutoStories,
        sampleUnits = listOf("النحو: المنادى والبدل", "النحو: المدح والذم والممنوع من الصرف", "القصة: طموح جارية", "النصوص: عباد الرحمن وكن جميلاً"),
        starterPrompt = "اشرح لي درس المنادى وأنواعه مع أمثلة وإعراب مبسط للصف الثالث الإعدادي الترم الأول"
    ),
    MATH(
        code = "MATH",
        arabicName = "الرياضيات",
        shortName = "الرياضيات",
        color = SubjectMathColor,
        softColor = SubjectMathSoft,
        icon = Icons.Rounded.Calculate,
        sampleUnits = listOf("الجبر: العلاقات والدوال", "الجبر: النسبة والتناسب والتغير", "حساب المثلثات: النسب المثلثية", "الهندسة التحليلية: البعد والميل"),
        starterPrompt = "اشرح لي النسب المثلثية للزوايا الخاصة (30، 45، 60) وطريقة حل مسائلها خطوة بخطوة"
    ),
    SCIENCE(
        code = "SCIENCE",
        arabicName = "العلوم",
        shortName = "العلوم",
        color = SubjectScienceColor,
        softColor = SubjectScienceSoft,
        icon = Icons.Rounded.Science,
        sampleUnits = listOf("الحركة في اتجاه واحد", "التمثيل البياني للحركة", "المرايا والعدسات", "الكون والانقسام الخلوي والتكاثر"),
        starterPrompt = "اشرح لي الفرق بين المرايا المقعرة والعدسات المحدبة وحالات تكوّن الصور بسهولة"
    ),
    SOCIAL_STUDIES(
        code = "SOCIAL_STUDIES",
        arabicName = "الدراسات الاجتماعية",
        shortName = "الدراسات",
        color = SubjectSocialColor,
        softColor = SubjectSocialSoft,
        icon = Icons.Rounded.Public,
        sampleUnits = listOf("جغرافيا: قارات العالم والتضاريس", "جغرافيا: السلالات وتوزيع السكان", "تاريخ: مصر العثمانية والحملة الفرنسية", "تاريخ: محمد علي والحركة الوطنية"),
        starterPrompt = "لخص لي أهم نتائج الحملة الفرنسية على مصر بأسلوب سهل الحفظ للامتحان"
    ),
    ENGLISH(
        code = "ENGLISH",
        arabicName = "اللغة الإنجليزية",
        shortName = "الإنجليزي",
        color = SubjectEnglishColor,
        softColor = SubjectEnglishSoft,
        icon = Icons.Rounded.Translate,
        sampleUnits = listOf("Unit 1 & 2: Around Town & Shopping", "Unit 3: My Community (Be going to)", "Unit 4: Have you ever travelled?", "Unit 5 & 6: Young Role Models & Stress"),
        starterPrompt = "Explain the difference between Present Perfect and Past Simple for Prep 3 Term 1 with Arabic notes and examples"
    ),
    ICT_RELIGION(
        code = "ICT_RELIGION",
        arabicName = "الحاسب الآلي والتربية الدينية",
        shortName = "الحاسب والدين",
        color = SubjectIctColor,
        softColor = SubjectIctSoft,
        icon = Icons.Rounded.Computer,
        sampleUnits = listOf("الحاسب: حل المشكلات وخرائط التدفق", "الحاسب: مقدمة في VB.NET", "الدين: سورة المؤمنون وأحكام التجويد", "الدين: قصة الإسلام في مواجهة التحديات"),
        starterPrompt = "اشرح لي خطوات حل المشكلات وقواعد رسم خرائط التدفق في منهج الحاسب الآلي للصف الثالث الإعدادي"
    );

    companion object {
        fun fromCode(raw: String): PrepSubject =
            entries.firstOrNull { it.code == raw } ?: ARABIC
    }
}

enum class TutorSubject(
    val code: String,
    val arabicName: String,
    val color: Color,
    val softColor: Color,
    val icon: ImageVector,
) {
    GENERAL("GENERAL", "الكل", AcademicTeal, AcademicTealSoft, Icons.Rounded.School),
    ARABIC("ARABIC", "العربي", SubjectArabicColor, SubjectArabicSoft, Icons.Rounded.AutoStories),
    MATH("MATH", "الرياضيات", SubjectMathColor, SubjectMathSoft, Icons.Rounded.Calculate),
    SCIENCE("SCIENCE", "العلوم", SubjectScienceColor, SubjectScienceSoft, Icons.Rounded.Science),
    SOCIAL_STUDIES("SOCIAL_STUDIES", "الدراسات", SubjectSocialColor, SubjectSocialSoft, Icons.Rounded.Public),
    ENGLISH("ENGLISH", "الإنجليزي", SubjectEnglishColor, SubjectEnglishSoft, Icons.Rounded.Translate),
    ICT_RELIGION("ICT_RELIGION", "الحاسب والدين", SubjectIctColor, SubjectIctSoft, Icons.Rounded.Computer);

    fun toPrepSubjectOrNull(): PrepSubject? =
        if (this == GENERAL) null else PrepSubject.fromCode(code)

    companion object {
        fun fromCode(raw: String): TutorSubject =
            entries.firstOrNull { it.code == raw } ?: GENERAL

        fun fromPrepSubject(subject: PrepSubject): TutorSubject =
            entries.firstOrNull { it.code == subject.code } ?: GENERAL
    }
}

@Keep
@IgnoreExtraProperties
data class StudentProfile(
    val userId: String = "",
    val displayName: String = "طالب متفوق",
    val termTitle: String = "الترم الأول 2027",
    val dailyStudyHours: Long = 3L,
    val streakDays: Long = 1L,
    val totalCompletedSessions: Long = 0L,
    val preferredSubject: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ScheduleSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dayOfWeek: String = StudyDay.SATURDAY.code,
    val dayOrder: Long = 0L,
    val timeSlot: String = "",
    val subject: String = PrepSubject.ARABIC.code,
    val topic: String = "",
    val focusNote: String = "",
    val durationMinutes: Long = 60L,
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun studyDay(): StudyDay = StudyDay.fromCode(dayOfWeek)
    fun prepSubject(): PrepSubject = PrepSubject.fromCode(subject)
}

@Keep
@IgnoreExtraProperties
data class TutorMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val subject: String = TutorSubject.GENERAL.code,
    val text: String = "",
    val hasAttachment: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun tutorSubject(): TutorSubject = TutorSubject.fromCode(subject)
}

@Keep
@IgnoreExtraProperties
data class QuizAttempt(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = PrepSubject.ARABIC.code,
    val topic: String = "",
    val score: Long = 0L,
    val totalQuestions: Long = 5L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun prepSubject(): PrepSubject = PrepSubject.fromCode(subject)
    fun percentage(): Int = if (totalQuestions > 0L) ((score * 100L) / totalQuestions).toInt() else 0
}

data class QuizQuestion(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
)

data class GeneratedQuiz(
    val subject: PrepSubject,
    val topic: String,
    val questions: List<QuizQuestion>,
)

data class GeneratedScheduleItem(
    val day: StudyDay,
    val timeSlot: String,
    val subject: PrepSubject,
    val topic: String,
    val focusNote: String,
    val durationMinutes: Int,
)

data class WhiteboardStep(
    val stepTitle: String,
    val boardLines: List<String>,
    val highlightFormula: String,
    val teacherSpeech: String,
    val examTip: String,
)

data class WhiteboardLesson(
    val subject: PrepSubject,
    val lessonTitle: String,
    val steps: List<WhiteboardStep>,
    val reviewQuestion: String,
    val reviewAnswer: String,
)

object DefaultWeeklySchedule {
    fun buildPrep3Term1Plan(): List<GeneratedScheduleItem> = listOf(
        // السبت (Saturday)
        GeneratedScheduleItem(StudyDay.SATURDAY, "04:00 م - 05:00 م", PrepSubject.ARABIC, "النحو: المنادى وأنواعه وإعرابه", "حل 10 تدريبات إعراب واستخراج من امتحانات المحافظات", 60),
        GeneratedScheduleItem(StudyDay.SATURDAY, "05:15 م - 06:15 م", PrepSubject.MATH, "الجبر: حاصل الضرب الديكارتي والعلاقات", "مراجعة التمثيل بالمخطط السهمي والبياني", 60),
        GeneratedScheduleItem(StudyDay.SATURDAY, "07:00 م - 07:45 م", PrepSubject.ENGLISH, "Unit 1: Around Town — Vocabulary & Prepositions", "حفظ الكلمات الأساسية وحل أسئلة المحادثة", 45),

        // الأحد (Sunday)
        GeneratedScheduleItem(StudyDay.SUNDAY, "04:00 م - 05:00 م", PrepSubject.SCIENCE, "الوحدة الأولى: الحركة في اتجاه واحد والسرعة", "مراجعة قوانين السرعة المتوسطة والنسبية مع مسألتين", 60),
        GeneratedScheduleItem(StudyDay.SUNDAY, "05:15 م - 06:15 م", PrepSubject.SOCIAL_STUDIES, "جغرافيا: قارات العالم (الموقع والمساحة)", "تطبيق عملي على خريطة العالم الصماء", 60),
        GeneratedScheduleItem(StudyDay.SUNDAY, "07:00 م - 07:45 م", PrepSubject.ARABIC, "قصة طموح جارية: الفصول الأولى (1 - 3)", "تحديد الشخصيات والأحداث والمواقف المهمة", 45),

        // الاثنين (Monday)
        GeneratedScheduleItem(StudyDay.MONDAY, "04:00 م - 05:00 م", PrepSubject.MATH, "حساب المثلثات: النسب المثلثية للزاوية الحادة", "حفظ قيم (جا، جتا، ظا) للزوايا 30، 45، 60", 60),
        GeneratedScheduleItem(StudyDay.MONDAY, "05:15 م - 06:15 م", PrepSubject.ENGLISH, "Unit 2 & 3: Comparatives & Going to", "مراجعة قواعد المقارنة وحل سؤال Rewrite / Correct", 60),
        GeneratedScheduleItem(StudyDay.MONDAY, "07:00 م - 07:45 م", PrepSubject.SOCIAL_STUDIES, "تاريخ: مصر بين المماليك والعثمانيين", "مقارنة معركتي مرج دابق والريدانية والنتائج", 45),

        // الثلاثاء (Tuesday)
        GeneratedScheduleItem(StudyDay.TUESDAY, "04:00 م - 05:00 م", PrepSubject.SCIENCE, "الوحدة الثانية: المرايا الكرية والمستوية", "رسم مسارات الأشعة وحالات تكوّن الصور", 60),
        GeneratedScheduleItem(StudyDay.TUESDAY, "05:15 م - 06:15 م", PrepSubject.ARABIC, "النحو: البدل وأنواعه + نصوص: عباد الرحمن", "استخراج مواطن الجمال وتطبيق على البدل المطابق", 60),
        GeneratedScheduleItem(StudyDay.TUESDAY, "07:00 م - 07:45 م", PrepSubject.ICT_RELIGION, "الحاسب: خطوات حل المشكلات وخرائط التدفق", "رسم خريطة تدفق لجمع عددين والمقارنة بينهما", 45),

        // الأربعاء (Wednesday)
        GeneratedScheduleItem(StudyDay.WEDNESDAY, "04:00 م - 05:00 م", PrepSubject.MATH, "الهندسة التحليلية: البعد بين نقطتين ومنتصف قطعة", "حل مسائل إثبات المثلث ومتوازي الأضلاع", 60),
        GeneratedScheduleItem(StudyDay.WEDNESDAY, "05:15 م - 06:15 م", PrepSubject.SOCIAL_STUDIES, "جغرافيا: تضاريس العالم والمناخ والنبات", "ربط الأنهار والسهول بكل قارة وتحديد الأقاليم", 60),
        GeneratedScheduleItem(StudyDay.WEDNESDAY, "07:00 م - 07:45 م", PrepSubject.ENGLISH, "Unit 4: Present Perfect (Have you ever...?)", "التدريب على كتابة فقرة قصيرة من 110 كلمات", 45),

        // الخميس (Thursday)
        GeneratedScheduleItem(StudyDay.THURSDAY, "04:00 م - 05:00 م", PrepSubject.SCIENCE, "العدسات + الكون والانقسام الخلوي", "مقارنة الانقسام الميتوزي والميوزي والعدسة المحدبة", 60),
        GeneratedScheduleItem(StudyDay.THURSDAY, "05:15 م - 06:15 م", PrepSubject.SOCIAL_STUDIES, "تاريخ: الحملة الفرنسية ومحمد علي باشا", "خط زمني للأحداث وأهم أعمال بناء الدولة الحديثة", 60),
        GeneratedScheduleItem(StudyDay.THURSDAY, "07:00 م - 07:45 م", PrepSubject.ARABIC, "النحو: المدح والذم والممنوع من الصرف", "التدريب على أسئلة الاختيار والاستخراج الوزارية", 45),

        // الجمعة (Friday)
        GeneratedScheduleItem(StudyDay.FRIDAY, "10:00 ص - 11:00 ص", PrepSubject.MATH, "مراجعة شاملة: الجبر والهندسة (امتحان تجريبي)", "حل نموذج امتحان محافظة كامل بوقت محدد", 60),
        GeneratedScheduleItem(StudyDay.FRIDAY, "11:30 ص - 12:15 م", PrepSubject.ENGLISH, "Units 5 & 6 Review + Mock Exam", "حل قطعة فهم ومحاكاة سؤال البراجراف", 45),
        GeneratedScheduleItem(StudyDay.FRIDAY, "04:00 م - 05:00 م", PrepSubject.ICT_RELIGION, "التربية الدينية: سورة المؤمنون ومراجعة عامة", "تسميع الآيات ومراجعة أسئلة الفهم والتطبيق", 60),
    )
}
