package io.github.yuxiximyxx.quizcoach.data.repo

import io.github.yuxiximyxx.quizcoach.data.ai.AiExplanationItem
import io.github.yuxiximyxx.quizcoach.data.ai.GeminiApiClient
import io.github.yuxiximyxx.quizcoach.data.ai.GeminiModelOption
import io.github.yuxiximyxx.quizcoach.data.ai.TutorChatTurn
import io.github.yuxiximyxx.quizcoach.data.ai.WrongQuestionForAi
import io.github.yuxiximyxx.quizcoach.data.db.AnswerRecordEntity
import io.github.yuxiximyxx.quizcoach.data.db.ExamSessionEntity
import io.github.yuxiximyxx.quizcoach.data.db.OptionItem
import io.github.yuxiximyxx.quizcoach.data.db.PracticeMode
import io.github.yuxiximyxx.quizcoach.data.db.QuestionEntity
import io.github.yuxiximyxx.quizcoach.data.db.QuestionType
import io.github.yuxiximyxx.quizcoach.data.db.QuizDatabase
import io.github.yuxiximyxx.quizcoach.data.db.QuizSetEntity
import io.github.yuxiximyxx.quizcoach.data.db.QuizSetSummaryRow
import io.github.yuxiximyxx.quizcoach.data.db.TutorChatMessageEntity
import io.github.yuxiximyxx.quizcoach.data.db.WrongQuestionDetailRow
import io.github.yuxiximyxx.quizcoach.data.db.WrongQuestionEntity
import io.github.yuxiximyxx.quizcoach.data.parser.ImportParseOutcome
import io.github.yuxiximyxx.quizcoach.data.parser.ParsedQuestionDraft
import io.github.yuxiximyxx.quizcoach.data.parser.QuestionImportService
import io.github.yuxiximyxx.quizcoach.data.prefs.AppSettingsStore
import io.github.yuxiximyxx.quizcoach.data.prefs.SecureKeyStore
import io.github.yuxiximyxx.quizcoach.data.prefs.suggestedPointsPerQuestion
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class QuestionModel(
    val id: Long,
    val quizSetId: Long,
    val orderIndex: Int,
    val stem: String,
    val options: List<OptionItem>,
    val correctAnswers: List<String>,
    val type: QuestionType,
    val knowledgePoint: String,
    val baseExplanation: String,
)

data class SessionQuestionReview(
    val question: QuestionModel,
    val record: AnswerRecordEntity,
    val selectedAnswers: List<String>,
)

data class SecondaryComparison(
    val parentSessionTitle: String,
    val parentTotalScore: Double,
    val parentMaxScore: Double,
    val parentOverallAccuracy: Double,
    val parentWeakAccuracy: Double,
    val targetKnowledgePoints: List<String>,
    val currentScore: Double,
    val currentMaxScore: Double,
    val currentAccuracy: Double,
)

data class ActivePracticeData(
    val session: ExamSessionEntity,
    val questions: List<QuestionModel>,
    val selectedMap: Map<Long, List<String>>,
)

data class WrongQuestionUiItem(
    val row: WrongQuestionDetailRow,
    val options: List<OptionItem>,
    val correctAnswers: List<String>,
    val type: QuestionType,
)

class QuizRepository(
    private val db: QuizDatabase,
    private val settingsStore: AppSettingsStore,
    private val secureKeyStore: SecureKeyStore,
    private val geminiApiClient: GeminiApiClient,
    private val importService: QuestionImportService,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun observeQuizSets(): Flow<List<QuizSetSummaryRow>> = db.quizSetDao().observeAllSummaries()
    fun observeTotalQuestionCount(): Flow<Int> = db.questionDao().observeTotalCount()
    fun observeLatestInProgress(): Flow<ExamSessionEntity?> = db.examSessionDao().observeLatestInProgress()
    fun observeCompletedHistory(): Flow<List<ExamSessionEntity>> = db.examSessionDao().observeCompletedHistory()
    fun observePendingWrongCount(): Flow<Int> = db.wrongQuestionDao().observePendingCount()
    fun observeWrongQuestionDetails(): Flow<List<WrongQuestionDetailRow>> = db.wrongQuestionDao().observeAllDetails()
    fun observeQuestionsBySet(quizSetId: Long): Flow<List<QuestionEntity>> = db.questionDao().observeByQuizSet(quizSetId)
    fun observeSession(sessionId: Long): Flow<ExamSessionEntity?> = db.examSessionDao().observeById(sessionId)
    fun observeSessionRecords(sessionId: Long): Flow<List<AnswerRecordEntity>> = db.answerRecordDao().observeBySession(sessionId)
    fun observeTutorChat(questionId: Long): Flow<List<TutorChatMessageEntity>> = db.tutorChatDao().observeByQuestion(questionId)

    fun toQuestionModel(entity: QuestionEntity): QuestionModel = QuestionModel(
        id = entity.id,
        quizSetId = entity.quizSetId,
        orderIndex = entity.orderIndex,
        stem = entity.stem,
        options = decodeOptions(entity.optionsJson),
        correctAnswers = decodeStrings(entity.correctAnswersJson),
        type = QuestionType.fromName(entity.type),
        knowledgePoint = entity.knowledgePoint.ifBlank { "综合" },
        baseExplanation = entity.baseExplanation,
    )

    fun toWrongUiItem(row: WrongQuestionDetailRow): WrongQuestionUiItem = WrongQuestionUiItem(
        row = row,
        options = decodeOptions(row.optionsJson),
        correctAnswers = decodeStrings(row.correctAnswersJson),
        type = QuestionType.fromName(row.type),
    )

    fun decodeOptions(raw: String): List<OptionItem> =
        runCatching { json.decodeFromString<List<OptionItem>>(raw) }.getOrDefault(emptyList())

    fun decodeStrings(raw: String): List<String> =
        runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())

    // ── 导入与题库 CRUD ─────────────────────────────────────

    suspend fun parseImportText(
        rawText: String,
        fileName: String?,
        preferAi: Boolean,
        onProgress: (String) -> Unit = {},
    ): ImportParseOutcome {
        val settings = settingsStore.state.value
        return importService.parseContent(
            rawText = rawText,
            fileName = fileName,
            preferAi = preferAi,
            apiKey = secureKeyStore.getApiKey(),
            baseUrl = settings.effectiveBaseUrl,
            model = settings.geminiModel,
            onProgress = onProgress,
        )
    }

    suspend fun saveImportedQuizSet(
        title: String,
        description: String,
        sourceType: String,
        drafts: List<ParsedQuestionDraft>,
        pointsPerQuestion: Double = suggestedPointsPerQuestion(drafts.size),
        timerLimitMinutes: Int = 60,
        isSimilarGenerated: Boolean = false,
        parentSessionId: Long? = null,
    ): Long {
        val now = System.currentTimeMillis()
        val setId = db.quizSetDao().insert(
            QuizSetEntity(
                title = title.trim().ifEmpty { "未命名试卷" },
                description = description.trim(),
                sourceType = sourceType,
                pointsPerQuestion = pointsPerQuestion.coerceIn(0.5, 100.0),
                timerLimitMinutes = timerLimitMinutes.coerceIn(0, 300),
                isSimilarGenerated = isSimilarGenerated,
                parentSessionId = parentSessionId,
                createdAt = now,
                updatedAt = now,
            ),
        )
        val entities = drafts.mapIndexed { idx, d ->
            QuestionEntity(
                quizSetId = setId,
                orderIndex = idx,
                stem = d.stem.trim(),
                optionsJson = json.encodeToString(d.options),
                correctAnswersJson = json.encodeToString(d.correctAnswers.map { it.uppercase() }.distinct().sorted()),
                type = if (d.correctAnswers.size > 1) QuestionType.MULTIPLE.name else d.type.name,
                knowledgePoint = d.knowledgePoint.trim().ifEmpty { "综合" },
                baseExplanation = d.baseExplanation.trim(),
            )
        }
        db.questionDao().insertAll(entities)
        return setId
    }

    suspend fun renameQuizSet(quizSetId: Long, newTitle: String) {
        db.quizSetDao().rename(quizSetId, newTitle.trim().ifEmpty { "未命名试卷" })
    }

    suspend fun updateQuizSetPracticeConfig(
        quizSetId: Long,
        pointsPerQuestion: Double,
        timerLimitMinutes: Int,
    ) {
        db.quizSetDao().updatePracticeConfig(
            id = quizSetId,
            pointsPerQuestion = pointsPerQuestion.coerceIn(0.5, 100.0),
            timerLimitMinutes = timerLimitMinutes.coerceIn(0, 300),
        )
    }

    suspend fun deleteQuizSet(quizSetId: Long) {
        db.quizSetDao().deleteById(quizSetId)
    }

    suspend fun getQuizSet(quizSetId: Long): QuizSetEntity? = db.quizSetDao().getById(quizSetId)

    suspend fun getQuestionModelById(questionId: Long): QuestionModel? =
        db.questionDao().getById(questionId)?.let { toQuestionModel(it) }

    suspend fun addQuestionToSet(quizSetId: Long, draft: ParsedQuestionDraft): Long {
        val nextOrder = db.questionDao().maxOrderIndex(quizSetId) + 1
        return db.questionDao().insert(
            QuestionEntity(
                quizSetId = quizSetId,
                orderIndex = nextOrder,
                stem = draft.stem.trim(),
                optionsJson = json.encodeToString(draft.options),
                correctAnswersJson = json.encodeToString(draft.correctAnswers.map { it.uppercase() }.distinct().sorted()),
                type = if (draft.correctAnswers.size > 1) QuestionType.MULTIPLE.name else draft.type.name,
                knowledgePoint = draft.knowledgePoint.trim().ifEmpty { "综合" },
                baseExplanation = draft.baseExplanation.trim(),
            ),
        )
    }

    suspend fun updateQuestion(questionId: Long, quizSetId: Long, orderIndex: Int, draft: ParsedQuestionDraft) {
        db.questionDao().update(
            QuestionEntity(
                id = questionId,
                quizSetId = quizSetId,
                orderIndex = orderIndex,
                stem = draft.stem.trim(),
                optionsJson = json.encodeToString(draft.options),
                correctAnswersJson = json.encodeToString(draft.correctAnswers.map { it.uppercase() }.distinct().sorted()),
                type = if (draft.correctAnswers.size > 1) QuestionType.MULTIPLE.name else draft.type.name,
                knowledgePoint = draft.knowledgePoint.trim().ifEmpty { "综合" },
                baseExplanation = draft.baseExplanation.trim(),
            ),
        )
    }

    suspend fun deleteQuestion(questionId: Long) {
        db.questionDao().deleteById(questionId)
    }

    // ── 练习会话与判分 ─────────────────────────────────────

    suspend fun startQuizSetSession(
        quizSetId: Long,
        mode: PracticeMode,
        pointsPerQuestion: Double,
        timerLimitMinutes: Int,
        parentSessionId: Long? = null,
        parentWeakKnowledgePoints: List<String> = emptyList(),
        parentWeakAccuracy: Double? = null,
        parentTotalScore: Double? = null,
        parentMaxScore: Double? = null,
    ): Long {
        val set = db.quizSetDao().getById(quizSetId) ?: error("题库不存在")
        val questions = db.questionDao().getByQuizSet(quizSetId)
        require(questions.isNotEmpty()) { "该试卷暂无题目" }
        // 记住本套试卷最新使用的分值与计时配置
        val safePoints = pointsPerQuestion.coerceIn(0.5, 100.0)
        val safeTimer = timerLimitMinutes.coerceIn(0, 300)
        if (set.pointsPerQuestion != safePoints || set.timerLimitMinutes != safeTimer) {
            db.quizSetDao().updatePracticeConfig(quizSetId, safePoints, safeTimer)
        }
        return createSessionWithQuestions(
            quizSetId = quizSetId,
            title = set.title,
            questions = questions,
            mode = mode,
            pointsPerQuestion = safePoints,
            timerLimitMinutes = safeTimer,
            parentSessionId = parentSessionId,
            parentWeakKnowledgePoints = parentWeakKnowledgePoints,
            parentWeakAccuracy = parentWeakAccuracy,
            parentTotalScore = parentTotalScore,
            parentMaxScore = parentMaxScore,
        )
    }

    suspend fun startWrongBookSession(
        questionIds: List<Long>,
        title: String,
        mode: PracticeMode,
        pointsPerQuestion: Double,
        timerLimitMinutes: Int,
    ): Long {
        val fetched = db.questionDao().getByIds(questionIds)
        val byId = fetched.associateBy { it.id }
        val ordered = questionIds.mapNotNull { byId[it] }
        require(ordered.isNotEmpty()) { "没有可练习的错题" }
        return createSessionWithQuestions(
            quizSetId = -1L,
            title = title,
            questions = ordered,
            mode = mode,
            pointsPerQuestion = pointsPerQuestion,
            timerLimitMinutes = timerLimitMinutes,
        )
    }

    private suspend fun createSessionWithQuestions(
        quizSetId: Long,
        title: String,
        questions: List<QuestionEntity>,
        mode: PracticeMode,
        pointsPerQuestion: Double,
        timerLimitMinutes: Int,
        parentSessionId: Long? = null,
        parentWeakKnowledgePoints: List<String> = emptyList(),
        parentWeakAccuracy: Double? = null,
        parentTotalScore: Double? = null,
        parentMaxScore: Double? = null,
    ): Long {
        val sessionId = db.examSessionDao().insert(
            ExamSessionEntity(
                quizSetId = quizSetId,
                quizSetTitle = title,
                mode = mode.name,
                status = "IN_PROGRESS",
                pointsPerQuestion = pointsPerQuestion,
                timerLimitSeconds = timerLimitMinutes * 60,
                elapsedSeconds = 0,
                currentQuestionIndex = 0,
                totalQuestions = questions.size,
                maxScore = questions.size * pointsPerQuestion,
                parentSessionId = parentSessionId,
                parentWeakKnowledgePointsJson = json.encodeToString(parentWeakKnowledgePoints),
                parentWeakAccuracy = parentWeakAccuracy,
                parentTotalScore = parentTotalScore,
                parentMaxScore = parentMaxScore,
            ),
        )
        val records = questions.map { q ->
            AnswerRecordEntity(
                sessionId = sessionId,
                questionId = q.id,
                selectedAnswersJson = "[]",
            )
        }
        db.answerRecordDao().insertAll(records)
        return sessionId
    }

    suspend fun loadPracticeSession(sessionId: Long): ActivePracticeData? {
        val session = db.examSessionDao().getById(sessionId) ?: return null
        val records = db.answerRecordDao().getBySession(sessionId)
        val questionIds = records.map { it.questionId }
        val entities = db.questionDao().getByIds(questionIds).associateBy { it.id }
        val questions = questionIds.mapNotNull { id -> entities[id]?.let { toQuestionModel(it) } }
        val selectedMap = records.associate { it.questionId to decodeStrings(it.selectedAnswersJson) }
        return ActivePracticeData(session = session, questions = questions, selectedMap = selectedMap)
    }

    suspend fun saveProgress(
        sessionId: Long,
        currentIndex: Int,
        elapsedSeconds: Int,
        selectedMap: Map<Long, List<String>>,
    ) {
        val session = db.examSessionDao().getById(sessionId) ?: return
        if (session.status == "COMPLETED") return
        db.examSessionDao().update(
            session.copy(
                currentQuestionIndex = currentIndex.coerceAtLeast(0),
                elapsedSeconds = elapsedSeconds.coerceAtLeast(0),
            ),
        )
        val records = db.answerRecordDao().getBySession(sessionId)
        records.forEach { rec ->
            val sel = selectedMap[rec.questionId]?.map { it.uppercase() }?.distinct()?.sorted().orEmpty()
            val encoded = json.encodeToString(sel)
            if (encoded != rec.selectedAnswersJson) {
                db.answerRecordDao().update(rec.copy(selectedAnswersJson = encoded))
            }
        }
    }

    /**
     * 本地确定性判分（无 Key 时完全可用）：
     * - 单选/多选均严格全对得满分，漏选或错选 0 分
     * - 自动更新错题本：做错计入/累加错次并置 mastered=false；
     *   若原已在错题本中且本次答对，自动标记 mastered=true（移出待刷列表）
     */
    suspend fun submitSession(
        sessionId: Long,
        elapsedSeconds: Int,
        selectedMap: Map<Long, List<String>>,
    ): ExamSessionEntity {
        val session = db.examSessionDao().getById(sessionId) ?: error("练习会话不存在")
        val records = db.answerRecordDao().getBySession(sessionId)
        val questionsById = db.questionDao().getByIds(records.map { it.questionId }).associateBy { it.id }

        var correctCount = 0
        var totalScore = 0.0
        val now = System.currentTimeMillis()

        records.forEach { rec ->
            val qEntity = questionsById[rec.questionId] ?: return@forEach
            val selected = selectedMap[rec.questionId]?.map { it.uppercase() }?.distinct()?.sorted().orEmpty()
            val expected = decodeStrings(qEntity.correctAnswersJson).map { it.uppercase() }.distinct().sorted()
            val isCorrect = selected.isNotEmpty() && selected == expected
            val earned = if (isCorrect) session.pointsPerQuestion else 0.0
            if (isCorrect) correctCount++
            totalScore += earned

            db.answerRecordDao().update(
                rec.copy(
                    selectedAnswersJson = json.encodeToString(selected),
                    isCorrect = isCorrect,
                    earnedScore = earned,
                ),
            )

            // 同步更新错题本
            val existingWrong = db.wrongQuestionDao().getByQuestionId(qEntity.id)
            if (!isCorrect) {
                db.wrongQuestionDao().upsert(
                    WrongQuestionEntity(
                        questionId = qEntity.id,
                        quizSetId = qEntity.quizSetId,
                        knowledgePoint = qEntity.knowledgePoint.ifBlank { "综合" },
                        wrongCount = (existingWrong?.wrongCount ?: 0) + 1,
                        lastAttemptCorrect = false,
                        lastEarnedScore = earned,
                        lastMaxScore = session.pointsPerQuestion,
                        mastered = false,
                        lastWrongAt = now,
                        updatedAt = now,
                    ),
                )
            } else if (existingWrong != null) {
                // 刷错题或重做答对：自动标为已掌握
                db.wrongQuestionDao().upsert(
                    existingWrong.copy(
                        lastAttemptCorrect = true,
                        lastEarnedScore = earned,
                        lastMaxScore = session.pointsPerQuestion,
                        mastered = true,
                        updatedAt = now,
                    ),
                )
            }
        }

        val completed = session.copy(
            status = "COMPLETED",
            elapsedSeconds = elapsedSeconds.coerceAtLeast(0),
            totalQuestions = records.size,
            correctCount = correctCount,
            totalScore = totalScore,
            maxScore = records.size * session.pointsPerQuestion,
            completedAt = now,
        )
        db.examSessionDao().update(completed)
        return completed
    }

    suspend fun loadSessionReview(sessionId: Long): Triple<ExamSessionEntity, List<SessionQuestionReview>, SecondaryComparison?>? {
        val session = db.examSessionDao().getById(sessionId) ?: return null
        val records = db.answerRecordDao().getBySession(sessionId)
        val questionsById = db.questionDao().getByIds(records.map { it.questionId }).associateBy { it.id }
        val reviews = records.mapNotNull { rec ->
            val q = questionsById[rec.questionId]?.let { toQuestionModel(it) } ?: return@mapNotNull null
            SessionQuestionReview(
                question = q,
                record = rec,
                selectedAnswers = decodeStrings(rec.selectedAnswersJson),
            )
        }
        val comparison = if (session.parentSessionId != null && session.parentMaxScore != null && session.parentMaxScore > 0) {
            val parent = db.examSessionDao().getById(session.parentSessionId)
            val parentOverallAcc = if (parent != null && parent.totalQuestions > 0) {
                parent.correctCount.toDouble() / parent.totalQuestions.toDouble()
            } else {
                (session.parentTotalScore ?: 0.0) / session.parentMaxScore
            }
            val currentAcc = if (session.totalQuestions > 0) {
                session.correctCount.toDouble() / session.totalQuestions.toDouble()
            } else 0.0
            SecondaryComparison(
                parentSessionTitle = parent?.quizSetTitle ?: "原卷测试",
                parentTotalScore = session.parentTotalScore ?: 0.0,
                parentMaxScore = session.parentMaxScore,
                parentOverallAccuracy = parentOverallAcc,
                parentWeakAccuracy = session.parentWeakAccuracy ?: 0.0,
                targetKnowledgePoints = decodeStrings(session.parentWeakKnowledgePointsJson),
                currentScore = session.totalScore,
                currentMaxScore = session.maxScore,
                currentAccuracy = currentAcc,
            )
        } else null
        return Triple(session, reviews, comparison)
    }

    // ── Gemini 批改答疑 / 追问 / 二次测试 ───────────────────

    suspend fun fetchGeminiModels(): List<GeminiModelOption> {
        val settings = settingsStore.state.value
        return geminiApiClient.fetchModels(
            apiKey = secureKeyStore.getApiKey(),
            baseUrl = settings.effectiveBaseUrl,
        )
    }

    suspend fun explainWrongQuestionsForSession(sessionId: Long): List<AiExplanationItem> {
        val (_, reviews, _) = loadSessionReview(sessionId) ?: return emptyList()
        val wrongReviews = reviews.filter { !it.record.isCorrect && it.record.aiWrongReason.isNullOrBlank() }
        if (wrongReviews.isEmpty()) return emptyList()
        val settings = settingsStore.state.value
        val items = wrongReviews.map { r ->
            WrongQuestionForAi(
                questionId = r.question.id,
                stem = r.question.stem,
                options = r.question.options,
                userSelected = r.selectedAnswers,
                correctAnswers = r.question.correctAnswers,
                knowledgePoint = r.question.knowledgePoint,
                baseExplanation = r.question.baseExplanation,
            )
        }
        val explanations = geminiApiClient.explainWrongQuestions(
            apiKey = secureKeyStore.getApiKey(),
            baseUrl = settings.effectiveBaseUrl,
            model = settings.geminiModel,
            wrongItems = items,
        )
        explanations.forEach { exp ->
            db.answerRecordDao().updateAiExplanation(
                sessionId = sessionId,
                questionId = exp.questionId,
                wrongReason = exp.wrongReason.trim(),
                correctConcept = exp.correctConcept.trim(),
                mnemonic = exp.mnemonic.trim(),
            )
        }
        return explanations
    }

    suspend fun getLatestAiExplanationForQuestion(questionId: Long): AnswerRecordEntity? =
        db.answerRecordDao().getLatestAiExplanation(questionId)

    suspend fun sendTutorFollowUp(
        questionId: Long,
        sessionId: Long?,
        userSelected: List<String>,
        priorWrongReason: String?,
        priorCorrectConcept: String?,
        userMessage: String,
    ): String {
        val qEntity = db.questionDao().getById(questionId) ?: error("题目不存在")
        val q = toQuestionModel(qEntity)
        val historyEntities = db.tutorChatDao().getByQuestion(questionId)
        val turns = historyEntities.map { TutorChatTurn(it.role, it.content) }

        val cleanedMsg = userMessage.trim()
        require(cleanedMsg.isNotEmpty()) { "请输入问题" }

        // 先落库用户消息
        db.tutorChatDao().insert(
            TutorChatMessageEntity(
                questionId = questionId,
                sessionId = sessionId,
                role = "user",
                content = cleanedMsg,
            ),
        )

        val settings = settingsStore.state.value
        val reply = geminiApiClient.chatFollowUp(
            apiKey = secureKeyStore.getApiKey(),
            baseUrl = settings.effectiveBaseUrl,
            model = settings.geminiModel,
            question = WrongQuestionForAi(
                questionId = q.id,
                stem = q.stem,
                options = q.options,
                userSelected = userSelected,
                correctAnswers = q.correctAnswers,
                knowledgePoint = q.knowledgePoint,
                baseExplanation = q.baseExplanation,
            ),
            priorWrongReason = priorWrongReason,
            priorCorrectConcept = priorCorrectConcept,
            history = turns,
            userMessage = cleanedMsg,
        )

        db.tutorChatDao().insert(
            TutorChatMessageEntity(
                questionId = questionId,
                sessionId = sessionId,
                role = "model",
                content = reply,
            ),
        )
        return reply
    }

    /**
     * 基于交卷错题一键生成同类新题并立刻创建二次测试会话。
     */
    suspend fun generateSimilarQuizFromSession(
        parentSessionId: Long,
        questionCount: Int,
        pointsPerQuestion: Double,
        timerLimitMinutes: Int,
    ): Long {
        val (parentSession, reviews, _) = loadSessionReview(parentSessionId) ?: error("原试卷记录不存在")
        val wrongReviews = reviews.filter { !it.record.isCorrect }
        require(wrongReviews.isNotEmpty()) { "本次交卷没有错题" }

        val targetKnowledgePoints = wrongReviews.map { it.question.knowledgePoint }.distinct()
        val relatedReviews = reviews.filter { it.question.knowledgePoint in targetKnowledgePoints }
        val parentWeakAccuracy = if (relatedReviews.isNotEmpty()) {
            relatedReviews.count { it.record.isCorrect }.toDouble() / relatedReviews.size.toDouble()
        } else 0.0

        val seeds = wrongReviews.map { r ->
            WrongQuestionForAi(
                questionId = r.question.id,
                stem = r.question.stem,
                options = r.question.options,
                userSelected = r.selectedAnswers,
                correctAnswers = r.question.correctAnswers,
                knowledgePoint = r.question.knowledgePoint,
                baseExplanation = r.question.baseExplanation,
            )
        }

        val settings = settingsStore.state.value
        val generated = geminiApiClient.generateSimilarQuestions(
            apiKey = secureKeyStore.getApiKey(),
            baseUrl = settings.effectiveBaseUrl,
            model = settings.geminiModel,
            seedQuestions = seeds,
            count = questionCount,
        )
        require(generated.isNotEmpty()) { "未能生成有效题目，请重试" }

        val newSetTitle = "${parentSession.quizSetTitle} · 二次巩固(${generated.size}题)"
        val newSetId = saveImportedQuizSet(
            title = newSetTitle,
            description = "基于错题知识点生成：${targetKnowledgePoints.joinToString("、")}",
            sourceType = "SIMILAR_AI",
            drafts = generated,
            pointsPerQuestion = pointsPerQuestion,
            timerLimitMinutes = timerLimitMinutes,
            isSimilarGenerated = true,
            parentSessionId = parentSessionId,
        )

        return startQuizSetSession(
            quizSetId = newSetId,
            mode = PracticeMode.EXAM,
            pointsPerQuestion = pointsPerQuestion,
            timerLimitMinutes = timerLimitMinutes,
            parentSessionId = parentSessionId,
            parentWeakKnowledgePoints = targetKnowledgePoints,
            parentWeakAccuracy = parentWeakAccuracy,
            parentTotalScore = parentSession.totalScore,
            parentMaxScore = parentSession.maxScore,
        )
    }

    /**
     * 基于错题本选定知识点生成同类新题并开始二次测试。
     */
    suspend fun generateSimilarQuizFromWrongQuestions(
        wrongItems: List<WrongQuestionUiItem>,
        questionCount: Int,
        pointsPerQuestion: Double,
        timerLimitMinutes: Int,
    ): Long {
        require(wrongItems.isNotEmpty()) { "没有可用的错题种子" }
        val seeds = wrongItems.map { w ->
            WrongQuestionForAi(
                questionId = w.row.questionId,
                stem = w.row.stem,
                options = w.options,
                userSelected = emptyList(),
                correctAnswers = w.correctAnswers,
                knowledgePoint = w.row.knowledgePoint,
                baseExplanation = w.row.baseExplanation,
            )
        }
        val kps = wrongItems.map { it.row.knowledgePoint }.distinct()
        val settings = settingsStore.state.value
        val generated = geminiApiClient.generateSimilarQuestions(
            apiKey = secureKeyStore.getApiKey(),
            baseUrl = settings.effectiveBaseUrl,
            model = settings.geminiModel,
            seedQuestions = seeds,
            count = questionCount,
        )
        require(generated.isNotEmpty()) { "未能生成有效题目，请重试" }

        val title = if (kps.size == 1) {
            "同类强化 · ${kps.first()}(${generated.size}题)"
        } else {
            "错题知识点强化(${generated.size}题)"
        }
        val newSetId = saveImportedQuizSet(
            title = title,
            description = "针对错题本知识点生成：${kps.joinToString("、")}",
            sourceType = "SIMILAR_AI",
            drafts = generated,
            pointsPerQuestion = pointsPerQuestion,
            timerLimitMinutes = timerLimitMinutes,
            isSimilarGenerated = true,
        )
        return startQuizSetSession(
            quizSetId = newSetId,
            mode = PracticeMode.EXAM,
            pointsPerQuestion = pointsPerQuestion,
            timerLimitMinutes = timerLimitMinutes,
        )
    }

    suspend fun setWrongMastered(questionId: Long, mastered: Boolean) {
        db.wrongQuestionDao().setMastered(questionId, mastered)
    }

    suspend fun deleteWrongRecord(questionId: Long) {
        db.wrongQuestionDao().deleteByQuestionId(questionId)
    }
}
