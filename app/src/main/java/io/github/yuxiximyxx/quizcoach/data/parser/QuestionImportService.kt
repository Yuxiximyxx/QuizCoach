package io.github.yuxiximyxx.quizcoach.data.parser

import io.github.yuxiximyxx.quizcoach.data.ai.GeminiApiClient
import io.github.yuxiximyxx.quizcoach.data.db.QuestionType

/**
 * 双引擎题库导入服务：
 * - .json 直接走本地确定性解析
 * - .md / .txt / 粘贴文本：若用户启用 AI 且已填 Key，按块调 Gemini 结构化解析（带实时进度回调）；
 *   解析失败的分块不丢失，自动尝试本地解析或保留为待修正草稿；无 Key 时自动走本地启发式解析。
 */
class QuestionImportService(
    private val geminiApiClient: GeminiApiClient,
) {
    suspend fun parseContent(
        rawText: String,
        fileName: String?,
        preferAi: Boolean,
        apiKey: String,
        baseUrl: String,
        model: String,
        onProgress: (String) -> Unit = {},
    ): ImportParseOutcome {
        val fallbackTitle = fileName
            ?.substringBeforeLast('.')
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: "导入试卷"

        val ext = fileName?.substringAfterLast('.', "")?.lowercase().orEmpty()
        val trimmed = rawText.trim()
        val isJson = ext == "json" || (ext.isEmpty() && (trimmed.startsWith("[") || trimmed.startsWith("{")))

        if (isJson) {
            onProgress("正在本地解析 JSON 题库…")
            return LocalQuestionParser.parseJson(rawText, fallbackTitle)
        }

        if (!preferAi || apiKey.isBlank()) {
            onProgress("正在使用本地解析器识别题目…")
            val local = LocalQuestionParser.parseMarkdownOrText(rawText, fallbackTitle)
            val notice = when {
                apiKey.isBlank() -> "未配置 API Key，已使用本地解析器（填 Key 后可启用 Gemini 智能解析）"
                else -> local.notice
            }
            return local.copy(notice = notice)
        }

        val chunks = LocalQuestionParser.splitIntoAiChunks(rawText)
        val collected = mutableListOf<ParsedQuestionDraft>()
        var aiTitle: String? = null
        var failedChunks = 0

        chunks.forEachIndexed { idx, chunk ->
            onProgress("Gemini 正在解析第 ${idx + 1}/${chunks.size} 段…")
            runCatching {
                geminiApiClient.parseQuestionsChunk(
                    apiKey = apiKey,
                    baseUrl = baseUrl,
                    model = model,
                    chunkText = chunk,
                )
            }.onSuccess { (title, drafts) ->
                if (aiTitle == null && !title.isNullOrBlank()) aiTitle = title
                if (drafts.isEmpty()) {
                    // AI 返回空列表时用本地解析器兜底，防止漏题
                    val fallback = LocalQuestionParser.parseMarkdownOrText(chunk, fallbackTitle).drafts
                    if (fallback.isNotEmpty()) {
                        collected.addAll(fallback)
                    } else {
                        failedChunks++
                        collected.add(buildFailedChunkDraft(idx + 1, chunk, "模型未提取出题目"))
                    }
                } else {
                    collected.addAll(drafts)
                }
            }.onFailure { err ->
                failedChunks++
                // 失败段落先尝试本地启发式解析兜底，并标记提示供人工核对
                val localFallback = LocalQuestionParser.parseMarkdownOrText(chunk, fallbackTitle).drafts
                if (localFallback.isNotEmpty()) {
                    collected.addAll(
                        localFallback.map { d ->
                            d.copy(fixNote = d.fixNote ?: "该段 AI 解析失败，已由本地解析兜底，请复核")
                        },
                    )
                } else {
                    collected.add(
                        buildFailedChunkDraft(idx + 1, chunk, err.message ?: "网络或格式异常"),
                    )
                }
            }
        }

        val notice = when {
            failedChunks > 0 -> "已完成解析，其中 $failedChunks 段 AI 解析异常已做本地兜底/标记待修正"
            else -> "Gemini 已解析 ${collected.size} 道题，请检查后入库"
        }

        return ImportParseOutcome(
            suggestedTitle = aiTitle ?: fallbackTitle,
            drafts = collected,
            usedAi = true,
            notice = notice,
        )
    }

    private fun buildFailedChunkDraft(chunkIndex: Int, rawChunk: String, reason: String): ParsedQuestionDraft {
        return ParsedQuestionDraft(
            localId = LocalQuestionParser.newId(),
            stem = rawChunk.take(300),
            options = LocalQuestionParser.defaultEmptyOptions(),
            correctAnswers = emptyList(),
            type = QuestionType.SINGLE,
            knowledgePoint = "待修正",
            rawExcerpt = rawChunk.take(600),
            fixNote = "第 $chunkIndex 段解析失败：$reason，请手动修正或拆分",
        )
    }
}
