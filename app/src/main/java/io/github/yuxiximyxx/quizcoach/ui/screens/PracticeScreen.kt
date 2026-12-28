package io.github.yuxiximyxx.quizcoach.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import io.github.yuxiximyxx.quizcoach.data.db.PracticeMode
import io.github.yuxiximyxx.quizcoach.data.db.QuestionType
import io.github.yuxiximyxx.quizcoach.data.repo.ActivePracticeData
import io.github.yuxiximyxx.quizcoach.data.repo.QuizRepository
import io.github.yuxiximyxx.quizcoach.ui.components.MarkdownText
import io.github.yuxiximyxx.quizcoach.ui.glass.GlassActionButton
import io.github.yuxiximyxx.quizcoach.ui.glass.GlassDialog
import io.github.yuxiximyxx.quizcoach.ui.glass.GlassSegmentedControl
import io.github.yuxiximyxx.quizcoach.ui.glass.GlassToast
import io.github.yuxiximyxx.quizcoach.ui.glass.LocalPageBackdrop
import io.github.yuxiximyxx.quizcoach.ui.glass.QuizDangerColor
import io.github.yuxiximyxx.quizcoach.ui.glass.QuizSuccessColor
import io.github.yuxiximyxx.quizcoach.ui.glass.QuizWarningColor
import io.github.yuxiximyxx.quizcoach.ui.glass.ResponsiveContentContainer
import io.github.yuxiximyxx.quizcoach.ui.glass.SubpageScaffold
import io.github.yuxiximyxx.quizcoach.ui.glass.topBarGlassBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.Locale

/** 开考配置玻璃弹窗：可选模拟考试/背题练习、考试时长、每题分值。 */
@Composable
fun StartPracticeConfigDialog(
    show: Boolean,
    quizTitle: String,
    defaultPoints: Double,
    defaultTimerMinutes: Int,
    onDismiss: () -> Unit,
    onStart: (mode: PracticeMode, points: Double, timerMinutes: Int) -> Unit,
) {
    var modeIndex by remember(show) { mutableIntStateOf(0) }
    var pointsText by remember(show, defaultPoints) { mutableStateOf(formatScore(defaultPoints)) }
    var timerText by remember(show, defaultTimerMinutes) { mutableStateOf(defaultTimerMinutes.toString()) }

    GlassDialog(
        show = show,
        title = "开始练习",
        onDismiss = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = quizTitle,
                fontSize = 14.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )

            GlassSegmentedControl(
                labels = listOf("模拟考试", "背题练习"),
                selectedIndex = modeIndex,
                onSelect = { modeIndex = it },
                backdrop = LocalPageBackdrop.current,
                modifier = Modifier.fillMaxWidth(),
            )

            Text(
                text = if (modeIndex == 0) {
                    "交卷后统一判分、生成错题本并触发 AI 错题讲解。"
                } else {
                    "每题作答后可立刻核对答案与解析，交卷同样记录成绩与错题。"
                },
                fontSize = 12.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )

            TextField(
                value = pointsText,
                onValueChange = { pointsText = it },
                label = "每题分值（默认 2.5）",
                singleLine = true,
            )

            TextField(
                value = timerText,
                onValueChange = { timerText = it.filter { ch -> ch.isDigit() } },
                label = "计时时长（分钟，0 为不限时）",
                singleLine = true,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
            ) {
                TextButton(
                    text = "取消",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    cornerRadius = 24.dp,
                    minHeight = 48.dp,
                )
                Spacer(Modifier.width(12.dp))
                TextButton(
                    text = "开始",
                    onClick = {
                        val pts = pointsText.toDoubleOrNull()?.coerceIn(0.5, 100.0) ?: defaultPoints
                        val mins = timerText.toIntOrNull()?.coerceIn(0, 300) ?: defaultTimerMinutes
                        val mode = if (modeIndex == 1) PracticeMode.STUDY else PracticeMode.EXAM
                        onStart(mode, pts, mins)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PracticeScreen(
    sessionId: Long,
    repository: QuizRepository,
    onExitSaved: () -> Unit,
    onSubmitted: (Long) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var practiceData by remember(sessionId) { mutableStateOf<ActivePracticeData?>(null) }
    var currentIndex by remember(sessionId) { mutableIntStateOf(0) }
    var elapsedSeconds by remember(sessionId) { mutableIntStateOf(0) }
    val selectedMap = remember(sessionId) { mutableStateMapOf<Long, List<String>>() }
    val revealedInStudy = remember(sessionId) { mutableStateMapOf<Long, Boolean>() }

    var showAnswerSheet by remember { mutableStateOf(false) }
    var showSubmitConfirm by remember { mutableStateOf(false) }
    var showTimerExpired by remember { mutableStateOf(false) }
    var timerExpiredHandled by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }

    LaunchedEffect(sessionId) {
        val loaded = repository.loadPracticeSession(sessionId)
        practiceData = loaded
        if (loaded != null) {
            currentIndex = loaded.session.currentQuestionIndex
                .coerceIn(0, (loaded.questions.size - 1).coerceAtLeast(0))
            elapsedSeconds = loaded.session.elapsedSeconds
            selectedMap.clear()
            selectedMap.putAll(loaded.selectedMap)
        }
    }

    val data = practiceData
    val session = data?.session
    val questions = data?.questions.orEmpty()
    val currentQuestion = questions.getOrNull(currentIndex)
    val isStudyMode = PracticeMode.fromName(session?.mode) == PracticeMode.STUDY

    // 计时器：每秒推进并每 15 秒静默保存断点
    LaunchedEffect(sessionId, session != null, submitting) {
        val s = session ?: return@LaunchedEffect
        while (!submitting) {
            delay(1000L)
            elapsedSeconds += 1
            if (elapsedSeconds % 15 == 0) {
                repository.saveProgress(sessionId, currentIndex, elapsedSeconds, selectedMap.toMap())
            }
            if (s.timerLimitSeconds > 0 && elapsedSeconds >= s.timerLimitSeconds && !timerExpiredHandled) {
                timerExpiredHandled = true
                showTimerExpired = true
            }
        }
    }

    fun exitAndSave() {
        if (submitting) return
        scope.launch {
            repository.saveProgress(sessionId, currentIndex, elapsedSeconds, selectedMap.toMap())
            GlassToast.show("作答进度已自动保存，首页可随时续做")
            onExitSaved()
        }
    }

    fun doSubmit() {
        if (submitting) return
        submitting = true
        showSubmitConfirm = false
        showTimerExpired = false
        scope.launch {
            runCatching {
                repository.submitSession(sessionId, elapsedSeconds, selectedMap.toMap())
            }.onSuccess {
                onSubmitted(sessionId)
            }.onFailure { err ->
                submitting = false
                GlassToast.show(err.message ?: "交卷失败，请重试", long = true)
            }
        }
    }

    BackHandler(onBack = ::exitAndSave)

    DisposableEffect(sessionId) {
        onDispose {
            if (!submitting) {
                scope.launch {
                    repository.saveProgress(sessionId, currentIndex, elapsedSeconds, selectedMap.toMap())
                }
            }
        }
    }

    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val answeredCount = questions.count { !selectedMap[it.id].isNullOrEmpty() }
    val timerLimit = session?.timerLimitSeconds ?: 0
    val remainingSeconds = if (timerLimit > 0) (timerLimit - elapsedSeconds).coerceAtLeast(0) else elapsedSeconds
    val timerText = if (timerLimit > 0) formatDuration(remainingSeconds) else formatDuration(elapsedSeconds)
    val timerColor = when {
        timerLimit > 0 && remainingSeconds == 0 -> QuizDangerColor
        timerLimit > 0 && remainingSeconds <= 300 -> QuizWarningColor
        else -> MiuixTheme.colorScheme.onSurface
    }

    SubpageScaffold(
        title = if (questions.isNotEmpty()) "${currentIndex + 1} / ${questions.size}" else "练习中",
        onBack = ::exitAndSave,
        actions = {
            GlassActionButton(
                backdrop = topBarGlassBackdrop(),
                onClick = { showAnswerSheet = true },
            ) {
                Icon(
                    imageVector = Icons.Rounded.GridView,
                    contentDescription = "答题卡",
                    tint = MiuixTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp),
                )
            }
        },
    ) { topPadding ->
        if (currentQuestion == null || session == null) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "正在载入试卷…",
                    fontSize = 15.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            return@SubpageScaffold
        }

        val currentSelected = selectedMap[currentQuestion.id].orEmpty()
        val revealed = isStudyMode && revealedInStudy[currentQuestion.id] == true

        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        top = topPadding + 8.dp,
                        bottom = navBottom + 96.dp,
                        start = 16.dp,
                        end = 16.dp,
                    ),
            ) {
                ResponsiveContentContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        // 顶部状态条：计时 + 进度 + 模式
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (timerLimit > 0) "剩余 $timerText" else "已用 $timerText",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = timerColor,
                                )
                                Spacer(Modifier.weight(1f))
                                Text(
                                    text = "已答 $answeredCount/${questions.size} · ${PracticeMode.fromName(session.mode).label}",
                                    fontSize = 13.sp,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }

                        // 题目主卡（实色阅读层，16dp 连续角，卡内边距 16dp）
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    SmallBadge(
                                        text = currentQuestion.type.label,
                                        bg = MiuixTheme.colorScheme.primary.copy(alpha = 0.14f),
                                        fg = MiuixTheme.colorScheme.primary,
                                    )
                                    SmallBadge(
                                        text = currentQuestion.knowledgePoint,
                                        bg = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                                        fg = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        text = "${formatScore(session.pointsPerQuestion)} 分",
                                        fontSize = 12.sp,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }

                                MarkdownText(
                                    markdown = currentQuestion.stem,
                                    fontSize = 16.sp,
                                    lineHeight = 24.sp,
                                )
                            }
                        }

                        // 选项列表（同心圆角，触控高度 ≥ 52dp）
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                currentQuestion.options.forEach { opt ->
                                    val isChosen = currentSelected.contains(opt.label)
                                    val isCorrectOption = currentQuestion.correctAnswers.contains(opt.label)
                                    val bgColor = when {
                                        revealed && isCorrectOption -> QuizSuccessColor.copy(alpha = 0.14f)
                                        revealed && isChosen && !isCorrectOption -> QuizDangerColor.copy(alpha = 0.14f)
                                        isChosen -> MiuixTheme.colorScheme.primary.copy(alpha = 0.14f)
                                        else -> MiuixTheme.colorScheme.onSurface.copy(alpha = 0.04f)
                                    }
                                    val borderColor = when {
                                        revealed && isCorrectOption -> QuizSuccessColor
                                        revealed && isChosen && !isCorrectOption -> QuizDangerColor
                                        isChosen -> MiuixTheme.colorScheme.primary
                                        else -> Color.Transparent
                                    }
                                    val badgeBg = when {
                                        revealed && isCorrectOption -> QuizSuccessColor
                                        revealed && isChosen && !isCorrectOption -> QuizDangerColor
                                        isChosen -> MiuixTheme.colorScheme.primary
                                        else -> MiuixTheme.colorScheme.onSurface.copy(alpha = 0.10f)
                                    }
                                    val badgeFg = if (isChosen || (revealed && isCorrectOption)) {
                                        Color.White
                                    } else {
                                        MiuixTheme.colorScheme.onSurface
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 52.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(bgColor)
                                            .then(
                                                if (borderColor != Color.Transparent) {
                                                    Modifier.border(1.25.dp, borderColor, RoundedCornerShape(12.dp))
                                                } else {
                                                    Modifier
                                                },
                                            )
                                            .clickable {
                                                val next = if (currentQuestion.type == QuestionType.MULTIPLE) {
                                                    if (isChosen) currentSelected - opt.label else (currentSelected + opt.label).sorted()
                                                } else {
                                                    listOf(opt.label)
                                                }
                                                selectedMap[currentQuestion.id] = next
                                                if (isStudyMode && currentQuestion.type == QuestionType.SINGLE) {
                                                    revealedInStudy[currentQuestion.id] = true
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(badgeBg),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = opt.label,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = badgeFg,
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        MarkdownText(
                                            markdown = opt.text,
                                            fontSize = 15.sp,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }

                                if (isStudyMode && currentQuestion.type == QuestionType.MULTIPLE && !revealed) {
                                    TextButton(
                                        text = "核对本题答案",
                                        enabled = currentSelected.isNotEmpty(),
                                        onClick = { revealedInStudy[currentQuestion.id] = true },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp),
                                        cornerRadius = 24.dp,
                                        minHeight = 44.dp,
                                    )
                                }
                            }
                        }

                        // 背题模式即时反馈卡
                        if (revealed) {
                            val isRight = currentSelected.sorted() == currentQuestion.correctAnswers.sorted()
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = if (isRight) "回答正确" else "回答错误 · 正确答案：${currentQuestion.correctAnswers.joinToString("、")}",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isRight) QuizSuccessColor else QuizDangerColor,
                                    )
                                    if (currentQuestion.baseExplanation.isNotBlank()) {
                                        MarkdownText(
                                            markdown = currentQuestion.baseExplanation,
                                            fontSize = 14.sp,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 底部切题与交卷栏
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(MiuixTheme.colorScheme.surface.copy(alpha = 0.94f))
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = navBottom + 14.dp),
            ) {
                ResponsiveContentContainer {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TextButton(
                            text = "上一题",
                            enabled = currentIndex > 0,
                            onClick = { currentIndex = (currentIndex - 1).coerceAtLeast(0) },
                            modifier = Modifier.weight(1f),
                            cornerRadius = 24.dp,
                            minHeight = 48.dp,
                        )
                        if (currentIndex < questions.lastIndex) {
                            TextButton(
                                text = "下一题",
                                onClick = { currentIndex = (currentIndex + 1).coerceAtMost(questions.lastIndex) },
                                colors = ButtonDefaults.textButtonColorsPrimary(),
                                modifier = Modifier.weight(1f),
                                cornerRadius = 24.dp,
                                minHeight = 48.dp,
                            )
                        } else {
                            TextButton(
                                text = if (submitting) "交卷中…" else "交卷批改",
                                enabled = !submitting,
                                onClick = { showSubmitConfirm = true },
                                colors = ButtonDefaults.textButtonColorsPrimary(),
                                modifier = Modifier.weight(1f),
                                cornerRadius = 24.dp,
                                minHeight = 48.dp,
                            )
                        }
                    }
                }
            }
        }
    }

    // 答题卡玻璃弹窗
    GlassDialog(
        show = showAnswerSheet,
        title = "答题卡（已答 $answeredCount/${questions.size}）",
        onDismiss = { showAnswerSheet = false },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                questions.forEachIndexed { idx, q ->
                    val answered = !selectedMap[q.id].isNullOrEmpty()
                    val isCurrent = idx == currentIndex
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                when {
                                    isCurrent -> MiuixTheme.colorScheme.primary
                                    answered -> MiuixTheme.colorScheme.primary.copy(alpha = 0.18f)
                                    else -> MiuixTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                                },
                            )
                            .clickable {
                                currentIndex = idx
                                showAnswerSheet = false
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "${idx + 1}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = when {
                                isCurrent -> Color.White
                                answered -> MiuixTheme.colorScheme.primary
                                else -> MiuixTheme.colorScheme.onSurface
                            },
                        )
                    }
                }
            }
            TextButton(
                text = "立即交卷批改",
                onClick = {
                    showAnswerSheet = false
                    showSubmitConfirm = true
                },
                colors = ButtonDefaults.textButtonColorsPrimary(),
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
                minHeight = 48.dp,
            )
        }
    }

    // 交卷确认弹窗
    GlassDialog(
        show = showSubmitConfirm,
        title = "确认交卷？",
        onDismiss = { showSubmitConfirm = false },
    ) {
        val unanswered = questions.size - answeredCount
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                text = if (unanswered > 0) {
                    "还有 $unanswered 道题未作答，交卷后将立刻批改并统计错题。"
                } else {
                    "全部 ${questions.size} 题已完成作答，确认交卷批改？"
                },
                fontSize = 14.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                TextButton(
                    text = "继续检查",
                    onClick = { showSubmitConfirm = false },
                    modifier = Modifier.weight(1f),
                    cornerRadius = 24.dp,
                    minHeight = 48.dp,
                )
                Spacer(Modifier.width(12.dp))
                TextButton(
                    text = "立即交卷",
                    onClick = ::doSubmit,
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                    cornerRadius = 24.dp,
                    minHeight = 48.dp,
                )
            }
        }
    }

    // 倒计时结束提醒弹窗（不强丢答案）
    GlassDialog(
        show = showTimerExpired,
        title = "计时时间已到",
        onDismiss = { showTimerExpired = false },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                text = "已达设定作答时长（已答 $answeredCount/${questions.size} 题）。你可以现在交卷，或继续完成剩余题目。",
                fontSize = 14.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                TextButton(
                    text = "继续作答",
                    onClick = { showTimerExpired = false },
                    modifier = Modifier.weight(1f),
                    cornerRadius = 24.dp,
                    minHeight = 48.dp,
                )
                Spacer(Modifier.width(12.dp))
                TextButton(
                    text = "立即交卷",
                    onClick = ::doSubmit,
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                    cornerRadius = 24.dp,
                    minHeight = 48.dp,
                )
            }
        }
    }
}

fun formatDuration(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val h = safe / 3600
    val m = (safe % 3600) / 60
    val s = safe % 60
    return if (h > 0) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%02d:%02d", m, s)
    }
}
