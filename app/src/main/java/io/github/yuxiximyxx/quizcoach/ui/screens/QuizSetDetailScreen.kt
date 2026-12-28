package io.github.yuxiximyxx.quizcoach.ui.screens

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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yuxiximyxx.quizcoach.data.db.QuestionType
import io.github.yuxiximyxx.quizcoach.data.db.QuizSetEntity
import io.github.yuxiximyxx.quizcoach.data.parser.LocalQuestionParser
import io.github.yuxiximyxx.quizcoach.data.parser.ParsedQuestionDraft
import io.github.yuxiximyxx.quizcoach.data.repo.QuestionModel
import io.github.yuxiximyxx.quizcoach.data.repo.QuizRepository
import io.github.yuxiximyxx.quizcoach.ui.components.MarkdownText
import io.github.yuxiximyxx.quizcoach.ui.glass.GlassActionButton
import io.github.yuxiximyxx.quizcoach.ui.glass.GlassToast
import io.github.yuxiximyxx.quizcoach.ui.glass.QuizDangerColor
import io.github.yuxiximyxx.quizcoach.ui.glass.QuizSuccessColor
import io.github.yuxiximyxx.quizcoach.ui.glass.ResponsiveContentContainer
import io.github.yuxiximyxx.quizcoach.ui.glass.SubpageScaffold
import io.github.yuxiximyxx.quizcoach.ui.glass.topBarGlassBackdrop
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun QuizSetDetailScreen(
    quizSetId: Long,
    repository: QuizRepository,
    onBack: () -> Unit,
    onStartPractice: (id: Long, title: String, pointsPerQuestion: Double, timerLimitMinutes: Int) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var quizSet by remember(quizSetId) { mutableStateOf<QuizSetEntity?>(null) }
    val entities by repository.observeQuestionsBySet(quizSetId).collectAsState(initial = emptyList())
    val questions = remember(entities) { entities.map { repository.toQuestionModel(it) } }
    var editingQuestion by remember { mutableStateOf<QuestionModel?>(null) }
    var addingNew by remember { mutableStateOf(false) }

    LaunchedEffect(quizSetId) {
        quizSet = repository.getQuizSet(quizSetId)
    }

    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    SubpageScaffold(
        title = quizSet?.title ?: "试卷题目",
        onBack = onBack,
        actions = {
            GlassActionButton(
                backdrop = topBarGlassBackdrop(),
                onClick = { addingNew = true },
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "新增题目",
                    tint = MiuixTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp),
                )
            }
            if (questions.isNotEmpty()) {
                GlassActionButton(
                    backdrop = topBarGlassBackdrop(),
                    onClick = {
                        val set = quizSet
                        onStartPractice(
                            quizSetId,
                            set?.title ?: "练习",
                            set?.pointsPerQuestion ?: 2.5,
                            set?.timerLimitMinutes ?: 60,
                        )
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "开始练习",
                        tint = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        },
    ) { topPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = topPadding + 8.dp,
                bottom = navBottom + 24.dp,
                start = 16.dp,
                end = 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (questions.isEmpty()) {
                item(key = "empty_q") {
                    ResponsiveContentContainer {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "本卷暂无题目",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MiuixTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "点右上角「+」可手动录入新题。",
                                    fontSize = 13.sp,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                }
            } else {
                itemsIndexed(questions, key = { _, q -> q.id }) { idx, q ->
                    ResponsiveContentContainer {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "第 ${idx + 1} 题",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MiuixTheme.colorScheme.primary,
                                    )
                                    SmallBadge(
                                        q.type.label,
                                        MiuixTheme.colorScheme.primary.copy(alpha = 0.12f),
                                        MiuixTheme.colorScheme.primary,
                                    )
                                    SmallBadge(
                                        q.knowledgePoint,
                                        MiuixTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                                        MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                                MarkdownText(markdown = q.stem, fontSize = 15.sp)
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    q.options.forEach { opt ->
                                        val isRight = q.correctAnswers.contains(opt.label)
                                        Text(
                                            text = "${opt.label}. ${opt.text}",
                                            fontSize = 13.sp,
                                            fontWeight = if (isRight) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (isRight) QuizSuccessColor else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                }
                                if (q.baseExplanation.isNotBlank()) {
                                    Text(
                                        text = "解析：${q.baseExplanation}",
                                        fontSize = 12.sp,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    TextButton(
                                        text = "编辑",
                                        onClick = { editingQuestion = q },
                                        modifier = Modifier.weight(1f),
                                        cornerRadius = 24.dp,
                                        minHeight = 42.dp,
                                    )
                                    TextButton(
                                        text = "删除",
                                        onClick = {
                                            scope.launch {
                                                repository.deleteQuestion(q.id)
                                                GlassToast.show("已删除第 ${idx + 1} 题")
                                            }
                                        },
                                        colors = ButtonDefaults.textButtonColors(
                                            color = QuizDangerColor.copy(alpha = 0.12f),
                                            textColor = QuizDangerColor,
                                        ),
                                        modifier = Modifier.weight(1f),
                                        cornerRadius = 24.dp,
                                        minHeight = 42.dp,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (editingQuestion != null) {
        val target = editingQuestion!!
        QuestionEditorDialog(
            show = true,
            title = "编辑题目",
            initial = ParsedQuestionDraft(
                localId = target.id.toString(),
                stem = target.stem,
                options = target.options,
                correctAnswers = target.correctAnswers,
                type = target.type,
                knowledgePoint = target.knowledgePoint,
                baseExplanation = target.baseExplanation,
            ),
            onDismiss = { editingQuestion = null },
            onSave = { updated ->
                scope.launch {
                    repository.updateQuestion(target.id, target.quizSetId, target.orderIndex, updated)
                    editingQuestion = null
                    GlassToast.show("已更新题目")
                }
            },
        )
    }

    if (addingNew) {
        QuestionEditorDialog(
            show = true,
            title = "新增题目",
            initial = ParsedQuestionDraft(
                localId = LocalQuestionParser.newId(),
                stem = "",
                options = LocalQuestionParser.defaultEmptyOptions(),
                correctAnswers = listOf("A"),
                type = QuestionType.SINGLE,
                knowledgePoint = "综合",
            ),
            onDismiss = { addingNew = false },
            onSave = { draft ->
                scope.launch {
                    repository.addQuestionToSet(quizSetId, draft)
                    addingNew = false
                    GlassToast.show("已添加新题")
                }
            },
        )
    }
}
