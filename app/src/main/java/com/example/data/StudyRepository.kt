package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class StudyRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("يرجى تسجيل الدخول بحساب Google أولاً.")

    private fun userDocRef(uid: String) = db.collection("users").document(uid)

    private fun sessionsRef(uid: String) = userDocRef(uid).collection("schedule_sessions")

    private fun messagesRef(uid: String) = userDocRef(uid).collection("tutor_messages")

    private fun quizzesRef(uid: String) = userDocRef(uid).collection("quiz_attempts")

    fun observeProfile(userId: String): Flow<StudentProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            userDocRef(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            StudentProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    handleStreamError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeSchedule(userId: String): Flow<List<ScheduleSession>> = flow {
        val path = "users/$userId/schedule_sessions"
        emitAll(
            sessionsRef(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ScheduleSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy<ScheduleSession> { it.dayOrder }.thenBy { it.timeSlot })
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeTutorMessages(userId: String): Flow<List<TutorMessage>> = flow {
        val path = "users/$userId/tutor_messages"
        emitAll(
            messagesRef(userId)
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TutorMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeQuizAttempts(userId: String): Flow<List<QuizAttempt>> = flow {
        val path = "users/$userId/quiz_attempts"
        emitAll(
            quizzesRef(userId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        QuizAttempt::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    private fun handleStreamError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    suspend fun ensureProfileAndDefaultSchedule(
        userId: String,
        displayName: String,
    ): Result<Unit> {
        var path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "تغير حساب المستخدم الحالي." }

            val safeName = displayName.trim().ifEmpty { "طالب متفوق" }.take(80)
            val profileSnapshot = userDocRef(uid).get().await()
            if (!profileSnapshot.exists()) {
                val profileData = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "termTitle" to "الترم الأول 2027",
                    "dailyStudyHours" to 3,
                    "streakDays" to 1,
                    "totalCompletedSessions" to 0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                userDocRef(uid).set(profileData).await()
            }

            path = "users/$uid/schedule_sessions"
            val existingSessions = sessionsRef(uid).limit(1).get().await()
            if (existingSessions.isEmpty) {
                replaceWeeklySchedule(uid, DefaultWeeklySchedule.buildPrep3Term1Plan())
                    .getOrThrow()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDailyHours(userId: String, hours: Int, preferredSubject: String = ""): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "تغير حساب المستخدم الحالي." }
            val safeHours = hours.coerceIn(1, 12)
            val updates = mutableMapOf<String, Any>(
                "dailyStudyHours" to safeHours,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (preferredSubject.isNotBlank()) {
                updates["preferredSubject"] = preferredSubject.take(40)
            }
            userDocRef(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun replaceWeeklySchedule(
        userId: String,
        items: List<GeneratedScheduleItem>,
    ): Result<Unit> {
        val path = "users/$userId/schedule_sessions"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "تغير حساب المستخدم الحالي." }
            val currentDocs = sessionsRef(uid).get().await()
            val batch = db.batch()
            for (doc in currentDocs.documents) {
                batch.delete(doc.reference)
            }
            for (item in items) {
                val docRef = sessionsRef(uid).document()
                val payload = buildSessionMap(
                    uid = uid,
                    day = item.day,
                    timeSlot = item.timeSlot,
                    subject = item.subject,
                    topic = item.topic,
                    focusNote = item.focusNote,
                    durationMinutes = item.durationMinutes,
                    completed = false,
                    includeImmutable = true,
                )
                batch.set(docRef, payload)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addSession(
        userId: String,
        day: StudyDay,
        timeSlot: String,
        subject: PrepSubject,
        topic: String,
        focusNote: String,
        durationMinutes: Int,
    ): Result<Unit> {
        var docPath = "users/$userId/schedule_sessions"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "تغير حساب المستخدم الحالي." }
            val cleanTopic = topic.trim()
            require(cleanTopic.isNotEmpty() && cleanTopic.length <= 140) {
                "يرجى كتابة عنوان الدرس بشكل صحيح (1-140 حرفاً)."
            }
            val cleanTime = timeSlot.trim()
            require(cleanTime.isNotEmpty() && cleanTime.length <= 40) {
                "يرجى تحديد الوقت."
            }
            val docRef = sessionsRef(uid).document()
            docPath = docRef.path
            val payload = buildSessionMap(
                uid = uid,
                day = day,
                timeSlot = cleanTime,
                subject = subject,
                topic = cleanTopic,
                focusNote = focusNote,
                durationMinutes = durationMinutes,
                completed = false,
                includeImmutable = true,
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateSession(
        userId: String,
        sessionId: String,
        day: StudyDay,
        timeSlot: String,
        subject: PrepSubject,
        topic: String,
        focusNote: String,
        durationMinutes: Int,
        completed: Boolean,
    ): Result<Unit> {
        val docPath = "users/$userId/schedule_sessions/$sessionId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "تغير حساب المستخدم الحالي." }
            require(sessionId.isNotBlank()) { "معرّف الحصة غير صالح." }
            val cleanTopic = topic.trim()
            require(cleanTopic.isNotEmpty() && cleanTopic.length <= 140) {
                "يرجى كتابة عنوان الدرس بشكل صحيح."
            }
            val payload = buildSessionMap(
                uid = uid,
                day = day,
                timeSlot = timeSlot.trim().ifEmpty { "04:00 م - 05:00 م" },
                subject = subject,
                topic = cleanTopic,
                focusNote = focusNote,
                durationMinutes = durationMinutes,
                completed = completed,
                includeImmutable = false,
            )
            sessionsRef(uid).document(sessionId).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleSessionCompleted(
        userId: String,
        sessionId: String,
        completed: Boolean,
    ): Result<Unit> {
        val docPath = "users/$userId/schedule_sessions/$sessionId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "تغير حساب المستخدم الحالي." }
            require(sessionId.isNotBlank()) { "معرّف الحصة غير صالح." }
            sessionsRef(uid).document(sessionId).update(
                mapOf(
                    "completed" to completed,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            val profileRef = userDocRef(uid)
            val profileSnap = profileRef.get().await()
            if (profileSnap.exists()) {
                val currentTotal = (profileSnap.getLong("totalCompletedSessions") ?: 0L).toInt()
                val nextTotal = (if (completed) currentTotal + 1 else currentTotal - 1).coerceIn(0, 100000)
                profileRef.update(
                    mapOf(
                        "totalCompletedSessions" to nextTotal,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSession(userId: String, sessionId: String): Result<Unit> {
        val docPath = "users/$userId/schedule_sessions/$sessionId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "تغير حساب المستخدم الحالي." }
            require(sessionId.isNotBlank()) { "معرّف الحصة غير صالح." }
            sessionsRef(uid).document(sessionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveTutorMessage(
        userId: String,
        role: String,
        subject: TutorSubject,
        text: String,
        hasAttachment: Boolean,
    ): Result<Unit> {
        var docPath = "users/$userId/tutor_messages"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "تغير حساب المستخدم الحالي." }
            val safeRole = if (role == "model") "model" else "user"
            val cleanText = text.trim().take(12000)
            require(cleanText.isNotEmpty()) { "الرسالة فارغة." }
            val docRef = messagesRef(uid).document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "role" to safeRole,
                "subject" to subject.code,
                "text" to cleanText,
                "hasAttachment" to hasAttachment,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearTutorMessages(userId: String): Result<Unit> {
        val path = "users/$userId/tutor_messages"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "تغير حساب المستخدم الحالي." }
            val docs = messagesRef(uid).get().await()
            if (docs.isEmpty) return Result.success(Unit)
            val batch = db.batch()
            for (doc in docs.documents) {
                batch.delete(doc.reference)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveQuizAttempt(
        userId: String,
        subject: PrepSubject,
        topic: String,
        score: Int,
        totalQuestions: Int,
    ): Result<Unit> {
        var docPath = "users/$userId/quiz_attempts"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "تغير حساب المستخدم الحالي." }
            val safeTotal = totalQuestions.coerceIn(1, 50)
            val safeScore = score.coerceIn(0, safeTotal)
            val cleanTopic = topic.trim().ifEmpty { subject.arabicName }.take(140)
            val docRef = quizzesRef(uid).document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "subject" to subject.code,
                "topic" to cleanTopic,
                "score" to safeScore,
                "totalQuestions" to safeTotal,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    private fun buildSessionMap(
        uid: String,
        day: StudyDay,
        timeSlot: String,
        subject: PrepSubject,
        topic: String,
        focusNote: String,
        durationMinutes: Int,
        completed: Boolean,
        includeImmutable: Boolean,
    ): Map<String, Any> {
        val map = mutableMapOf<String, Any?>(
            "dayOfWeek" to day.code,
            "dayOrder" to day.order,
            "timeSlot" to timeSlot.trim().take(40),
            "subject" to subject.code,
            "topic" to topic.trim().take(140),
            "durationMinutes" to durationMinutes.coerceIn(10, 300),
            "completed" to completed,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        val trimmedNote = focusNote.trim().take(300)
        if (trimmedNote.isNotEmpty()) {
            map["focusNote"] = trimmedNote
        }
        if (includeImmutable) {
            map["userId"] = uid
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        @Suppress("UNCHECKED_CAST")
        return map.filterValues { it != null } as Map<String, Any>
    }
}
