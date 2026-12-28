package io.github.yuxiximyxx.quizcoach.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yuxiximyxx.quizcoach.data.db.ExamSessionEntity
import io.github.yuxiximyxx.quizcoach.data.repo.QuizRepository
import io.github.yuxiximyxx.quizcoach.data.repo.SecondaryComparison
import io.github.yuxiximyxx.quizcoach.data.repo.SessionQuestionReview
import io.github.yuxiximyxx.quizcoach.ui.components.MarkdownText
import io.github.yuxiximyxx.quizcoach.ui.glass.GlassDialog
import io.github.yuxiximyxx.quizcoach.ui.glass.GlassSegmentedControl
import io.github.yuxiximyxx.quizcoach.ui.glass.GlassToast
import io.github.yuxiximyxx.quizcoach.ui.glass.LocalPageBackdrop
import io.github.yuxiximyxx.quizcoach.ui.glass.QuizDangerColor
import io.github.yuxiximyxx.quizcoach.ui.glass.QuizSuccessColor
import io.github.yuxiximyxx.quizcoach.ui.glass.QuizWarningColor
import io.github.yuxiximyxx.quizcoach.ui.glass.ResponsiveContentContainer
import io.github.yuxiximyxx.quizcoach.ui.glass.SectionTitle
import io.github.yuxiximyxx.quizcoach.ui.glass.SubpageScaffold
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.Locale

@Composable
fun ResultReviewScreen(
    sessionId: Long,
    hasApiKey: Boolean,
    repository: QuizRepository,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTutorChat: (questionId: Long, sessionId: Long, selected: List<String>, wrongReason: String?, concept: String?) -> Unit,
    onStartSimilarSession: (Long) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var session by remember(sessionId) { mutableStateOf<ExamSessionEntity?>(null) }
    var reviews by remember(sessionId) { mutableStateOf<List<SessionQuestionReview>>(emptyList()) }
    var comparison by remember(sessionId) { mutableStateOf<SecondaryComparison?>(null) }

    var filterIndex by remember { mutableIntStateOf(0) } // 0=仅错题, 1=全部
    var aiLoading by remember { mutableStateOf(false) }
    var aiError by remember { mutableStateOf<String?>(null) }
    var autoTriggered by remember(sessionId) { mutableStateOf(false) }

    var showSimilarDialog by remember { mutableStateOf(false) }
    var similarCountText by remember { mutableStateOf("6") }
    var similarPointsText by remember { mutableStateOf("2.5") }
    var similarTimerText by remember { mutableStateOf("30") }
    var generatingSimilar by remember { mutableStateOf(false) }

    suspend fun reload() {
        val loaded = repository.loadSessionReview(sessionId) ?: return
        session = loaded.first
        reviews = loaded.second
        comparison = loaded.third
    }

    fun triggerAiExplain() {
        if (!hasApiKey) {
            GlassToast.show("请先在设置页填写 Gemini API Key")
            return
        }
        if (aiLoading) return
        aiLoading = true
        aiError = null
        scope.launch {
            runCatching {
                repository.explainWrongQuestionsForSession(sessionId)
            }.onSuccess {
                reload()
                aiLoading = false
            }.onFailure { err ->
                aiLoading = false
                aiError = err.message ?: "Gemini 讲解生成失败"
            }
        }
    }

    LaunchedEffect(sessionId, hasApiKey) {
        reload()
        val wrongMissingAi = reviews.any { !it.record.isCorrect && it.record.aiWrongReason.isNullOrBlank() }
        if (reviews.none { !it.record.isCorrect }) {
            filterIndex = 1 // 全对时直接展示全部
        }
        if (hasApiKey && wrongMissingAi && !autoTriggered) {
            autoTriggered = true
            triggerAiExplain()
        }
    }

    val wrongList = remember(reviews) { reviews.filter { !it.record.isCorrect } }
    val shownList = if (filterIndex == 0 && wrongList.isNotEmpty()) wrongList else reviews
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    SubpageScaffold(
        title = "交卷批改与答疑",
        onBack = onBack,
    ) { topPadding ->
        val s = session
        if (s == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("正在加载成绩…", color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            }
            return@SubpageScaffold
        }

        val accuracy = if (s.totalQuestions > 0) s.correctCount * 100.0 / s.totalQuestions else 0.0

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = topPadding + 8.dp,
                bottom = navBottom + 28.dp,
                start = 16.dp,
                end = 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ── 成绩总览卡 ──
            item(key = "score_summary") {
                ResponsiveContentContainer {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = s.quizSetTitle,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Bottom,
                            ) {
                                Text(
                                    text = formatScore(s.totalScore),
                                    fontSize = 40.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (accuracy >= 60.0) MiuixTheme.colorScheme.primary else QuizDangerColor,
                                )
                                Text(
                                    text = " / ${formatScore(s.maxScore)} 分",
                                    fontSize = 16.sp,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    modifier = Modifier.padding(bottom = 6.dp),
                                )
                                Spacer(Modifier.weight(1f))
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "正确率 ${String.format(Locale.US, "%.1f", accuracy)}%",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MiuixTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "对 ${s.correctCount} · 错 ${wrongList.size} · 用时 ${formatDuration(s.elapsedSeconds)}",
                                        fontSize = 12.sp,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }

                            if (wrongList.isNotEmpty()) {
                                TextButton(
                                    text = if (generatingSimilar) "正在生成类似题…" else "基于错题知识点生成类似题二次测试",
                                    enabled = !generatingSimilar,
                                    onClick = {
                                        if (!hasApiKey) {
                                            GlassToast.show("该功能需先配置 Gemini API Key")
                                            onOpenSettings()
                                        } else {
                                            similarCountText = wrongList.size.coerceIn(5, 15).toString()
                                            similarPointsText = formatScore(s.pointsPerQuestion)
                                            similarTimerText = (s.timerLimitSeconds / 60).coerceIn(0, 300).toString()
                                            showSimilarDialog = true
                                        }
                                    },
                                    colors = ButtonDefaults.textButtonColorsPrimary(),
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = 24.dp,
                                    minHeight = 48.dp,
                                )
                            }
                        }
                    }
                }
            }

            // ── 二次测试对比卡片 ──
            if (comparison != null) {
                val cmp = comparison!!
                item(key = "secondary_comparison") {
                    ResponsiveContentContainer {
                        SecondaryComparisonCard(cmp)
                    }
                }
            }

            // ── Gemini 错题讲解状态卡 ──
            if (wrongList.isNotEmpty()) {
                item(key = "ai_status_card") {
                    ResponsiveContentContainer {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                when {
                                    !hasApiKey -> {
                                        Text(
                                            text = "本地批改已完成（未配置 API Key）",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = QuizWarningColor,
                                        )
                                        Text(
                                            text = "错题已标红并显示正确答案。填写 Gemini API Key 后，即可自动获取每题错因分析、正确概念、记忆口诀及追问答疑。",
                                            fontSize = 13.sp,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                        TextButton(
                                            text = "去设置填写 API Key",
                                            onClick = onOpenSettings,
                                            cornerRadius = 24.dp,
                                            minHeight = 44.dp,
                                        )
                                    }

                                    aiLoading -> {
                                        Text(
                                            text = "Gemini 正在逐题分析 ${wrongList.size} 道错题…",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MiuixTheme.colorScheme.primary,
                                        )
                                        Text(
                                            text = "正在生成错因、正确概念与记忆口诀，完成后自动落库可随时在错题本回看。",
                                            fontSize = 13.sp,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }

                                    aiError != null -> {
                                        Text(
                                            text = "AI 错题讲解请求失败",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = QuizDangerColor,
                                        )
                                        Text(
                                            text = aiError!!,
                                            fontSize = 13.sp,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                        TextButton(
                                            text = "重试生成讲解",
                                            onClick = ::triggerAiExplain,
                                            colors = ButtonDefaults.textButtonColorsPrimary(),
                                            cornerRadius = 24.dp,
                                            minHeight = 44.dp,
                                        )
                                    }

                                    wrongList.any { it.record.aiWrongReason.isNullOrBlank() } -> {
                                        Text(
                                            text = "部分错题尚未生成 AI 讲解",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MiuixTheme.colorScheme.onSurface,
                                        )
                                        TextButton(
                                            text = "立即生成 Gemini 错题讲解",
                                            onClick = ::triggerAiExplain,
                                            colors = ButtonDefaults.textButtonColorsPrimary(),
                                            cornerRadius = 24.dp,
                                            minHeight = 44.dp,
                                        )
                                    }

                                    else -> {
                                        Text(
                                            text = "Gemini 已完成全部 ${wrongList.size} 道错题的逐题讲解",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = QuizSuccessColor,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ── 错题/全部切换 ──
            if (wrongList.isNotEmpty()) {
                item(key = "review_filter") {
                    ResponsiveContentContainer {
                        GlassSegmentedControl(
                            labels = listOf("错题 (${wrongList.size})", "全部 (${reviews.size})"),
                            selectedIndex = filterIndex,
                            onSelect = { filterIndex = it },
                            backdrop = LocalPageBackdrop.current,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            item(key = "review_section_title") {
                ResponsiveContentContainer {
                    SectionTitle(
                        text = if (filterIndex == 0 && wrongList.isNotEmpty()) "错题详解" else "逐题批改",
                        insideMargin = PaddingValues(start = 4.dp, top = 4.dp, bottom = 0.dp),
                    )
                }
            }

            itemsIndexed(shownList, key = { _, item -> item.record.id }) { idx, item ->
                ResponsiveContentContainer {
                    ReviewQuestionCard(
                        displayIndex = idx + 1,
                        item = item,
                        onAskFollowUp = {
                            onOpenTutorChat(
                                item.question.id,
                                sessionId,
                                item.selectedAnswers,
                                item.record.aiWrongReason,
                                item.record.aiCorrectConcept,
                            )
                        },
                    )
                }
            }
        }
    }

    // 类似题二次测试数量配置弹窗
    GlassDialog(
        show = showSimilarDialog,
        title = "生成类似题二次测试",
        onDismiss = { if (!generatingSimilar) showSimilarDialog = false },
    ) {
        val targetKps = wrongList.map { it.question.knowledgePoint }.distinct()
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "将针对本次错题涉及的 ${targetKps.size} 个薄弱知识点（${targetKps.take(4).joinToString("、")}${if (targetKps.size > 4) "等" else ""}）由 Gemini 命制同类新题，交卷后自动与本次得分对比。",
                fontSize = 13.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            TextField(
                value = similarCountText,
                onValueChange = { similarCountText = it.filter { ch -> ch.isDigit() } },
                label = "新题数量（1-30）",
                singleLine = true,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextField(
                    value = similarPointsText,
                    onValueChange = { similarPointsText = it },
                    label = "每题分值",
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                TextField(
                    value = similarTimerText,
                    onValueChange = { similarTimerText = it.filter { ch -> ch.isDigit() } },
                    label = "计时(分钟,0不限)",
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(modifier = Modifier.fillMaxWidth()) {
                TextButton(
                    text = "取消",
                    enabled = !generatingSimilar,
                    onClick = { showSimilarDialog = false },
                    modifier = Modifier.weight(1f),
                    cornerRadius = 24.dp,
                    minHeight = 48.dp,
                )
                Spacer(Modifier.width(12.dp))
                TextButton(
                    text = if (generatingSimilar) "生成中…" else "开始生成",
                    enabled = !generatingSimilar,
                    onClick = {
                        val count = similarCountText.toIntOrNull()?.coerceIn(1, 30) ?: 6
                        val pts = similarPointsText.toDoubleOrNull()?.coerceIn(0.5, 100.0)
                            ?: (session?.pointsPerQuestion ?: 2.5)
                        val mins = similarTimerText.toIntOrNull()?.coerceIn(0, 300) ?: 0
                        generatingSimilar = true
                        scope.launch {
                            runCatching {
                                repository.generateSimilarQuizFromSession(
                                    parentSessionId = sessionId,
                                    questionCount = count,
                                    pointsPerQuestion = pts,
                                    timerLimitMinutes = mins,
                                )
                            }.onSuccess { newSessionId ->
                                generatingSimilar = false
                                showSimilarDialog = false
                                onStartSimilarSession(newSessionId)
                            }.onFailure { err ->
                                generatingSimilar = false
                                GlassToast.show(err.message ?: "生成类似题失败", long = true)
                            }
                        }
                    },
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                    cornerRadius = 24.dp,
                    minHeight = 48.dp,
                )
            }
        }
    }
}

@Composable
private fun SecondaryComparisonCard(cmp: SecondaryComparison) {
    val weakDiffPct = (cmp.currentAccuracy - cmp.parentWeakAccuracy) * 100.0
    val overallDiffPct = (cmp.currentAccuracy - cmp.parentOverallAccuracy) * 100.0
    val improved = weakDiffPct >= 0.0

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.25.dp, MiuixTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(16.dp)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "二次巩固得分对比",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MiuixTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.weight(1f))
                SmallBadge(
                    text = String.format(Locale.US, "薄弱点 %+.1f%%", weakDiffPct),
                    bg = (if (improved) QuizSuccessColor else QuizDangerColor).copy(alpha = 0.14f),
                    fg = if (improved) QuizSuccessColor else QuizDangerColor,
                )
            }
            Text(
                text = "对比原卷：${cmp.parentSessionTitle}",
                fontSize = 12.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text("原卷表现", fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    Text(
                        text = "${formatScore(cmp.parentTotalScore)}/${formatScore(cmp.parentMaxScore)} 分",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "总正确率 ${String.format(Locale.US, "%.0f", cmp.parentOverallAccuracy * 100)}%\n薄弱点 ${String.format(Locale.US, "%.0f", cmp.parentWeakAccuracy * 100)}%",
                        fontSize = 11.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.10f))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text("本次二测", fontSize = 12.sp, color = MiuixTheme.colorScheme.primary)
                    Text(
                        text = "${formatScore(cmp.currentScore)}/${formatScore(cmp.currentMaxScore)} 分",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MiuixTheme.colorScheme.primary,
                    )
                    Text(
                        text = "本次正确率 ${String.format(Locale.US, "%.0f", cmp.currentAccuracy * 100)}%\n较原卷 ${String.format(Locale.US, "%+.0f", overallDiffPct)}%",
                        fontSize = 11.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
            if (cmp.targetKnowledgePoints.isNotEmpty()) {
                Text(
                    text = "覆盖知识点：${cmp.targetKnowledgePoints.joinToString("、")}",
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

@Composable
private fun ReviewQuestionCard(
    displayIndex: Int,
    item: SessionQuestionReview,
    onAskFollowUp: () -> Unit,
) {
    val wrong = !item.record.isCorrect
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (wrong) {
                    Modifier.border(1.25.dp, QuizDangerColor.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                } else {
                    Modifier
                },
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SmallBadge(
                    text = if (wrong) "错题" else "正确",
                    bg = (if (wrong) QuizDangerColor else QuizSuccessColor).copy(alpha = 0.14f),
                    fg = if (wrong) QuizDangerColor else QuizSuccessColor,
                )
                SmallBadge(
                    text = item.question.type.label,
                    bg = MiuixTheme.colorScheme.primary.copy(alpha = 0.12f),
                    fg = MiuixTheme.colorScheme.primary,
                )
                SmallBadge(
                    text = item.question.knowledgePoint,
                    bg = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                    fg = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "+${formatScore(item.record.earnedScore)} 分",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (wrong) QuizDangerColor else QuizSuccessColor,
                )
            }

            MarkdownText(
                markdown = "$displayIndex. ${item.question.stem}",
                fontSize = 15.sp,
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                item.question.options.forEach { opt ->
                    val chosen = item.selectedAnswers.contains(opt.label)
                    val right = item.question.correctAnswers.contains(opt.label)
                    val textColor = when {
                        right -> QuizSuccessColor
                        chosen && !right -> QuizDangerColor
                        else -> MiuixTheme.colorScheme.onSurfaceVariantSummary
                    }
                    Text(
                        text = "${opt.label}. ${opt.text}",
                        fontSize = 13.sp,
                        fontWeight = if (right || chosen) FontWeight.SemiBold else FontWeight.Normal,
                        color = textColor,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "你的作答：${item.selectedAnswers.joinToString("、").ifEmpty { "未答" }}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (wrong) QuizDangerColor else QuizSuccessColor,
                )
                Text(
                    text = "正确答案：${item.question.correctAnswers.joinToString("、")}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = QuizSuccessColor,
                )
            }

            if (item.question.baseExplanation.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "题库解析",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    MarkdownText(
                        markdown = item.question.baseExplanation,
                        fontSize = 13.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }

            // Gemini 结构化三段讲解：错因、正确概念、记忆口诀
            if (!item.record.aiWrongReason.isNullOrBlank() ||
                !item.record.aiCorrectConcept.isNullOrBlank() ||
                !item.record.aiMnemonic.isNullOrBlank()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.08f))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Gemini 错题精讲",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MiuixTheme.colorScheme.primary,
                    )
                    if (!item.record.aiWrongReason.isNullOrBlank()) {
                        AiExplainBlock("错因分析", item.record.aiWrongReason)
                    }
                    if (!item.record.aiCorrectConcept.isNullOrBlank()) {
                        AiExplainBlock("正确概念", item.record.aiCorrectConcept)
                    }
                    if (!item.record.aiMnemonic.isNullOrBlank()) {
                        AiExplainBlock("记忆口诀", item.record.aiMnemonic)
                    }
                }
            }

            TextButton(
                text = "追问答疑（对话式）",
                onClick = onAskFollowUp,
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
                minHeight = 44.dp,
            )
        }
    }
}

@Composable
private fun AiExplainBlock(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = MiuixTheme.colorScheme.onSurface,
        )
        MarkdownText(
            markdown = body,
            fontSize = 13.sp,
            lineHeight = 20.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}
