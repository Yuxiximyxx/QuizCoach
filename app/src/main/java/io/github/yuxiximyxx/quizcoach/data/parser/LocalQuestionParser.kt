package io.github.yuxiximyxx.quizcoach.data.parser

import io.github.yuxiximyxx.quizcoach.data.db.OptionItem
import io.github.yuxiximyxx.quizcoach.data.db.QuestionType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.UUID

/**
 * 确定性本地解析器：
 * 1. JSON 题库（支持数组或 {"title":..., "questions":[...]}，兼容多字段别名）
 * 2. Markdown / TXT 题库（支持 40+ 题启发式解析：章节标题推断知识点、单行/多行选项、
 *    题尾答案/解析/知识点行、题干内联答案、以及文末集中「参考答案」区块）
 */
object LocalQuestionParser {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val headingRegex = Regex("""^#{1,6}\s+(.+)$""")
    private val answerSectionRegex = Regex("""^#{0,6}\s*(参考答案|标准答案|答案汇总|答案与解析|答案解析)\s*[:：]?\s*$""")
    private val questionStartRegex = Regex(
        """^(?:(?:#{1,6}\s*)?(?:\*\*)?(?:第\s*(\d+)\s*题|[Qq]\s*(\d+)\s*[.、:：)\]]|(\d+)\s*[.、:：)\]]|[（(]\s*(\d+)\s*[）)])(?:\*\*)?\s*)(.*)$""",
    )
    private val optionLineRegex = Regex(
        """^(?:>\s*)?(?:[-*+]\s*)?(?:\[[ xX]\]\s*)?(?:\*\*)?(?:[（(]\s*([A-Ha-h])\s*[）)]|([A-Ha-h])(?:\*\*)?\s*[.．、:：)\]])(?:\*\*)?\s*(.+)$""",
    )
    // 注意：Android ART 使用 ICU 正则引擎，严禁在逆序环视 (?<=...) 内使用不定长量词（如 \s{2,}），
    // 否则会触发 PatternSyntaxException 导致对象类初始化失败（Release 混淆后表现为 NoClassDefFoundError）。
    // 支持同行单空格、多空格、Tab、全角空格、分号或竖线分隔的选项（例如 "A. xxx B. yyy C. zzz D. www"）。
    private val inlineOptionSplitRegex = Regex(
        """(?:^|[\s\u3000]+|[;；|｜])(?:\*\*)?(?:[（(]\s*([A-Ha-h])\s*[）)]|([A-Ha-h])(?:\*\*)?\s*[.．、:：)\]])(?:\*\*)?\s*""",
    )
    private val htmlBrRegex = Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE)
    private val answerLineRegex = Regex(
        """^(?:\*\*)?(?:【\s*(?:正确)?答案\s*】|(?:正确|参考|标准)?答案|Answer)(?:\*\*)?\s*[:：]?\s*(.*)$""",
        RegexOption.IGNORE_CASE,
    )
    private val explanationLineRegex = Regex(
        """^(?:\*\*)?(?:【\s*(?:题目)?(?:解析|解释|分析)\s*】|(?:题目)?(?:解析|解释|分析)|Explanation)(?:\*\*)?\s*[:：]?\s*(.*)$""",
        RegexOption.IGNORE_CASE,
    )
    private val knowledgeLineRegex = Regex(
        """^(?:\*\*)?(?:【\s*(?:知识点|考点|分类|标签)\s*】|(?:知识点|考点|分类|标签)|Topic|Tag)(?:\*\*)?\s*[:：]?\s*(.*)$""",
        RegexOption.IGNORE_CASE,
    )
    private val typeLineRegex = Regex(
        """^(?:\*\*)?(?:【\s*题型\s*】|题型|Type)(?:\*\*)?\s*[:：]?\s*(.*)$""",
        RegexOption.IGNORE_CASE,
    )
    private val inlineStemAnswerRegex = Regex("""[（(]\s*([A-Ha-h]{1,6})\s*[）)]""")
    private val bottomAnswerPairRegex = Regex("""(\d+)\s*[.、:：)\]]\s*([A-Ha-h](?:\s*[,，、/\s]?\s*[A-Ha-h])*)""")

    fun parseJson(raw: String, fallbackTitle: String = "导入题库"): ImportParseOutcome {
        val cleaned = stripMarkdownCodeFence(raw).trim()
        val root = runCatching { json.parseToJsonElement(cleaned) }.getOrElse { err ->
            return ImportParseOutcome(
                suggestedTitle = fallbackTitle,
                drafts = listOf(
                    ParsedQuestionDraft(
                        localId = newId(),
                        stem = "",
                        options = defaultEmptyOptions(),
                        correctAnswers = emptyList(),
                        type = QuestionType.SINGLE,
                        knowledgePoint = "综合",
                        rawExcerpt = raw.take(400),
                        fixNote = "JSON 格式解析失败：${err.message ?: "语法错误"}，请手动录入或修正。",
                    ),
                ),
                usedAi = false,
                notice = "JSON 解析失败，已保留原片段供手动修正",
            )
        }

        var suggestedTitle = fallbackTitle
        val array: JsonArray = when (root) {
            is JsonArray -> root
            is JsonObject -> {
                root.stringField("title", "name", "quizTitle")?.let {
                    if (it.isNotBlank()) suggestedTitle = it.trim()
                }
                val candidate = root["questions"] ?: root["items"] ?: root["data"] ?: root["list"]
                (candidate as? JsonArray) ?: JsonArray(emptyList())
            }
            else -> JsonArray(emptyList())
        }

        val drafts = array.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            parseJsonQuestionObject(obj)
        }

        return ImportParseOutcome(
            suggestedTitle = suggestedTitle,
            drafts = drafts,
            usedAi = false,
            notice = if (drafts.isEmpty()) "JSON 中未找到题目数组（支持根数组或 questions 字段）" else null,
        )
    }

    private fun parseJsonQuestionObject(obj: JsonObject): ParsedQuestionDraft {
        val stem = obj.stringField("stem", "question", "title", "content", "prompt").orEmpty().trim()
        val rawOptions = obj["options"] ?: obj["choices"]
        val options = parseJsonOptions(rawOptions)
        val rawAnswer = obj["correctAnswers"] ?: obj["answers"] ?: obj["answer"] ?: obj["correctAnswer"]
        val answers = parseJsonAnswers(rawAnswer)
        val typeStr = obj.stringField("type", "questionType")
        val type = when {
            answers.size > 1 -> QuestionType.MULTIPLE
            !typeStr.isNullOrBlank() -> QuestionType.fromName(typeStr)
            stem.contains("多选") || stem.contains("多项选择") -> QuestionType.MULTIPLE
            else -> QuestionType.SINGLE
        }
        val knowledge = obj.stringField("knowledgePoint", "knowledge", "topic", "tag", "category")
            ?.trim().orEmpty().ifEmpty { "综合" }
        val explanation = obj.stringField("explanation", "baseExplanation", "analysis", "reason")
            .orEmpty().trim()

        return ParsedQuestionDraft(
            localId = newId(),
            stem = stem,
            options = options.ifEmpty { defaultEmptyOptions() },
            correctAnswers = answers,
            type = type,
            knowledgePoint = knowledge,
            baseExplanation = explanation,
            rawExcerpt = obj.toString().take(300),
        )
    }

    private fun parseJsonOptions(elem: JsonElement?): List<OptionItem> {
        if (elem == null) return emptyList()
        return when (elem) {
            is JsonArray -> elem.mapIndexedNotNull { idx, item ->
                val defaultLabel = ('A' + idx).toString()
                when (item) {
                    is JsonPrimitive -> {
                        val raw = item.contentOrNull?.trim().orEmpty()
                        val match = optionLineRegex.matchEntire(raw)
                        if (match != null) {
                            val label = (match.groupValues[1].ifEmpty { match.groupValues[2] }).uppercase()
                            OptionItem(label, match.groupValues[3].trim())
                        } else {
                            OptionItem(defaultLabel, raw)
                        }
                    }
                    is JsonObject -> {
                        val label = item.stringField("label", "key", "id", "option")
                            ?.trim()?.uppercase()?.ifEmpty { defaultLabel } ?: defaultLabel
                        val text = item.stringField("text", "value", "content", "labelText").orEmpty().trim()
                        OptionItem(label, text)
                    }
                    else -> null
                }
            }
            is JsonObject -> elem.entries.map { (k, v) ->
                OptionItem(
                    label = k.trim().uppercase(),
                    text = (v as? JsonPrimitive)?.contentOrNull?.trim().orEmpty(),
                )
            }.sortedBy { it.label }
            else -> emptyList()
        }
    }

    private fun parseJsonAnswers(elem: JsonElement?): List<String> {
        if (elem == null) return emptyList()
        return when (elem) {
            is JsonArray -> elem.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
                .flatMap { extractAnswerLetters(it) }
                .distinct()
                .sorted()
            is JsonPrimitive -> extractAnswerLetters(elem.contentOrNull.orEmpty())
            else -> emptyList()
        }
    }

    fun parseMarkdownOrText(raw: String, fallbackTitle: String = "导入题库"): ImportParseOutcome {
        val normalized = raw.replace("\r\n", "\n").replace("\r", "\n")
        val allLines = normalized.lines()

        var suggestedTitle = fallbackTitle
        var currentSection = "综合"
        val bottomAnswers = mutableMapOf<Int, List<String>>()

        // 扫描是否存在文末集中「参考答案」区块
        val answerSectionIdx = allLines.indexOfFirst { answerSectionRegex.matches(it.trim()) }
        val questionLines = if (answerSectionIdx >= 0) {
            val tailText = allLines.drop(answerSectionIdx + 1).joinToString("\n")
            bottomAnswerPairRegex.findAll(tailText).forEach { m ->
                val num = m.groupValues[1].toIntOrNull()
                val letters = extractAnswerLetters(m.groupValues[2])
                if (num != null && letters.isNotEmpty()) {
                    bottomAnswers[num] = letters
                }
            }
            allLines.take(answerSectionIdx)
        } else {
            allLines
        }

        // 切分题块
        data class RawBlock(
            val number: Int?,
            val section: String,
            val lines: MutableList<String>,
        )

        val blocks = mutableListOf<RawBlock>()
        var currentBlock: RawBlock? = null
        var inCodeFence = false

        for (rawLine in questionLines) {
            val trimmed = rawLine.trim()
            if (trimmed.startsWith("```")) {
                inCodeFence = !inCodeFence
                currentBlock?.lines?.add(rawLine)
                continue
            }
            if (inCodeFence) {
                currentBlock?.lines?.add(rawLine)
                continue
            }

            if (trimmed.isEmpty()) {
                currentBlock?.lines?.add("")
                continue
            }

            // 识别非题号 Markdown 标题作为标题/知识点提示
            val qMatch = questionStartRegex.matchEntire(trimmed)
            val hMatch = headingRegex.matchEntire(trimmed)
            if (hMatch != null && qMatch == null) {
                val titleText = hMatch.groupValues[1].trim().replace("**", "")
                if (trimmed.startsWith("# ") && suggestedTitle == fallbackTitle && titleText.length <= 40) {
                    suggestedTitle = titleText
                } else if (titleText.isNotEmpty() && titleText.length <= 32) {
                    currentSection = cleanSectionTitle(titleText)
                }
                continue
            }

            // 忽略分隔线
            if (trimmed == "---" || trimmed == "***" || trimmed == "___") {
                continue
            }

            if (qMatch != null) {
                val numStr = qMatch.groupValues[1]
                    .ifEmpty { qMatch.groupValues[2] }
                    .ifEmpty { qMatch.groupValues[3] }
                    .ifEmpty { qMatch.groupValues[4] }
                val num = numStr.toIntOrNull()
                val rest = qMatch.groupValues[5].trim()

                // 避免把题干正文里偶然的数字列表误拆成新题：仅当当前块已经出现过选项或答案，或者编号连续/首题时新起题块
                val looksLikeNewQuestion = currentBlock == null ||
                    currentBlock.lines.any { line ->
                        optionLineRegex.matches(line.trim()) || answerLineRegex.matches(line.trim())
                    } ||
                    (num != null && currentBlock.number != null && num == currentBlock.number + 1)

                if (looksLikeNewQuestion) {
                    currentBlock = RawBlock(num, currentSection, mutableListOf(rest))
                    blocks.add(currentBlock)
                } else {
                    currentBlock.lines.add(rawLine)
                }
            } else {
                if (currentBlock != null) {
                    currentBlock.lines.add(rawLine)
                }
            }
        }

        val drafts = blocks.mapIndexed { idx, block ->
            parseSingleBlock(
                lines = block.lines,
                defaultSection = block.section,
                fallbackBottomAnswer = block.number?.let { bottomAnswers[it] }
                    ?: bottomAnswers[idx + 1],
            )
        }

        return ImportParseOutcome(
            suggestedTitle = suggestedTitle,
            drafts = drafts,
            usedAi = false,
            notice = if (drafts.isEmpty()) "未识别到标准题号格式，可改用 Gemini 解析或手动录入" else null,
        )
    }

    private fun parseSingleBlock(
        lines: List<String>,
        defaultSection: String,
        fallbackBottomAnswer: List<String>?,
    ): ParsedQuestionDraft {
        val stemLines = mutableListOf<String>()
        val options = mutableListOf<OptionItem>()
        var answers = listOf<String>()
        val explanationLines = mutableListOf<String>()
        var knowledgePoint = defaultSection
        var explicitType: QuestionType? = null

        var stage = 0 // 0=stem, 1=options, 2=explanation
        var inCode = false

        val expandedLines = lines.flatMap { line ->
            if (htmlBrRegex.containsMatchIn(line)) line.split(htmlBrRegex) else listOf(line)
        }

        for (rawLine in expandedLines) {
            val trimmed = rawLine.trim()
            if (trimmed.startsWith("```")) {
                inCode = !inCode
                when (stage) {
                    0 -> stemLines.add(rawLine)
                    2 -> explanationLines.add(rawLine)
                    1 -> if (options.isNotEmpty()) {
                        val last = options.removeAt(options.lastIndex)
                        options.add(last.copy(text = "${last.text}\n$rawLine"))
                    }
                }
                continue
            }
            if (inCode) {
                when (stage) {
                    0 -> stemLines.add(rawLine)
                    2 -> explanationLines.add(rawLine)
                    1 -> if (options.isNotEmpty()) {
                        val last = options.removeAt(options.lastIndex)
                        options.add(last.copy(text = "${last.text}\n$rawLine"))
                    }
                }
                continue
            }
            if (trimmed.isEmpty()) {
                if (stage == 0 && stemLines.isNotEmpty()) stemLines.add("")
                if (stage == 2 && explanationLines.isNotEmpty()) explanationLines.add("")
                continue
            }

            // 答案行
            val ansMatch = answerLineRegex.matchEntire(trimmed)
            if (ansMatch != null) {
                val extracted = extractAnswerLetters(ansMatch.groupValues[1])
                if (extracted.isNotEmpty()) {
                    answers = extracted
                }
                // 某些行同时写「答案：A 解析：xxx」
                val inlineExp = Regex("""(?:解析|解释)\s*[:：]\s*(.+)$""").find(ansMatch.groupValues[1])
                if (inlineExp != null) {
                    explanationLines.add(inlineExp.groupValues[1].trim())
                    stage = 2
                }
                continue
            }

            // 解析行
            val expMatch = explanationLineRegex.matchEntire(trimmed)
            if (expMatch != null) {
                if (expMatch.groupValues[1].isNotBlank()) {
                    explanationLines.add(expMatch.groupValues[1].trim())
                }
                stage = 2
                continue
            }

            // 知识点行
            val kpMatch = knowledgeLineRegex.matchEntire(trimmed)
            if (kpMatch != null) {
                val kp = kpMatch.groupValues[1].trim().replace("**", "")
                if (kp.isNotEmpty()) knowledgePoint = kp
                continue
            }

            // 题型行
            val typeMatch = typeLineRegex.matchEntire(trimmed)
            if (typeMatch != null) {
                explicitType = QuestionType.fromName(typeMatch.groupValues[1])
                continue
            }

            // 单行多选项，例如 "A. 选项1   B. 选项2   C. 选项3   D. 选项4"
            val inlineOptions = tryParseInlineOptions(trimmed)
            if (inlineOptions != null) {
                options.addAll(inlineOptions)
                stage = 1
                continue
            }

            // 单选项行
            val optMatch = optionLineRegex.matchEntire(trimmed)
            if (optMatch != null) {
                val label = (optMatch.groupValues[1].ifEmpty { optMatch.groupValues[2] }).uppercase()
                val text = optMatch.groupValues[3].trim()
                options.add(OptionItem(label, text))
                stage = 1
                continue
            }

            when (stage) {
                0 -> stemLines.add(rawLine)
                1 -> if (options.isNotEmpty()) {
                    val last = options.removeAt(options.lastIndex)
                    options.add(last.copy(text = "${last.text}\n$trimmed"))
                } else {
                    stemLines.add(rawLine)
                }
                2 -> explanationLines.add(trimmed)
            }
        }

        var stem = stemLines.joinToString("\n").trim()

        // 若无显式答案行，优先用文末参考答案，再尝试提取题干内联括号答案如「下列正确的是（A）」
        if (answers.isEmpty() && !fallbackBottomAnswer.isNullOrEmpty()) {
            answers = fallbackBottomAnswer
        }
        if (answers.isEmpty()) {
            val inlineMatches = inlineStemAnswerRegex.findAll(stem).toList()
            val candidate = inlineMatches.lastOrNull()
            if (candidate != null) {
                val letters = extractAnswerLetters(candidate.groupValues[1])
                if (letters.isNotEmpty() && letters.all { l -> options.any { it.label == l } }) {
                    answers = letters
                    // 把题干里暴露的答案替换为填空括号，防止做题剧透
                    stem = stem.replaceRange(candidate.range, "（ ）")
                }
            }
        }

        // 识别题干内 [单选]/[多选] 标记
        val inferredType = when {
            answers.size > 1 -> QuestionType.MULTIPLE
            explicitType != null -> explicitType
            stem.contains("多选") || stem.contains("多项选择") -> QuestionType.MULTIPLE
            else -> QuestionType.SINGLE
        }

        // 选项去重、单选项二次拆分兜底并按字母序整理
        val normalizedOptions = normalizeParsedOptions(options)

        return ParsedQuestionDraft(
            localId = newId(),
            stem = stem,
            options = normalizedOptions.ifEmpty { defaultEmptyOptions() },
            correctAnswers = answers.distinct().sorted(),
            type = inferredType,
            knowledgePoint = knowledgePoint.ifBlank { "综合" },
            baseExplanation = explanationLines.joinToString("\n").trim(),
            rawExcerpt = lines.joinToString("\n").trim().take(400),
        )
    }

    /**
     * 兜底规范化选项列表：若上游（本地或 Gemini）误把 A/B/C/D 合并到单个选项里，自动二次拆开。
     */
    fun normalizeParsedOptions(options: List<OptionItem>): List<OptionItem> {
        val cleaned = options
            .map { OptionItem(it.label.trim().uppercase(), it.text.trim()) }
            .filter { it.label.isNotEmpty() }
            .distinctBy { it.label }
            .sortedBy { it.label }

        if (cleaned.size == 1) {
            val single = cleaned.first()
            val reconstructed = "${single.label}. ${single.text}"
            val split = tryParseInlineOptions(reconstructed)
            if (split != null && split.size >= 2) {
                return split.distinctBy { it.label }.sortedBy { it.label }
            }
            // 若内部含换行（如多行全被塞进 A），按行重拆
            if (single.text.contains('\n') || htmlBrRegex.containsMatchIn(single.text)) {
                val subLines = reconstructed.split(htmlBrRegex).flatMap { it.lines() }
                val resplit = mutableListOf<OptionItem>()
                for (sub in subLines) {
                    val t = sub.trim()
                    if (t.isEmpty()) continue
                    val inline = tryParseInlineOptions(t)
                    if (inline != null) {
                        resplit.addAll(inline)
                        continue
                    }
                    val m = optionLineRegex.matchEntire(t)
                    if (m != null) {
                        val lbl = (m.groupValues[1].ifEmpty { m.groupValues[2] }).uppercase()
                        resplit.add(OptionItem(lbl, m.groupValues[3].trim()))
                    } else if (resplit.isNotEmpty()) {
                        val last = resplit.removeAt(resplit.lastIndex)
                        resplit.add(last.copy(text = "${last.text}\n$t"))
                    }
                }
                if (resplit.size >= 2) {
                    return resplit.distinctBy { it.label }.sortedBy { it.label }
                }
            }
        }
        return cleaned
    }

    internal fun tryParseInlineOptions(line: String): List<OptionItem>? {
        val stripped = line.trim()
            .replace(Regex("""^(?:>\s*)?(?:[-*+]\s*)?(?:\[[ xX]\]\s*)?"""), "")
            .trim()
        if (stripped.isEmpty()) return null
        val allMatches = inlineOptionSplitRegex.findAll(stripped).toList()
        if (allMatches.size < 2) return null

        // 行首必须以选项标识开头（避免把普通正文里的字母编号误拆成选项）
        val first = allMatches.first()
        if (first.range.first != 0) return null
        val firstLabel = (first.groupValues[1].ifEmpty { first.groupValues[2] }).uppercase()
        if (firstLabel.length != 1) return null

        // 严格按字母递增顺序拾取匹配（例如 A -> B -> C -> D，或 C -> D），
        // 自动忽略选项正文内偶发的重复/无序英文点号（如 B.class、A.txt）
        val ordered = mutableListOf<Pair<String, MatchResult>>()
        ordered.add(firstLabel to first)
        var expectedChar = firstLabel[0] + 1

        for (i in 1 until allMatches.size) {
            val m = allMatches[i]
            val lbl = (m.groupValues[1].ifEmpty { m.groupValues[2] }).uppercase()
            if (lbl.length == 1 && lbl[0] == expectedChar) {
                ordered.add(lbl to m)
                expectedChar += 1
            }
        }
        if (ordered.size < 2) return null

        val items = mutableListOf<OptionItem>()
        for (i in ordered.indices) {
            val (label, m) = ordered[i]
            val start = m.range.last + 1
            val end = if (i + 1 < ordered.size) ordered[i + 1].second.range.first else stripped.length
            val text = stripped.substring(start, end)
                .trim()
                .trimEnd(';', '；', '|', '｜')
                .trim()
            if (text.isEmpty()) return null
            items.add(OptionItem(label, text))
        }
        return items
    }

    /** 把长文本按题块边界安全切分为若干片段，避免单次 Gemini 输出超 token 截断。 */
    fun splitIntoAiChunks(raw: String, maxCharsPerChunk: Int = 4500, maxQuestionsPerChunk: Int = 15): List<String> {
        val normalized = raw.replace("\r\n", "\n").trim()
        if (normalized.length <= maxCharsPerChunk) {
            val qCount = normalized.lines().count { questionStartRegex.matches(it.trim()) }
            if (qCount <= maxQuestionsPerChunk) return listOf(normalized)
        }
        val lines = normalized.lines()
        val chunks = mutableListOf<String>()
        val buf = StringBuilder()
        var questionsInChunk = 0
        var inCode = false

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.startsWith("```")) inCode = !inCode
            val isNewQ = !inCode && questionStartRegex.matches(trimmed)
            if (isNewQ && buf.isNotEmpty() && (buf.length >= maxCharsPerChunk || questionsInChunk >= maxQuestionsPerChunk)) {
                chunks.add(buf.toString().trim())
                buf.clear()
                questionsInChunk = 0
            }
            if (isNewQ) questionsInChunk++
            if (buf.isNotEmpty()) buf.append('\n')
            buf.append(line)
        }
        if (buf.isNotBlank()) {
            chunks.add(buf.toString().trim())
        }
        return chunks.ifEmpty { listOf(normalized) }
    }

    fun extractAnswerLetters(raw: String): List<String> {
        // 截断答案后面的解析或注释
        val beforeNote = raw.split(Regex("""[（(【\[]|解析|解释|因为|说明""")).firstOrNull().orEmpty()
        return Regex("""[A-Ha-h]""")
            .findAll(beforeNote)
            .map { it.value.uppercase() }
            .distinct()
            .sorted()
            .toList()
    }

    fun stripMarkdownCodeFence(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        val firstNewline = trimmed.indexOf('\n')
        if (firstNewline < 0) return trimmed
        val body = trimmed.substring(firstNewline + 1)
        val lastFence = body.lastIndexOf("```")
        return if (lastFence >= 0) body.substring(0, lastFence).trim() else body.trim()
    }

    private fun cleanSectionTitle(raw: String): String {
        return raw.replace(Regex("""^[一二三四五六七八九十\d]+[.、\s]+"""), "").trim().ifEmpty { raw }
    }

    private fun JsonObject.stringField(vararg names: String): String? {
        for (name in names) {
            val prim = this[name] as? JsonPrimitive ?: continue
            val value = prim.contentOrNull
            if (value != null) return value
        }
        return null
    }

    fun defaultEmptyOptions(): List<OptionItem> = listOf(
        OptionItem("A", ""),
        OptionItem("B", ""),
        OptionItem("C", ""),
        OptionItem("D", ""),
    )

    fun newId(): String = UUID.randomUUID().toString()
}
