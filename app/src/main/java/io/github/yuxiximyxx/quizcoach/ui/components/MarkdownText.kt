package io.github.yuxiximyxx.quizcoach.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

private sealed interface MdBlock {
    data class Paragraph(val text: String) : MdBlock
    data class CodeBlock(val lang: String, val code: String) : MdBlock
}

/**
 * 轻量级 Markdown 渲染组件：
 * 支持加粗（**text**）、斜体（*text*）、行内代码（`code`）、围栏代码块（```...```）与换行。
 * 随系统字号（最高 200%）自适应放大，零 WebView 开销。
 */
@Composable
fun MarkdownText(
    markdown: String,
    modifier: Modifier = Modifier,
    color: Color = MiuixTheme.colorScheme.onSurface,
    fontSize: TextUnit = 15.sp,
    lineHeight: TextUnit = 22.sp,
) {
    val dark = MiuixTheme.colorScheme.surfaceContainer.luminance() < 0.5f
    val codeBg = if (dark) Color(0xFF1A1A1E) else Color(0xFFF0F2F5)
    val inlineCodeBg = if (dark) Color(0xFF2E323A) else Color(0xFFE8ECF2)
    val blocks = remember(markdown) { parseBlocks(markdown) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Paragraph -> {
                    val annotated = remember(block.text, inlineCodeBg, color) {
                        parseInline(block.text, inlineCodeBg, color)
                    }
                    Text(
                        text = annotated,
                        color = color,
                        fontSize = fontSize,
                        lineHeight = lineHeight,
                    )
                }

                is MdBlock.CodeBlock -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(codeBg, RoundedCornerShape(10.dp))
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = block.code,
                            color = color,
                            fontSize = (fontSize.value * 0.88f).sp,
                            lineHeight = (lineHeight.value * 0.88f).sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }
            }
        }
    }
}

private fun parseBlocks(raw: String): List<MdBlock> {
    val normalized = raw.replace("\r\n", "\n")
    val lines = normalized.lines()
    val result = mutableListOf<MdBlock>()
    val paraBuf = StringBuilder()
    val codeBuf = StringBuilder()
    var inCode = false
    var codeLang = ""

    fun flushPara() {
        val text = paraBuf.toString().trimEnd()
        if (text.isNotEmpty()) {
            result.add(MdBlock.Paragraph(text))
        }
        paraBuf.clear()
    }

    for (line in lines) {
        val trimmed = line.trimStart()
        if (trimmed.startsWith("```")) {
            if (!inCode) {
                flushPara()
                inCode = true
                codeLang = trimmed.removePrefix("```").trim()
            } else {
                result.add(MdBlock.CodeBlock(codeLang, codeBuf.toString().trimEnd()))
                codeBuf.clear()
                inCode = false
                codeLang = ""
            }
        } else if (inCode) {
            if (codeBuf.isNotEmpty()) codeBuf.append('\n')
            codeBuf.append(line)
        } else {
            if (paraBuf.isNotEmpty()) paraBuf.append('\n')
            paraBuf.append(line)
        }
    }
    if (inCode && codeBuf.isNotEmpty()) {
        result.add(MdBlock.CodeBlock(codeLang, codeBuf.toString().trimEnd()))
    } else {
        flushPara()
    }
    if (result.isEmpty()) {
        result.add(MdBlock.Paragraph(raw))
    }
    return result
}

private fun parseInline(text: String, inlineCodeBg: Color, baseColor: Color): AnnotatedString {
    return buildAnnotatedString {
        var i = 0
        val n = text.length
        while (i < n) {
            when {
                text.startsWith("**", i) -> {
                    val end = text.indexOf("**", i + 2)
                    if (end > i + 2) {
                        val startIdx = length
                        append(text.substring(i + 2, end))
                        addStyle(SpanStyle(fontWeight = FontWeight.Bold), startIdx, length)
                        i = end + 2
                    } else {
                        append('*')
                        i++
                    }
                }

                text[i] == '`' -> {
                    val end = text.indexOf('`', i + 1)
                    if (end > i + 1) {
                        val startIdx = length
                        append(" ${text.substring(i + 1, end)} ")
                        addStyle(
                            SpanStyle(
                                fontFamily = FontFamily.Monospace,
                                background = inlineCodeBg,
                                color = baseColor,
                            ),
                            startIdx,
                            length,
                        )
                        i = end + 1
                    } else {
                        append('`')
                        i++
                    }
                }

                text[i] == '*' && !text.startsWith("**", i) -> {
                    val end = text.indexOf('*', i + 1)
                    if (end > i + 1 && !text.substring(i + 1, end).contains('\n')) {
                        val startIdx = length
                        append(text.substring(i + 1, end))
                        addStyle(SpanStyle(fontStyle = FontStyle.Italic), startIdx, length)
                        i = end + 1
                    } else {
                        append('*')
                        i++
                    }
                }

                else -> {
                    append(text[i])
                    i++
                }
            }
        }
    }
}
