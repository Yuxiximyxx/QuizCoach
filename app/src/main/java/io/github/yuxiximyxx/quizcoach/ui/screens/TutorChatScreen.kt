package io.github.yuxiximyxx.quizcoach.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import io.github.yuxiximyxx.quizcoach.data.repo.QuestionModel
import io.github.yuxiximyxx.quizcoach.data.repo.QuizRepository
import io.github.yuxiximyxx.quizcoach.ui.components.MarkdownText
import io.github.yuxiximyxx.quizcoach.ui.glass.GlassToast
import io.github.yuxiximyxx.quizcoach.ui.glass.QuizSuccessColor
import io.github.yuxiximyxx.quizcoach.ui.glass.QuizWarningColor
import io.github.yuxiximyxx.quizcoach.ui.glass.ResponsiveContentContainer
import io.github.yuxiximyxx.quizcoach.ui.glass.SubpageScaffold
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun TutorChatScreen(
    questionId: Long,
    sessionId: Long?,
    userSelected: List<String>,
    priorWrongReason: String?,
    priorCorrectConcept: String?,
    hasApiKey: Boolean,
    repository: QuizRepository,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val messages by repository.observeTutorChat(questionId).collectAsState(initial = emptyList())
    var question by remember(questionId) { mutableStateOf<QuestionModel?>(null) }
    var resolvedWrongReason by remember(questionId, priorWrongReason) { mutableStateOf(priorWrongReason) }
    var resolvedConcept by remember(questionId, priorCorrectConcept) { mutableStateOf(priorCorrectConcept) }
    var inputText by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var expandedQuestion by remember { mutableStateOf(true) }
    val listState = rememberLazyListState()

    LaunchedEffect(questionId) {
        question = repository.getQuestionModelById(questionId)
        val latestAi = repository.getLatestAiExplanationForQuestion(questionId)
        if (resolvedWrongReason.isNullOrBlank()) resolvedWrongReason = latestAi?.aiWrongReason
        if (resolvedConcept.isNullOrBlank()) resolvedConcept = latestAi?.aiCorrectConcept
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size)
        }
    }

    fun send(text: String) {
        val msg = text.trim()
        if (msg.isEmpty() || sending) return
        if (!hasApiKey) {
            GlassToast.show("请先在设置页填写 Gemini API Key")
            return
        }
        sending = true
        inputText = ""
        scope.launch {
            runCatching {
                repository.sendTutorFollowUp(
                    questionId = questionId,
                    sessionId = sessionId,
                    userSelected = userSelected,
                    priorWrongReason = resolvedWrongReason,
                    priorCorrectConcept = resolvedConcept,
                    userMessage = msg,
                )
            }.onFailure { err ->
                GlassToast.show(err.message ?: "发送追问失败", long = true)
            }
            sending = false
        }
    }

    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val starterPrompts = listOf(
        "为什么不能选我当时选的选项？",
        "举个通俗例子讲讲这个知识点",
        "帮我对比几个易混淆概念",
        "再给我一句更好记的口诀",
    )

    SubpageScaffold(
        title = "追问答疑",
        onBack = onBack,
    ) { topPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(
                    top = topPadding + 8.dp,
                    bottom = 16.dp,
                    start = 16.dp,
                    end = 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // 顶部原题上下文摘要卡
                item(key = "question_context") {
                    ResponsiveContentContainer {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { expandedQuestion = !expandedQuestion }
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "当前题目（点此${if (expandedQuestion) "收起" else "展开"}）",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MiuixTheme.colorScheme.primary,
                                    )
                                    Spacer(Modifier.weight(1f))
                                    question?.let {
                                        SmallBadge(
                                            it.knowledgePoint,
                                            MiuixTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                                            MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                }
                                val q = question
                                if (q != null && expandedQuestion) {
                                    MarkdownText(markdown = q.stem, fontSize = 14.sp)
                                    q.options.forEach { opt ->
                                        val isRight = q.correctAnswers.contains(opt.label)
                                        Text(
                                            text = "${opt.label}. ${opt.text}",
                                            fontSize = 13.sp,
                                            color = if (isRight) QuizSuccessColor else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                    Text(
                                        text = "正确答案：${q.correctAnswers.joinToString("、")}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = QuizSuccessColor,
                                    )
                                }
                            }
                        }
                    }
                }

                if (!hasApiKey) {
                    item(key = "no_key_tip") {
                        ResponsiveContentContainer {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "未配置 Gemini API Key",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = QuizWarningColor,
                                    )
                                    Text(
                                        text = "配置 API Key 后即可就本题与 Gemini 进行多轮对话答疑，记录会自动本地保存。",
                                        fontSize = 13.sp,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                    TextButton(
                                        text = "去设置填写 Key",
                                        onClick = onOpenSettings,
                                        colors = ButtonDefaults.textButtonColorsPrimary(),
                                        cornerRadius = 24.dp,
                                        minHeight = 44.dp,
                                    )
                                }
                            }
                        }
                    }
                }

                if (messages.isEmpty() && hasApiKey) {
                    item(key = "empty_chat") {
                        ResponsiveContentContainer {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "哪里没听懂？随时追问",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MiuixTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "点下方快捷追问，或直接输入你的疑惑。对话记录会持久化保存，下次在错题本里仍可回看。",
                                        fontSize = 13.sp,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        }
                    }
                }

                items(messages, key = { it.id }) { msg ->
                    ResponsiveContentContainer {
                        val isUser = msg.role == "user"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.88f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (isUser) {
                                            MiuixTheme.colorScheme.primary
                                        } else {
                                            MiuixTheme.colorScheme.surfaceContainer
                                        },
                                    )
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                            ) {
                                MarkdownText(
                                    markdown = msg.content,
                                    fontSize = 14.sp,
                                    lineHeight = 21.sp,
                                    color = if (isUser) Color.White else MiuixTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                if (sending) {
                    item(key = "sending_indicator") {
                        ResponsiveContentContainer {
                            Text(
                                text = "Gemini 正在思考回复…",
                                fontSize = 13.sp,
                                color = MiuixTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                    }
                }
            }

            // 底部快捷追问胶囊 + 输入栏
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MiuixTheme.colorScheme.surface)
                    .padding(top = 8.dp, bottom = navBottom + 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    starterPrompts.forEach { prompt ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .background(MiuixTheme.colorScheme.surfaceContainer)
                                .clickable(enabled = !sending && hasApiKey) { send(prompt) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = prompt,
                                fontSize = 12.sp,
                                color = MiuixTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                ResponsiveContentContainer {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            label = if (hasApiKey) "输入追问内容…" else "请先在设置配置 API Key",
                            singleLine = false,
                            maxLines = 4,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(10.dp))
                        TextButton(
                            text = if (sending) "…" else "发送",
                            enabled = !sending && hasApiKey && inputText.isNotBlank(),
                            onClick = { send(inputText) },
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                            cornerRadius = 24.dp,
                            minHeight = 48.dp,
                        )
                    }
                }
            }
        }
    }
}
