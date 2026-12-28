package io.github.yuxiximyxx.quizcoach.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class QuizSetSummaryRow(
    val id: Long,
    val title: String,
    val description: String,
    val sourceType: String,
    val pointsPerQuestion: Double,
    val timerLimitMinutes: Int,
    val isSimilarGenerated: Boolean,
    val parentSessionId: Long?,
    val createdAt: Long,
    val updatedAt: Long,
    val questionCount: Int,
)

data class WrongQuestionDetailRow(
    val questionId: Long,
    val quizSetId: Long,
    val knowledgePoint: String,
    val wrongCount: Int,
    val lastAttemptCorrect: Boolean,
    val lastEarnedScore: Double,
    val lastMaxScore: Double,
    val mastered: Boolean,
    val lastWrongAt: Long,
    val updatedAt: Long,
    val stem: String,
    val optionsJson: String,
    val correctAnswersJson: String,
    val type: String,
    val baseExplanation: String,
    val quizSetTitle: String,
)

@Dao
interface QuizSetDao {
    @Query(
        """
        SELECT s.id, s.title, s.description, s.sourceType,
               s.pointsPerQuestion, s.timerLimitMinutes,
               s.isSimilarGenerated, s.parentSessionId, s.createdAt, s.updatedAt,
               COUNT(q.id) AS questionCount
        FROM quiz_sets s
        LEFT JOIN questions q ON q.quizSetId = s.id
        GROUP BY s.id
        ORDER BY s.updatedAt DESC
        """,
    )
    fun observeAllSummaries(): Flow<List<QuizSetSummaryRow>>

    @Query("SELECT * FROM quiz_sets WHERE id = :id")
    suspend fun getById(id: Long): QuizSetEntity?

    @Insert
    suspend fun insert(entity: QuizSetEntity): Long

    @Update
    suspend fun update(entity: QuizSetEntity)

    @Query("UPDATE quiz_sets SET title = :title, updatedAt = :updatedAt WHERE id = :id")
    suspend fun rename(id: Long, title: String, updatedAt: Long = System.currentTimeMillis())

    @Query(
        """
        UPDATE quiz_sets
        SET pointsPerQuestion = :pointsPerQuestion,
            timerLimitMinutes = :timerLimitMinutes,
            updatedAt = :updatedAt
        WHERE id = :id
        """,
    )
    suspend fun updatePracticeConfig(
        id: Long,
        pointsPerQuestion: Double,
        timerLimitMinutes: Int,
        updatedAt: Long = System.currentTimeMillis(),
    )

    @Query("DELETE FROM quiz_sets WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface QuestionDao {
    @Query("SELECT * FROM questions WHERE quizSetId = :quizSetId ORDER BY orderIndex ASC, id ASC")
    fun observeByQuizSet(quizSetId: Long): Flow<List<QuestionEntity>>

    @Query("SELECT * FROM questions WHERE quizSetId = :quizSetId ORDER BY orderIndex ASC, id ASC")
    suspend fun getByQuizSet(quizSetId: Long): List<QuestionEntity>

    @Query("SELECT * FROM questions WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<Long>): List<QuestionEntity>

    @Query("SELECT * FROM questions WHERE id = :id")
    suspend fun getById(id: Long): QuestionEntity?

    @Query("SELECT COUNT(*) FROM questions")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT COALESCE(MAX(orderIndex), -1) FROM questions WHERE quizSetId = :quizSetId")
    suspend fun maxOrderIndex(quizSetId: Long): Int

    @Insert
    suspend fun insertAll(entities: List<QuestionEntity>): List<Long>

    @Insert
    suspend fun insert(entity: QuestionEntity): Long

    @Update
    suspend fun update(entity: QuestionEntity)

    @Delete
    suspend fun delete(entity: QuestionEntity)

    @Query("DELETE FROM questions WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface ExamSessionDao {
    @Query("SELECT * FROM exam_sessions WHERE status = 'IN_PROGRESS' ORDER BY startedAt DESC LIMIT 1")
    fun observeLatestInProgress(): Flow<ExamSessionEntity?>

    @Query("SELECT * FROM exam_sessions WHERE status = 'COMPLETED' ORDER BY completedAt DESC LIMIT 30")
    fun observeCompletedHistory(): Flow<List<ExamSessionEntity>>

    @Query("SELECT * FROM exam_sessions WHERE id = :id")
    suspend fun getById(id: Long): ExamSessionEntity?

    @Query("SELECT * FROM exam_sessions WHERE id = :id")
    fun observeById(id: Long): Flow<ExamSessionEntity?>

    @Insert
    suspend fun insert(entity: ExamSessionEntity): Long

    @Update
    suspend fun update(entity: ExamSessionEntity)

    @Query("DELETE FROM exam_sessions WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface AnswerRecordDao {
    @Query("SELECT * FROM answer_records WHERE sessionId = :sessionId ORDER BY id ASC")
    suspend fun getBySession(sessionId: Long): List<AnswerRecordEntity>

    @Query("SELECT * FROM answer_records WHERE sessionId = :sessionId ORDER BY id ASC")
    fun observeBySession(sessionId: Long): Flow<List<AnswerRecordEntity>>

    @Query(
        """
        SELECT * FROM answer_records
        WHERE questionId = :questionId AND aiWrongReason IS NOT NULL
        ORDER BY id DESC LIMIT 1
        """,
    )
    suspend fun getLatestAiExplanation(questionId: Long): AnswerRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(records: List<AnswerRecordEntity>)

    @Update
    suspend fun update(record: AnswerRecordEntity)

    @Query(
        """
        UPDATE answer_records
        SET aiWrongReason = :wrongReason,
            aiCorrectConcept = :correctConcept,
            aiMnemonic = :mnemonic
        WHERE sessionId = :sessionId AND questionId = :questionId
        """,
    )
    suspend fun updateAiExplanation(
        sessionId: Long,
        questionId: Long,
        wrongReason: String,
        correctConcept: String,
        mnemonic: String,
    )
}

@Dao
interface WrongQuestionDao {
    @Query(
        """
        SELECT w.questionId, w.quizSetId, w.knowledgePoint, w.wrongCount,
               w.lastAttemptCorrect, w.lastEarnedScore, w.lastMaxScore,
               w.mastered, w.lastWrongAt, w.updatedAt,
               q.stem, q.optionsJson, q.correctAnswersJson, q.type, q.baseExplanation,
               COALESCE(s.title, '未命名题库') AS quizSetTitle
        FROM wrong_questions w
        INNER JOIN questions q ON q.id = w.questionId
        LEFT JOIN quiz_sets s ON s.id = w.quizSetId
        ORDER BY w.mastered ASC, w.knowledgePoint ASC, w.wrongCount DESC, w.lastWrongAt DESC
        """,
    )
    fun observeAllDetails(): Flow<List<WrongQuestionDetailRow>>

    @Query("SELECT COUNT(*) FROM wrong_questions WHERE mastered = 0")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT * FROM wrong_questions WHERE questionId = :questionId")
    suspend fun getByQuestionId(questionId: Long): WrongQuestionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: WrongQuestionEntity)

    @Query("UPDATE wrong_questions SET mastered = :mastered, updatedAt = :updatedAt WHERE questionId = :questionId")
    suspend fun setMastered(
        questionId: Long,
        mastered: Boolean,
        updatedAt: Long = System.currentTimeMillis(),
    )

    @Query("DELETE FROM wrong_questions WHERE questionId = :questionId")
    suspend fun deleteByQuestionId(questionId: Long)
}

@Dao
interface TutorChatDao {
    @Query("SELECT * FROM tutor_chat_messages WHERE questionId = :questionId ORDER BY createdAt ASC, id ASC")
    fun observeByQuestion(questionId: Long): Flow<List<TutorChatMessageEntity>>

    @Query("SELECT * FROM tutor_chat_messages WHERE questionId = :questionId ORDER BY createdAt ASC, id ASC")
    suspend fun getByQuestion(questionId: Long): List<TutorChatMessageEntity>

    @Insert
    suspend fun insert(message: TutorChatMessageEntity): Long

    @Query("DELETE FROM tutor_chat_messages WHERE questionId = :questionId")
    suspend fun clearForQuestion(questionId: Long)
}
