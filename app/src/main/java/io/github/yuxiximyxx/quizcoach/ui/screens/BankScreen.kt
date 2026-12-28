package io.github.yuxiximyxx.quizcoach.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yuxiximyxx.quizcoach.data.db.QuizSetSummaryRow
import io.github.yuxiximyxx.quizcoach.ui.glass.GlassActionButton
import io.github.yuxiximyxx.quizcoach.ui.glass.GlassDialog
import io.github.yuxiximyxx.quizcoach.ui.glass.LocalPageBackdrop
import io.github.yuxiximyxx.quizcoach.ui.glass.LocalTopBarBackdrop
import io.github.yuxiximyxx.quizcoach.ui.glass.QuizDangerColor
import io.github.yuxiximyxx.quizcoach.ui.glass.ResponsiveContentContainer
import io.github.yuxiximyxx.quizcoach.ui.glass.SectionTitle
import io.github.yuxiximyxx.quizcoach.ui.glass.TopBarBlurHost
import io.github.yuxiximyxx.quizcoach.ui.glass.statusBarTopInset
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun BankScreen(
    quizSets: List<QuizSetSummaryRow>,
    bottomInset: Dp,
    glassSuppressed: Boolean,
    onImportFile: () -> Unit,
    onImportPaste: () -> Unit,
    onManualCreate: () -> Unit,
    onStartPractice: (QuizSetSummaryRow) -> Unit,
    onOpenDetail: (QuizSetSummaryRow) -> Unit,
    onRenameSet: (QuizSetSummaryRow, String) -> Unit,
    onRequestDeleteSet: (QuizSetSummaryRow) -> Unit,
) {
    val pageBackdrop = LocalPageBackdrop.current
    val topGlass = pageBackdrop != null && !glassSuppressed
    var showImportChooser by remember { mutableStateOf(false) }
    var renamingSet by remember { mutableStateOf<QuizSetSummaryRow?>(null) }
    var renameText by remember { mutableStateOf("") }

    Scaffold(
        containerColor = MiuixTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets(0.dp),
    ) { _ ->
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
                        text = "题库",
                        fontSize = 40.sp,
                        fontWeight = FontWeight.Bold,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.weight(1f))
                    GlassActionButton(
                        backdrop = if (topGlass) (bandBackdrop ?: pageBackdrop) else null,
                        onClick = { showImportChooser = true },
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "新增题库",
                            tint = MiuixTheme.colorScheme.onSurface,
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
                    bottom = bottomInset,
                    start = 16.dp,
                    end = 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 三大导入快捷入口卡
                item(key = "import_shortcuts") {
                    ResponsiveContentContainer {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ImportShortcutTile(
                                    icon = Icons.Rounded.UploadFile,
                                    label = "文件导入",
                                    sub = ".md/.txt/.json",
                                    onClick = onImportFile,
                                    modifier = Modifier.weight(1f),
                                )
                                ImportShortcutTile(
                                    icon = Icons.Rounded.ContentPaste,
                                    label = "粘贴文本",
                                    sub = "批量识别",
                                    onClick = onImportPaste,
                                    modifier = Modifier.weight(1f),
                                )
                                ImportShortcutTile(
                                    icon = Icons.Rounded.EditNote,
                                    label = "手动录入",
                                    sub = "逐题建卷",
                                    onClick = onManualCreate,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                item(key = "sets_header") {
                    ResponsiveContentContainer {
                        SectionTitle(
                            text = "我的试卷（${quizSets.size}）",
                            insideMargin = PaddingValues(start = 4.dp, top = 8.dp, bottom = 0.dp),
                        )
                    }
                }

                if (quizSets.isEmpty()) {
                    item(key = "empty_sets") {
                        ResponsiveContentContainer {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "暂无试卷",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MiuixTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "点上方「文件导入」选择 .md / .txt / .json，或粘贴题目文本、手动录入建卷。",
                                        fontSize = 13.sp,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    items(quizSets, key = { it.id }) { set ->
                        ResponsiveContentContainer {
                            QuizSetCard(
                                set = set,
                                onStart = { onStartPractice(set) },
                                onManage = { onOpenDetail(set) },
                                onRename = {
                                    renamingSet = set
                                    renameText = set.title
                                },
                                onDelete = { onRequestDeleteSet(set) },
                            )
                        }
                    }
                }
            }
        }
    }

    GlassDialog(
        show = showImportChooser,
        title = "导入或创建题库",
        onDismiss = { showImportChooser = false },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TextButton(
                text = "从文件导入（.md / .txt / .json）",
                onClick = {
                    showImportChooser = false
                    onImportFile()
                },
                colors = ButtonDefaults.textButtonColorsPrimary(),
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
                minHeight = 48.dp,
            )
            TextButton(
                text = "粘贴文本解析导入",
                onClick = {
                    showImportChooser = false
                    onImportPaste()
                },
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
                minHeight = 48.dp,
            )
            TextButton(
                text = "手动录入新试卷",
                onClick = {
                    showImportChooser = false
                    onManualCreate()
                },
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
                minHeight = 48.dp,
            )
        }
    }

    GlassDialog(
        show = renamingSet != null,
        title = "重命名试卷",
        onDismiss = { renamingSet = null },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            TextField(
                value = renameText,
                onValueChange = { renameText = it },
                label = "试卷名称",
                singleLine = true,
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                TextButton(
                    text = "取消",
                    onClick = { renamingSet = null },
                    modifier = Modifier.weight(1f),
                    cornerRadius = 24.dp,
                    minHeight = 48.dp,
                )
                Spacer(Modifier.width(12.dp))
                TextButton(
                    text = "保存",
                    onClick = {
                        val target = renamingSet ?: return@TextButton
                        if (renameText.isNotBlank()) {
                            onRenameSet(target, renameText)
                        }
                        renamingSet = null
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
private fun ImportShortcutTile(
    icon: ImageVector,
    label: String,
    sub: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val primary = MiuixTheme.colorScheme.primary
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(primary.copy(alpha = 0.08f))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = primary,
            modifier = Modifier.size(24.dp),
        )
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = MiuixTheme.colorScheme.onSurface,
            maxLines = 1,
        )
        Text(
            text = sub,
            fontSize = 11.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
        )
    }
}

@Composable
private fun QuizSetCard(
    set: QuizSetSummaryRow,
    onStart: () -> Unit,
    onManage: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = set.title,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MiuixTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (set.isSimilarGenerated) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.14f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = "AI巩固",
                                    fontSize = 11.sp,
                                    color = MiuixTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                    val timerLabel = if (set.timerLimitMinutes == 0) "不限时" else "${set.timerLimitMinutes} 分钟"
                    Text(
                        text = "${set.questionCount} 道题 · 每题 ${formatScore(set.pointsPerQuestion)} 分 · $timerLabel · ${sourceTypeLabel(set.sourceType)}",
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                    if (set.description.isNotBlank()) {
                        Text(
                            text = set.description,
                            fontSize = 12.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextButton(
                    text = "开始练习",
                    onClick = onStart,
                    enabled = set.questionCount > 0,
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                    cornerRadius = 24.dp,
                    minHeight = 48.dp,
                )
                TextButton(
                    text = "题目管理",
                    onClick = onManage,
                    modifier = Modifier.weight(1f),
                    cornerRadius = 24.dp,
                    minHeight = 48.dp,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextButton(
                    text = "重命名",
                    onClick = onRename,
                    modifier = Modifier.weight(1f),
                    cornerRadius = 24.dp,
                    minHeight = 42.dp,
                )
                // 危险动作走独立实色红字按钮（规范 6.1 / 7.3）
                TextButton(
                    text = "删除",
                    onClick = onDelete,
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
