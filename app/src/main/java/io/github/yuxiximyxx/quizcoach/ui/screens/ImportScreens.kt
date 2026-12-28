package io.github.yuxiximyxx.quizcoach.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import io.github.yuxiximyxx.quizcoach.data.db.OptionItem
import io.github.yuxiximyxx.quizcoach.data.db.QuestionType
import io.github.yuxiximyxx.quizcoach.data.parser.ImportParseOutcome
import io.github.yuxiximyxx.quizcoach.data.parser.LocalQuestionParser
import io.github.yuxiximyxx.quizcoach.data.parser.ParsedQuestionDraft
import io.github.yuxiximyxx.quizcoach.data.prefs.suggestedPointsPerQuestion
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
import io.github.yuxiximyxx.quizcoach.ui.glass.SectionTitle
import io.github.yuxiximyxx.quizcoach.ui.glass.SubpageScaffold
import io.github.yuxiximyxx.quizcoach.ui.glass.topBarGlassBackdrop
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun ImportPasteScreen(
    initialText: String,
    initialFileName: String?,
    hasApiKey: Boolean,
    onBack: () -> Unit,
    onPickFile: () -> Unit,
    onOpenSettings: () -> Unit,
    onParse: suspend (rawText: String, fileName: String?, preferAi: Boolean, onProgress: (String) -> Unit) -> ImportParseOutcome,
    onParsedReady: (ImportParseOutcome, String) -> Unit,
) {
    var rawText by remember(initialText) { mutableStateOf(initialText) }
    var fileName by remember(initialFileName) { mutableStateOf(initialFileName) }
    // 有 Key 默认选 Gemini 智能解析（0），无 Key 默认选本地解析（1）
    var engineIndex by remember(hasApiKey) { mutableIntStateOf(if (hasApiKey) 0 else 1) }
    var parsing by remember { mutableStateOf(false) }
    var progressMsg by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    SubpageScaffold(
        title = "导入与解析题库",
        onBack = { if (!parsing) onBack() },
        actions = {
            GlassActionButton(
                backdrop = topBarGlassBackdrop(),
                onClick = { if (!parsing) onPickFile() },
            ) {
                Icon(
                    imageVector = Icons.Rounded.UploadFile,
                    contentDescription = "选择文件",
                    tint = MiuixTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp),
                )
            }
        },
    ) { topPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(top = topPadding + 8.dp, bottom = navBottom + 24.dp, start = 16.dp, end = 16.dp),
        ) {
            ResponsiveContentContainer {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassSegmentedControl(
                        labels = listOf("Gemini 智能解析", "本地快速解析"),
                        selectedIndex = engineIndex,
                        onSelect = { idx ->
                            if (!parsing) engineIndex = idx
                        },
                        backdrop = LocalPageBackdrop.current,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (engineIndex == 0 && !hasApiKey) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "尚未配置 Gemini API Key",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = QuizWarningColor,
                                )
                                Text(
                                    text = "未填 Key 时会自动切到本地启发式解析（支持常见 .md / .txt / .json 题库）。填 Key 后可启用 Gemini 分块精准提取与知识点归类。",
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
                        }
                    }

                    if (!fileName.isNullOrBlank()) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "已载入文件：$fileName（${rawText.length} 字符）",
                                    fontSize = 13.sp,
                                    color = MiuixTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "题目原文（支持 .md / .txt / .json）",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MiuixTheme.colorScheme.onSurface,
                            )
                            TextField(
                                value = rawText,
                                onValueChange = { rawText = it },
                                label = "在此粘贴题目，或点右上角图标读取文件",
                                singleLine = false,
                                maxLines = 14,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    if (parsing) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "正在解析中…",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MiuixTheme.colorScheme.primary,
                                )
                                Text(
                                    text = progressMsg.ifEmpty { "请稍候，大文档将自动分块处理以防截断" },
                                    fontSize = 13.sp,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }

                    TextButton(
                        text = if (parsing) "解析中…" else "开始解析并预览",
                        enabled = !parsing && rawText.isNotBlank(),
                        onClick = {
                            parsing = true
                            progressMsg = "准备解析…"
                            scope.launch {
                                val sourceType = when (fileName?.substringAfterLast('.', "")?.lowercase()) {
                                    "md" -> "MD"
                                    "txt" -> "TXT"
                                    "json" -> "JSON"
                                    else -> "PASTE"
                                }
                                runCatching {
                                    onParse(rawText, fileName, engineIndex == 0) { msg ->
                                        progressMsg = msg
                                    }
                                }.onSuccess { outcome ->
                                    parsing = false
                                    onParsedReady(outcome, sourceType)
                                }.onFailure { err ->
                                    parsing = false
                                    val detail = err.cause?.message?.takeIf { it.isNotBlank() }
                                        ?: err.message?.takeIf { it.length > 4 }
                                        ?: "解析失败，请检查文件格式或切换解析方式"
                                    GlassToast.show(detail, long = true)
                                }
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

@Composable
fun ImportPreviewScreen(
    suggestedTitle: String,
    sourceType: String,
    notice: String?,
    drafts: List<ParsedQuestionDraft>,
    onUpdateDraft: (ParsedQuestionDraft) -> Unit,
    onAddDraft: (ParsedQuestionDraft) -> Unit,
    onRemoveDraft: (String) -> Unit,
    onBack: () -> Unit,
    onConfirmSave: (title: String, pointsPerQuestion: Double, timerLimitMinutes: Int, validDrafts: List<ParsedQuestionDraft>) -> Unit,
) {
    var title by remember(suggestedTitle) { mutableStateOf(suggestedTitle) }
    var filterIndex by remember { mutableIntStateOf(0) } // 0=全部, 1=待修正
    var editingDraft by remember { mutableStateOf<ParsedQuestionDraft?>(null) }
    var addingNew by remember { mutableStateOf(false) }

    val invalidCount = drafts.count { it.needsFix }
    val validDrafts = drafts.filter { it.validationError == null }
    val autoPoints = remember(validDrafts.size) { suggestedPointsPerQuestion(validDrafts.size) }
    var pointsManuallyEdited by remember { mutableStateOf(false) }
    var pointsText by remember { mutableStateOf(formatScore(autoPoints)) }
    LaunchedEffect(autoPoints) {
        if (!pointsManuallyEdited) {
            pointsText = formatScore(autoPoints)
        }
    }
    var timerText by remember { mutableStateOf("60") }
    val shownDrafts = if (filterIndex == 1) drafts.filter { it.needsFix } else drafts
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    SubpageScaffold(
        title = "预览与修正（${drafts.size} 题）",
        onBack = onBack,
        actions = {
            GlassActionButton(
                backdrop = topBarGlassBackdrop(),
                onClick = { addingNew = true },
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "手动加题",
                    tint = MiuixTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp),
                )
            }
        },
    ) { topPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = topPadding + 8.dp,
                    bottom = navBottom + 96.dp,
                    start = 16.dp,
                    end = 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "title_card") {
                    ResponsiveContentContainer {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                TextField(
                                    value = title,
                                    onValueChange = { title = it },
                                    label = "试卷名称",
                                    singleLine = true,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    TextField(
                                        value = pointsText,
                                        onValueChange = {
                                            pointsManuallyEdited = true
                                            pointsText = it
                                        },
                                        label = "每题分值",
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextField(
                                        value = timerText,
                                        onValueChange = { timerText = it.filter { ch -> ch.isDigit() } },
                                        label = "计时(分钟,0不限)",
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "可入库 ${validDrafts.size} 题",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = QuizSuccessColor,
                                    )
                                    if (invalidCount > 0) {
                                        Text(
                                            text = "· $invalidCount 题待修正",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = QuizDangerColor,
                                        )
                                    }
                                }
                                if (!notice.isNullOrBlank()) {
                                    Text(
                                        text = notice,
                                        fontSize = 12.sp,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        }
                    }
                }

                if (invalidCount > 0) {
                    item(key = "filter_bar") {
                        ResponsiveContentContainer {
                            GlassSegmentedControl(
                                labels = listOf("全部 (${drafts.size})", "待修正 ($invalidCount)"),
                                selectedIndex = filterIndex,
                                onSelect = { filterIndex = it },
                                backdrop = LocalPageBackdrop.current,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                if (shownDrafts.isEmpty()) {
                    item(key = "empty_preview") {
                        ResponsiveContentContainer {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = if (filterIndex == 1) "没有待修正的题目了" else "当前列表为空",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MiuixTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "可点右上角「+」手动录入题目。",
                                        fontSize = 13.sp,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    itemsIndexed(shownDrafts, key = { _, item -> item.localId }) { idx, draft ->
                        ResponsiveContentContainer {
                            DraftPreviewCard(
                                index = idx + 1,
                                draft = draft,
                                onEdit = { editingDraft = draft },
                                onDelete = { onRemoveDraft(draft.localId) },
                            )
                        }
                    }
                }
            }

            // 底部入库确认栏
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(MiuixTheme.colorScheme.surface.copy(alpha = 0.94f))
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = navBottom + 14.dp),
            ) {
                ResponsiveContentContainer {
                    TextButton(
                        text = if (invalidCount > 0) {
                            "入库有效题（${validDrafts.size} / ${drafts.size}）"
                        } else {
                            "确认入库（${validDrafts.size} 题）"
                        },
                        enabled = validDrafts.isNotEmpty(),
                        onClick = {
                            if (invalidCount > 0) {
                                GlassToast.show("已跳过 $invalidCount 道未修好题目，其余已入库")
                            }
                            val pts = pointsText.toDoubleOrNull()?.coerceIn(0.5, 100.0) ?: autoPoints
                            val mins = timerText.toIntOrNull()?.coerceIn(0, 300) ?: 60
                            onConfirmSave(title.trim().ifEmpty { "未命名试卷" }, pts, mins, validDrafts)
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

    if (editingDraft != null) {
        QuestionEditorDialog(
            show = true,
            title = "修正题目",
            initial = editingDraft!!,
            onDismiss = { editingDraft = null },
            onSave = { updated ->
                onUpdateDraft(updated)
                editingDraft = null
            },
        )
    }

    if (addingNew) {
        QuestionEditorDialog(
            show = true,
            title = "手动录入新题",
            initial = ParsedQuestionDraft(
                localId = LocalQuestionParser.newId(),
                stem = "",
                options = LocalQuestionParser.defaultEmptyOptions(),
                correctAnswers = listOf("A"),
                type = QuestionType.SINGLE,
                knowledgePoint = "综合",
            ),
            onDismiss = { addingNew = false },
            onSave = { created ->
                onAddDraft(created)
                addingNew = false
            },
        )
    }
}

@Composable
private fun DraftPreviewCard(
    index: Int,
    draft: ParsedQuestionDraft,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val err = draft.validationError
    val warningNote = draft.fixNote
    val highlightBorder = when {
        err != null -> QuizDangerColor
        !warningNote.isNullOrBlank() -> QuizWarningColor
        else -> Color.Transparent
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (highlightBorder != Color.Transparent) {
                    Modifier.border(1.25.dp, highlightBorder, RoundedCornerShape(16.dp))
                } else {
                    Modifier
                },
            ),
    ) {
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
                    text = "第 $index 题",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.primary,
                )
                SmallBadge(draft.type.label, MiuixTheme.colorScheme.primary.copy(alpha = 0.12f), MiuixTheme.colorScheme.primary)
                SmallBadge(draft.knowledgePoint, MiuixTheme.colorScheme.onSurface.copy(alpha = 0.08f), MiuixTheme.colorScheme.onSurfaceVariantSummary)
                Spacer(Modifier.weight(1f))
                if (err != null) {
                    SmallBadge("需修正", QuizDangerColor.copy(alpha = 0.14f), QuizDangerColor)
                }
            }

            if (err != null || !warningNote.isNullOrBlank()) {
                Text(
                    text = listOfNotNull(err, warningNote).joinToString(" · "),
                    fontSize = 12.sp,
                    color = if (err != null) QuizDangerColor else QuizWarningColor,
                )
            }

            MarkdownText(
                markdown = draft.stem.ifBlank { "（题干为空，请点下方修正）" },
                fontSize = 15.sp,
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                draft.options.forEach { opt ->
                    val isRight = draft.correctAnswers.any { it.equals(opt.label, ignoreCase = true) }
                    Text(
                        text = "${opt.label}. ${opt.text.ifBlank { "（空选项）" }}",
                        fontSize = 13.sp,
                        fontWeight = if (isRight) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isRight) QuizSuccessColor else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }

            Text(
                text = "答案：${draft.correctAnswers.joinToString("、").ifEmpty { "未设置" }}",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = if (draft.correctAnswers.isEmpty()) QuizDangerColor else QuizSuccessColor,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextButton(
                    text = if (err != null) "立即修正" else "编辑",
                    onClick = onEdit,
                    colors = if (err != null) {
                        ButtonDefaults.textButtonColorsPrimary()
                    } else {
                        ButtonDefaults.textButtonColors()
                    },
                    modifier = Modifier.weight(1f),
                    cornerRadius = 24.dp,
                    minHeight = 42.dp,
                )
                TextButton(
                    text = "移除",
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

@Composable
fun SmallBadge(text: String, bg: Color, fg: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = fg,
            maxLines = 1,
        )
    }
}

/** 通用题目编辑玻璃弹窗（供手动录入、解析失败修正、题库编辑共用）。 */
@Composable
fun QuestionEditorDialog(
    show: Boolean,
    title: String,
    initial: ParsedQuestionDraft,
    onDismiss: () -> Unit,
    onSave: (ParsedQuestionDraft) -> Unit,
) {
    var stem by remember(initial) { mutableStateOf(initial.stem) }
    var knowledgePoint by remember(initial) { mutableStateOf(initial.knowledgePoint) }
    var explanation by remember(initial) { mutableStateOf(initial.baseExplanation) }
    var isMultiple by remember(initial) { mutableStateOf(initial.type == QuestionType.MULTIPLE) }
    val optionsState = remember(initial) {
        mutableStateListOf<OptionItem>().apply {
            addAll(initial.options.ifEmpty { LocalQuestionParser.defaultEmptyOptions() })
        }
    }
    val selectedAnswers = remember(initial) {
        mutableStateListOf<String>().apply {
            addAll(initial.correctAnswers.map { it.uppercase() })
        }
    }

    GlassDialog(
        show = show,
        title = title,
        onDismiss = onDismiss,
        dismissOnClickOutside = false,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (initial.rawExcerpt.isNotBlank() && initial.needsFix) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(QuizWarningColor.copy(alpha = 0.12f))
                        .padding(10.dp),
                ) {
                    Text(
                        text = "原文摘录：${initial.rawExcerpt.take(180)}",
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }

            TextField(
                value = stem,
                onValueChange = { stem = it },
                label = "题干",
                singleLine = false,
                maxLines = 5,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(
                    text = "单选题",
                    onClick = {
                        isMultiple = false
                        if (selectedAnswers.size > 1) {
                            val first = selectedAnswers.first()
                            selectedAnswers.clear()
                            selectedAnswers.add(first)
                        }
                    },
                    colors = if (!isMultiple) ButtonDefaults.textButtonColorsPrimary() else ButtonDefaults.textButtonColors(),
                    modifier = Modifier.weight(1f),
                    cornerRadius = 20.dp,
                    minHeight = 40.dp,
                )
                TextButton(
                    text = "多选题",
                    onClick = { isMultiple = true },
                    colors = if (isMultiple) ButtonDefaults.textButtonColorsPrimary() else ButtonDefaults.textButtonColors(),
                    modifier = Modifier.weight(1f),
                    cornerRadius = 20.dp,
                    minHeight = 40.dp,
                )
            }

            TextField(
                value = knowledgePoint,
                onValueChange = { knowledgePoint = it },
                label = "知识点标签",
                singleLine = true,
            )

            Text(
                text = "选项（点击左侧字母标为正确答案）",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )

            optionsState.forEachIndexed { idx, opt ->
                val isCorrect = selectedAnswers.contains(opt.label)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isCorrect) QuizSuccessColor else MiuixTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                            )
                            .clickable {
                                if (isMultiple) {
                                    if (isCorrect) selectedAnswers.remove(opt.label) else selectedAnswers.add(opt.label)
                                } else {
                                    selectedAnswers.clear()
                                    selectedAnswers.add(opt.label)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = opt.label,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isCorrect) Color.White else MiuixTheme.colorScheme.onSurface,
                        )
                    }
                    TextField(
                        value = opt.text,
                        onValueChange = { newText ->
                            optionsState[idx] = opt.copy(text = newText)
                        },
                        label = "选项 ${opt.label}",
                        singleLine = false,
                        maxLines = 3,
                        modifier = Modifier.weight(1f),
                    )
                    if (optionsState.size > 2) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clickable {
                                    selectedAnswers.remove(opt.label)
                                    optionsState.removeAt(idx)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "删除选项",
                                tint = QuizDangerColor,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            if (optionsState.size < 6) {
                TextButton(
                    text = "+ 添加选项 ${('A' + optionsState.size)}",
                    onClick = {
                        val nextChar = ('A' + optionsState.size).toString()
                        optionsState.add(OptionItem(nextChar, ""))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 20.dp,
                    minHeight = 40.dp,
                )
            }

            TextField(
                value = explanation,
                onValueChange = { explanation = it },
                label = "题目解析（可选）",
                singleLine = false,
                maxLines = 4,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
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
                    text = "保存",
                    onClick = {
                        val cleanedOpts = optionsState
                            .mapIndexed { i, o -> OptionItem(('A' + i).toString(), o.text.trim()) }
                            .filter { it.text.isNotEmpty() }
                        val validLabels = cleanedOpts.map { it.label }.toSet()
                        val cleanedAns = selectedAnswers
                            .map { it.uppercase() }
                            .filter { it in validLabels }
                            .distinct()
                            .sorted()
                        if (stem.isBlank() || cleanedOpts.size < 2 || cleanedAns.isEmpty()) {
                            GlassToast.show("请填好题干、至少 2 个选项并点选正确答案")
                            return@TextButton
                        }
                        onSave(
                            initial.copy(
                                stem = stem.trim(),
                                options = cleanedOpts,
                                correctAnswers = cleanedAns,
                                type = if (cleanedAns.size > 1 || isMultiple) QuestionType.MULTIPLE else QuestionType.SINGLE,
                                knowledgePoint = knowledgePoint.trim().ifEmpty { "综合" },
                                baseExplanation = explanation.trim(),
                                fixNote = null,
                            ),
                        )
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
