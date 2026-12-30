package io.github.yuxiximyxx.quizcoach.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yuxiximyxx.quizcoach.data.db.PracticeMode
import io.github.yuxiximyxx.quizcoach.data.prefs.suggestedPointsPerQuestion
import io.github.yuxiximyxx.quizcoach.data.repo.QuizRepository
import io.github.yuxiximyxx.quizcoach.data.repo.WrongQuestionUiItem
import io.github.yuxiximyxx.quizcoach.ui.components.MarkdownText
import io.github.yuxiximyxx.quizcoach.ui.glass.GlassActionButton
import io.github.yuxiximyxx.quizcoach.ui.glass.GlassDialog
import io.github.yuxiximyxx.quizcoach.ui.glass.GlassSegmentedControl
import io.github.yuxiximyxx.quizcoach.ui.glass.GlassToast
import io.github.yuxiximyxx.quizcoach.ui.glass.LazyCapsuleRow
import io.github.yuxiximyxx.quizcoach.ui.glass.LocalPageBackdrop
import io.github.yuxiximyxx.quizcoach.ui.glass.LocalTopBarBackdrop
import io.github.yuxiximyxx.quizcoach.ui.glass.QuizDangerColor
import io.github.yuxiximyxx.quizcoach.ui.glass.QuizSuccessColor
import io.github.yuxiximyxx.quizcoach.ui.glass.ResponsiveContentContainer
import io.github.yuxiximyxx.quizcoach.ui.glass.SectionTitle
import io.github.yuxiximyxx.quizcoach.ui.glass.TopBarBlurHost
import io.github.yuxiximyxx.quizcoach.ui.glass.statusBarTopInset
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 错题本（按知识点归类 + 规范 6.10 悬浮知识点筛选胶囊行 + 只刷错题 + 同类题生成）。
 */
@Composable
fun WrongBookScreen(
    wrongItems: List<WrongQuestionUiItem>,
    hasApiKey: Boolean,
    bottomInset: Dp,
    glassSuppressed: Boolean,
    repository: QuizRepository,
    onPracticeWrongItems: (List<WrongQuestionUiItem>, String, PracticeMode, Double, Int) -> Unit,
    onOpenTutorChat: (Long) -> Unit,
    onStartSimilarSession: (Long) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val pageBackdrop = LocalPageBackdrop.current
    val topGlass = pageBackdrop != null && !glassSuppressed
    var tabIndex by remember { mutableIntStateOf(0) } // 0=待攻克, 1=已掌握
    val pendingItems = remember(wrongItems) { wrongItems.filter { !it.row.mastered } }
    val masteredItems = remember(wrongItems) { wrongItems.filter { it.row.mastered } }
    val activeItems = if (tabIndex == 0) pendingItems else masteredItems

    val grouped = remember(activeItems) {
        activeItems.groupBy { it.row.knowledgePoint.ifBlank { "综合" } }
            .entries
            .sortedByDescending { it.value.size }
    }

    val listState = rememberLazyListState()

    // 计算每个知识点分组标题在 LazyColumn 中的精确 item index，供规范 6.10 悬浮筛选胶囊行锚点跳转
    val hasActionCard = pendingItems.isNotEmpty() && tabIndex == 0
    val anchors = remember(grouped, hasActionCard) {
        val result = mutableListOf<Pair<String, Int>>()
        var cursor = 1 + (if (hasActionCard) 1 else 0) // 0=SegmentedControl, 1?=ActionCard
        grouped.forEach { (kp, items) ->
            result.add(kp to cursor)
            cursor += 1 + items.size
        }
        result
    }

    var pendingWrongPractice by remember { mutableStateOf<Pair<List<WrongQuestionUiItem>, String>?>(null) }
    var similarSeedItems by remember { mutableStateOf<List<WrongQuestionUiItem>?>(null) }
    var similarCountText by remember { mutableStateOf("6") }
    var similarPointsText by remember { mutableStateOf("2.5") }
    var similarPointsEdited by remember { mutableStateOf(false) }
    var similarTimerText by remember { mutableStateOf("0") }
    var generatingSimilar by remember { mutableStateOf(false) }

    val capsuleExtraBottom = if (anchors.size >= 2) 48.dp else 0.dp

    Scaffold(
        containerColor = MiuixTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets(0.dp),
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            TopBarBlurHost(
                backgroundColor = MiuixTheme.colorScheme.surface,
                initialTopBarHeight = statusBarTopInset() + 68.dp,
                topBar = {
                    val bandBackdrop = LocalTopBarBackdrop.current
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(top = 12.dp, bottom = 8.dp, start = 16.dp, end = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "错题本",
                            fontSize = 40.sp,
                            fontWeight = FontWeight.Bold,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.weight(1f))
                        if (pendingItems.isNotEmpty()) {
                            GlassActionButton(
                                backdrop = if (topGlass) (bandBackdrop ?: pageBackdrop) else null,
                                onClick = {
                                    pendingWrongPractice = pendingItems to "错题专项练习（${pendingItems.size}题）"
                                },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "只刷错题",
                                    tint = MiuixTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }
                    }
                },
            ) { topPadding ->
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = topPadding + 8.dp,
                        bottom = bottomInset + capsuleExtraBottom,
                        start = 16.dp,
                        end = 16.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "wrong_tab_switch") {
                        ResponsiveContentContainer {
                            GlassSegmentedControl(
                                labels = listOf("待攻克 (${pendingItems.size})", "已掌握 (${masteredItems.size})"),
                                selectedIndex = tabIndex,
                                onSelect = { tabIndex = it },
                                backdrop = pageBackdrop,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    if (hasActionCard) {
                        item(key = "wrong_actions") {
                            ResponsiveContentContainer {
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Text(
                                            text = "专项攻克 · 共 ${pendingItems.size} 题（${grouped.size} 个知识点）",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MiuixTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "在「只刷错题」中答对后会自动标为已掌握并移出待刷列表。",
                                            fontSize = 12.sp,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            TextButton(
                                                text = "只刷错题",
                                                onClick = {
                                                    pendingWrongPractice = pendingItems to "错题专项练习（${pendingItems.size}题）"
                                                },
                                                colors = ButtonDefaults.textButtonColorsPrimary(),
                                                modifier = Modifier.weight(1f),
                                                cornerRadius = 24.dp,
                                                minHeight = 48.dp,
                                            )
                                            TextButton(
                                                text = "AI 生成同类题",
                                                onClick = {
                                                    if (!hasApiKey) {
                                                        GlassToast.show("请先在设置页填写 TokenHub API Key")
                                                        onOpenSettings()
                                                    } else {
                                                        val c = pendingItems.size.coerceIn(5, 12)
                                                        similarCountText = c.toString()
                                                        similarPointsEdited = false
                                                        similarPointsText = formatScore(suggestedPointsPerQuestion(c))
                                                        similarTimerText = "0"
                                                        similarSeedItems = pendingItems
                                                    }
                                                },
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

                    if (grouped.isEmpty()) {
                        item(key = "empty_wrong") {
                            ResponsiveContentContainer {
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(20.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = if (tabIndex == 0) "目前没有待攻克的错题" else "还没有已掌握的错题记录",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MiuixTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = if (tabIndex == 0) {
                                                "做题交卷后，错题会自动按知识点收录到这里。"
                                            } else {
                                                "在错题练习中答对，或手动标记已掌握后，题目会归档到此处。"
                                            },
                                            fontSize = 13.sp,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        grouped.forEach { (kp, groupItems) ->
                            item(key = "kp_header_$kp") {
                                ResponsiveContentContainer {
                                    SectionTitle(
                                        text = "$kp（${groupItems.size}）",
                                        insideMargin = PaddingValues(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 0.dp),
                                        trailing = {
                                            if (tabIndex == 0) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    TextButton(
                                                        text = "刷本组",
                                                        onClick = {
                                                            pendingWrongPractice = groupItems to "错题 · $kp"
                                                        },
                                                        cornerRadius = 18.dp,
                                                        minHeight = 36.dp,
                                                    )
                                                    TextButton(
                                                        text = "同类题",
                                                        onClick = {
                                                            if (!hasApiKey) {
                                                                GlassToast.show("请先配置 TokenHub API Key")
                                                                onOpenSettings()
                                                            } else {
                                                                val c = groupItems.size.coerceIn(3, 10)
                                                                similarCountText = c.toString()
                                                                similarPointsEdited = false
                                                                similarPointsText = formatScore(suggestedPointsPerQuestion(c))
                                                                similarTimerText = "0"
                                                                similarSeedItems = groupItems
                                                            }
                                                        },
                                                        cornerRadius = 18.dp,
                                                        minHeight = 36.dp,
                                                    )
                                                }
                                            }
                                        },
                                    )
                                }
                            }
                            items(groupItems, key = { it.row.questionId }) { item ->
                                ResponsiveContentContainer {
                                    WrongItemCard(
                                        item = item,
                                        onToggleMastered = {
                                            scope.launch {
                                                val next = !item.row.mastered
                                                repository.setWrongMastered(item.row.questionId, next)
                                                GlassToast.show(if (next) "已标为掌握" else "已移回待攻克")
                                            }
                                        },
                                        onAskTutor = { onOpenTutorChat(item.row.questionId) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 规范 6.10：多知识点分组时底部悬浮玻璃筛选胶囊行
            LazyCapsuleRow(
                listState = listState,
                anchors = anchors,
                bottomInset = bottomInset,
                visible = !glassSuppressed && anchors.size >= 2,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    // 只刷错题开考配置弹窗（默认按 100/题数 预填分值、0 不限时）
    val wrongPracticeTarget = pendingWrongPractice
    StartPracticeConfigDialog(
        show = wrongPracticeTarget != null,
        quizTitle = wrongPracticeTarget?.second.orEmpty(),
        defaultPoints = suggestedPointsPerQuestion(wrongPracticeTarget?.first?.size ?: 10),
        defaultTimerMinutes = 0,
        onDismiss = { pendingWrongPractice = null },
        onStart = { mode, points, timerMinutes ->
            val target = pendingWrongPractice ?: return@StartPracticeConfigDialog
            pendingWrongPractice = null
            onPracticeWrongItems(target.first, target.second, mode, points, timerMinutes)
        },
    )

    // 错题本生成同类题弹窗
    GlassDialog(
        show = similarSeedItems != null,
        title = "针对错题知识点生成新题",
        onDismiss = { if (!generatingSimilar) similarSeedItems = null },
    ) {
        val seeds = similarSeedItems.orEmpty()
        val kps = seeds.map { it.row.knowledgePoint }.distinct()
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "知识点：${kps.joinToString("、")}（参考 ${seeds.size} 道错题）",
                fontSize = 13.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            TextField(
                value = similarCountText,
                onValueChange = { raw ->
                    val filtered = raw.filter { ch -> ch.isDigit() }
                    similarCountText = filtered
                    val parsedCount = filtered.toIntOrNull()
                    if (!similarPointsEdited && parsedCount != null && parsedCount in 1..30) {
                        similarPointsText = formatScore(suggestedPointsPerQuestion(parsedCount))
                    }
                },
                label = "生成题目数量（1-30）",
                singleLine = true,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextField(
                    value = similarPointsText,
                    onValueChange = {
                        similarPointsEdited = true
                        similarPointsText = it
                    },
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
                    onClick = { similarSeedItems = null },
                    modifier = Modifier.weight(1f),
                    cornerRadius = 24.dp,
                    minHeight = 48.dp,
                )
                Spacer(Modifier.width(12.dp))
                TextButton(
                    text = if (generatingSimilar) "生成中…" else "生成并开刷",
                    enabled = !generatingSimilar,
                    onClick = {
                        val count = similarCountText.toIntOrNull()?.coerceIn(1, 30) ?: 6
                        val pts = similarPointsText.toDoubleOrNull()?.coerceIn(0.5, 100.0)
                            ?: suggestedPointsPerQuestion(count)
                        val mins = similarTimerText.toIntOrNull()?.coerceIn(0, 300) ?: 0
                        generatingSimilar = true
                        scope.launch {
                            runCatching {
                                repository.generateSimilarQuizFromWrongQuestions(
                                    wrongItems = seeds,
                                    questionCount = count,
                                    pointsPerQuestion = pts,
                                    timerLimitMinutes = mins,
                                )
                            }.onSuccess { sessionId ->
                                generatingSimilar = false
                                similarSeedItems = null
                                onStartSimilarSession(sessionId)
                            }.onFailure { err ->
                                generatingSimilar = false
                                GlassToast.show(err.message ?: "生成同类题失败", long = true)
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
private fun WrongItemCard(
    item: WrongQuestionUiItem,
    onToggleMastered: () -> Unit,
    onAskTutor: () -> Unit,
) {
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
                SmallBadge(
                    text = "错 ${item.row.wrongCount} 次",
                    bg = QuizDangerColor.copy(alpha = 0.14f),
                    fg = QuizDangerColor,
                )
                SmallBadge(
                    text = "最近得分 ${formatScore(item.row.lastEarnedScore)}/${formatScore(item.row.lastMaxScore)}",
                    bg = (if (item.row.lastAttemptCorrect) QuizSuccessColor else MiuixTheme.colorScheme.onSurface).copy(alpha = 0.10f),
                    fg = if (item.row.lastAttemptCorrect) QuizSuccessColor else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = item.type.label,
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }

            MarkdownText(markdown = item.row.stem, fontSize = 15.sp)

            Text(
                text = "正确答案：${item.correctAnswers.joinToString("、")} · 来源：${item.row.quizSetTitle}",
                fontSize = 12.sp,
                color = QuizSuccessColor,
                fontWeight = FontWeight.Medium,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextButton(
                    text = "答疑/回看",
                    onClick = onAskTutor,
                    modifier = Modifier.weight(1f),
                    cornerRadius = 24.dp,
                    minHeight = 42.dp,
                )
                TextButton(
                    text = if (item.row.mastered) "重回待刷" else "标为已掌握",
                    onClick = onToggleMastered,
                    colors = if (item.row.mastered) {
                        ButtonDefaults.textButtonColors()
                    } else {
                        ButtonDefaults.textButtonColorsPrimary()
                    },
                    modifier = Modifier.weight(1f),
                    cornerRadius = 24.dp,
                    minHeight = 42.dp,
                )
            }
        }
    }
}
