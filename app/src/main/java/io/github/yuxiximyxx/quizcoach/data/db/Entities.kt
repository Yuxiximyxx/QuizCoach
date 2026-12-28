package io.github.yuxiximyxx.quizcoach.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
data class OptionItem(
    val label: String, // "A", "B", "C", "D"...
    val text: String,
)

enum class QuestionType(val label: String) {
    SINGLE("单选"),
    MULTIPLE("多选"),
    ;

    companion object {
        fun fromName(raw: String?): QuestionType =
            if (raw.equals("MULTIPLE", ignoreCase = true) || raw?.contains("多") == true) {
                MULTIPLE
            } else {
                SINGLE
            }
    }
}

enum class PracticeMode(val label: String) {
    EXAM("模拟考试"),
    STUDY("背题练习"),
    ;

    companion object {
        fun fromName(raw: String?): PracticeMode =
            if (raw.equals("STUDY", ignoreCase = true)) STUDY else EXAM
    }
}

@Entity(tableName = "quiz_sets")
data class QuizSetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val description: String = "",
    val sourceType: String = "MANUAL", // MD, TXT, JSON, PASTE, MANUAL, SIMILAR_AI, WRONG_BOOK
    val pointsPerQuestion: Double = 2.5,
    val timerLimitMinutes: Int = 60,
    val isSimilarGenerated: Boolean = false,
    val parentSessionId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "questions",
    foreignKeys = [
        ForeignKey(
            entity = QuizSetEntity::class,
            parentColumns = ["id"],
            childColumns = ["quizSetId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("quizSetId"), Index("knowledgePoint")],
)
data class QuestionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val quizSetId: Long,
    val orderIndex: Int = 0,
    val stem: String,
    val optionsJson: String, // List<OptionItem>
    val correctAnswersJson: String, // List<String>
    val type: String = QuestionType.SINGLE.name,
    val knowledgePoint: String = "综合",
    val baseExplanation: String = "",
)

@Entity(
    tableName = "exam_sessions",
    indices = [Index("quizSetId"), Index("status"), Index("parentSessionId")],
)
data class ExamSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val quizSetId: Long,
    val quizSetTitle: String,
    val mode: String = PracticeMode.EXAM.name,
    val status: String = "IN_PROGRESS", // IN_PROGRESS, COMPLETED
    val pointsPerQuestion: Double = 2.5,
    val timerLimitSeconds: Int = 3600,
    val elapsedSeconds: Int = 0,
    val currentQuestionIndex: Int = 0,
    val totalQuestions: Int = 0,
    val correctCount: Int = 0,
    val totalScore: Double = 0.0,
    val maxScore: Double = 0.0,
    val parentSessionId: Long? = null,
    val parentWeakKnowledgePointsJson: String = "[]",
    val parentWeakAccuracy: Double? = null,
    val parentTotalScore: Double? = null,
    val parentMaxScore: Double? = null,
    val startedAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null,
)

@Entity(
    tableName = "answer_records",
    foreignKeys = [
        ForeignKey(
            entity = ExamSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sessionId"), Index("questionId")],
)
data class AnswerRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sessionId: Long,
    val questionId: Long,
    val selectedAnswersJson: String = "[]",
    val isCorrect: Boolean = false,
    val earnedScore: Double = 0.0,
    val aiWrongReason: String? = null,
    val aiCorrectConcept: String? = null,
    val aiMnemonic: String? = null,
)

@Entity(
    tableName = "wrong_questions",
    foreignKeys = [
        ForeignKey(
            entity = QuestionEntity::class,
            parentColumns = ["id"],
            childColumns = ["questionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("quizSetId"), Index("knowledgePoint"), Index("mastered")],
)
data class WrongQuestionEntity(
    @PrimaryKey val questionId: Long,
    val quizSetId: Long,
    val knowledgePoint: String,
    val wrongCount: Int = 1,
    val lastAttemptCorrect: Boolean = false,
    val lastEarnedScore: Double = 0.0,
    val lastMaxScore: Double = 2.5,
    val mastered: Boolean = false,
    val lastWrongAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "tutor_chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = QuestionEntity::class,
            parentColumns = ["id"],
            childColumns = ["questionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("questionId"), Index("createdAt")],
)
data class TutorChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val questionId: Long,
    val sessionId: Long? = null,
    val role: String, // "user" or "model"
    val content: String,
    val createdAt: Long = System.currentTimeMillis(),
)
