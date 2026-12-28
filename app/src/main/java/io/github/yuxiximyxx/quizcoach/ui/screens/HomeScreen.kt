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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yuxiximyxx.quizcoach.data.db.ExamSessionEntity
import io.github.yuxiximyxx.quizcoach.data.db.QuizSetSummaryRow
import io.github.yuxiximyxx.quizcoach.ui.glass.GlassActionButton
import io.github.yuxiximyxx.quizcoach.ui.glass.LocalPageBackdrop
import io.github.yuxiximyxx.quizcoach.ui.glass.LocalTopBarBackdrop
import io.github.yuxiximyxx.quizcoach.ui.glass.QuizDangerColor
import io.github.yuxiximyxx.quizcoach.ui.glass.QuizSuccessColor
import io.github.yuxiximyxx.quizcoach.ui.glass.ResponsiveContentContainer
import io.github.yuxiximyxx.quizcoach.ui.glass.SectionTitle
import io.github.yuxiximyxx.quizcoach.ui.glass.TopBarBlurHost
import io.github.yuxiximyxx.quizcoach.ui.glass.glassRimBrush
import io.github.yuxiximyxx.quizcoach.ui.glass.liquidGlass
import io.github.yuxiximyxx.quizcoach.ui.glass.liquidGlassTint
import io.github.yuxiximyxx.quizcoach.ui.glass.statusBarTopInset
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 首页（严格遵循《软件标准布局规范》第 4.4 节 MagicCube 首页版式）：
 * - 左上 40sp Bold 大标题「刷题教练」+ 右上 48dp 悬浮玻璃圆钮（快捷导入）
 * - 顶部低饱和主色呼吸微光晕（确保悬浮玻璃状态大卡在纯白/纯黑底上有真实折射）
 * - 悬浮液态玻璃状态大卡 + 下方两张等宽数字卡（总题数 / 待攻克错题）
 * - 近期练习与二次巩固记录
 */
@Composable
fun HomeScreen(
    quizSets: List<QuizSetSummaryRow>,
    totalQuestions: Int,
    pendingWrongCount: Int,
    latestInProgress: ExamSessionEntity?,
    completedHistory: List<ExamSessionEntity>,
    hasApiKey: Boolean,
    pointsPerQuestion: Double,
    bottomInset: Dp,
    glassSuppressed: Boolean,
    onQuickImportClick: () -> Unit,
    onResumeSession: (Long) -> Unit,
    onOpenBankTab: () -> Unit,
    onOpenWrongBookTab: () -> Unit,
    onOpenSettingsTab: () -> Unit,
    onOpenResultReview: (Long) -> Unit,
    onQuickStartQuizSet: (QuizSetSummaryRow) -> Unit,
) {
    val pageBackdrop = LocalPageBackdrop.current
    val heroGlass = pageBackdrop != null && !glassSuppressed
    val dark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val primary = MiuixTheme.colorScheme.primary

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
                        text = "刷题教练",
                        fontSize = 40.sp,
                        fontWeight = FontWeight.Bold,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.weight(1f))
                    GlassActionButton(
                        backdrop = if (heroGlass) (bandBackdrop ?: pageBackdrop) else null,
                        onClick = onQuickImportClick,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "导入题库",
                            tint = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            },
        ) { topPadding ->
            Box(modifier = Modifier.fillMaxSize()) {
                // 顶部呼吸光晕（规范 6.1 第 4 项：只铺顶部区域，不改变页面底色令牌，激活玻璃卡真实折射）
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    primary.copy(alpha = if (dark) 0.22f else 0.14f),
                                    Color.Transparent,
                                ),
                            ),
                        ),
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(top = topPadding + 8.dp, bottom = bottomInset),
                ) {
                    ResponsiveContentContainer {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            // ── 悬浮液态玻璃状态大卡 ──
                            HeroStatusGlassCard(
                                backdrop = if (heroGlass) pageBackdrop else null,
                                dark = dark,
                                quizSetCount = quizSets.size,
                                hasApiKey = hasApiKey,
                                pointsPerQuestion = pointsPerQuestion,
                                latestInProgress = latestInProgress,
                                pendingWrongCount = pendingWrongCount,
                                primaryActionLabel = when {
                                    latestInProgress != null -> "继续作答"
                                    quizSets.isNotEmpty() -> "开始练习"
                                    else -> "导入首份题库"
                                },
                                onPrimaryAction = {
                                    when {
                                        latestInProgress != null -> onResumeSession(latestInProgress.id)
                                        quizSets.isNotEmpty() -> onQuickStartQuizSet(quizSets.first())
                                        else -> onQuickImportClick()
                                    }
                                },
                                onStatusChipClick = {
                                    if (!hasApiKey) onOpenSettingsTab()
                                },
                            )

                            // ── 双列数字卡（等宽、12dp 间隙）──
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                MetricCard(
                                    value = totalQuestions.toString(),
                                    label = "题库总题数",
                                    subLabel = "${quizSets.size} 份试卷",
                                    accentColor = primary,
                                    onClick = onOpenBankTab,
                                    modifier = Modifier.weight(1f),
                                )
                                MetricCard(
                                    value = pendingWrongCount.toString(),
                                    label = "待攻克错题",
                                    subLabel = if (pendingWrongCount > 0) "点按专刷错题" else "暂无遗留错题",
                                    accentColor = if (pendingWrongCount > 0) QuizDangerColor else QuizSuccessColor,
                                    onClick = onOpenWrongBookTab,
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            // ── 快捷练习入口（若已有试卷）──
                            if (quizSets.isNotEmpty()) {
                                SectionTitle(
                                    text = "快速开刷",
                                    insideMargin = PaddingValues(start = 4.dp, top = 8.dp, bottom = 0.dp),
                                )
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                        quizSets.take(3).forEachIndexed { idx, set ->
                                            if (idx > 0) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 16.dp)
                                                        .height(0.5.dp)
                                                        .background(MiuixTheme.colorScheme.dividerLine),
                                                )
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable { onQuickStartQuizSet(set) }
                                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = set.title,
                                                        fontSize = 15.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        color = MiuixTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Text(
                                                        text = "${set.questionCount} 题 · ${sourceTypeLabel(set.sourceType)}",
                                                        fontSize = 12.sp,
                                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                                        modifier = Modifier.padding(top = 2.dp),
                                                    )
                                                }
                                                Spacer(Modifier.width(10.dp))
                                                Icon(
                                                    imageVector = Icons.Rounded.PlayArrow,
                                                    contentDescription = "开始练习",
                                                    tint = primary,
                                                    modifier = Modifier.size(22.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // ── 近期成绩与二次巩固 ──
                            SectionTitle(
                                text = "练习记录",
                                insideMargin = PaddingValues(start = 4.dp, top = 8.dp, bottom = 0.dp),
                            )
                            if (completedHistory.isEmpty()) {
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = "还没有已交卷的练习",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MiuixTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "导入一份 Markdown、TXT 或 JSON 题库即可开始模拟练习，交卷后自动统计得分与错题。",
                                            fontSize = 13.sp,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                }
                            } else {
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                        completedHistory.take(8).forEachIndexed { idx, session ->
                                            if (idx > 0) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 16.dp)
                                                        .height(0.5.dp)
                                                        .background(MiuixTheme.colorScheme.dividerLine),
                                                )
                                            }
                                            HistorySessionRow(
                                                session = session,
                                                onClick = { onOpenResultReview(session.id) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroStatusGlassCard(
    backdrop: com.kyant.backdrop.backdrops.LayerBackdrop?,
    dark: Boolean,
    quizSetCount: Int,
    hasApiKey: Boolean,
    pointsPerQuestion: Double,
    latestInProgress: ExamSessionEntity?,
    pendingWrongCount: Int,
    primaryActionLabel: String,
    onPrimaryAction: () -> Unit,
    onStatusChipClick: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    val shadowColor = Color.Black.copy(alpha = if (dark) 0.28f else 0.10f)
    val primary = MiuixTheme.colorScheme.primary
    val borderColor = if (dark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 10.dp,
                shape = shape,
                clip = false,
                ambientColor = shadowColor,
                spotColor = shadowColor,
            )
            .then(
                if (backdrop != null) {
                    Modifier
                        .liquidGlass(backdrop, shape, liquidGlassTint())
                        .border(0.75.dp, glassRimBrush(), shape)
                } else {
                    Modifier
                        .background(MiuixTheme.colorScheme.surfaceContainer, shape)
                        .border(1.dp, borderColor, shape)
                },
            )
            .clip(shape)
            .padding(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // 顶部小胶囊标签行
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusTagPill(
                    text = if (hasApiKey) "Gemini 已就绪" else "未配置 API Key",
                    bg = if (hasApiKey) QuizSuccessColor.copy(alpha = 0.16f) else primary.copy(alpha = 0.12f),
                    fg = if (hasApiKey) QuizSuccessColor else primary,
                    onClick = onStatusChipClick,
                )
                StatusTagPill(
                    text = "每题 ${formatScore(pointsPerQuestion)} 分",
                    bg = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                    fg = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            latestInProgress != null -> "继续：${latestInProgress.quizSetTitle}"
                            pendingWrongCount > 0 -> "有 $pendingWrongCount 道错题待巩固"
                            quizSetCount > 0 -> "题库就绪，随时开刷"
                            else -> "欢迎使用刷题教练"
                        },
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = MiuixTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = when {
                            latestInProgress != null ->
                                "上次做到第 ${latestInProgress.currentQuestionIndex + 1}/${latestInProgress.totalQuestions} 题 · 已自动存断点"
                            !hasApiKey -> "无 Key 也可本地导入解析并判分；填 Key 解锁 AI 错题讲解与同类题二测"
                            else -> "支持导入 MD/TXT/JSON、交卷 AI 讲解、逐题追问与同类题二次测试"
                        },
                        fontSize = 13.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Icon(
                    imageVector = if (hasApiKey) Icons.Rounded.AutoAwesome else Icons.Rounded.Quiz,
                    contentDescription = null,
                    tint = primary.copy(alpha = 0.25f),
                    modifier = Modifier.size(48.dp),
                )
            }

            TextButton(
                text = primaryActionLabel,
                onClick = onPrimaryAction,
                colors = ButtonDefaults.textButtonColorsPrimary(),
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
                minHeight = 48.dp,
            )
        }
    }
}

@Composable
private fun StatusTagPill(
    text: String,
    bg: Color,
    fg: Color,
    onClick: (() -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = fg,
        )
    }
}

@Composable
private fun MetricCard(
    value: String,
    label: String,
    subLabel: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = value,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                color = accentColor,
            )
            Text(
                text = label,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onSurface,
            )
            Text(
                text = subLabel,
                fontSize = 12.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HistorySessionRow(
    session: ExamSessionEntity,
    onClick: () -> Unit,
) {
    val accuracy = if (session.totalQuestions > 0) {
        (session.correctCount * 100.0 / session.totalQuestions)
    } else 0.0
    val dateStr = formatDateTime(session.completedAt ?: session.startedAt)
    val scoreColor = when {
        accuracy >= 80.0 -> QuizSuccessColor
        accuracy >= 60.0 -> MiuixTheme.colorScheme.primary
        else -> QuizDangerColor
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = session.quizSetTitle,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (session.parentSessionId != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.14f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "二测",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = MiuixTheme.colorScheme.primary,
                        )
                    }
                }
            }
            Text(
                text = "$dateStr · 对 ${session.correctCount}/${session.totalQuestions} 题（${String.format(Locale.US, "%.0f", accuracy)}%）",
                fontSize = 12.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "${formatScore(session.totalScore)} 分",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = scoreColor,
            )
            Text(
                text = "满分 ${formatScore(session.maxScore)}",
                fontSize = 11.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

fun formatScore(score: Double): String {
    return if (score % 1.0 == 0.0) {
        score.toInt().toString()
    } else {
        String.format(Locale.US, "%.1f", score)
    }
}

fun formatDateTime(millis: Long): String {
    val sdf = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
    return sdf.format(Date(millis))
}

fun sourceTypeLabel(sourceType: String): String = when (sourceType.uppercase()) {
    "MD" -> "Markdown 导入"
    "TXT" -> "TXT 导入"
    "JSON" -> "JSON 导入"
    "PASTE" -> "粘贴导入"
    "MANUAL" -> "手动录入"
    "SIMILAR_AI" -> "AI 同类题"
    else -> "本地题库"
}
