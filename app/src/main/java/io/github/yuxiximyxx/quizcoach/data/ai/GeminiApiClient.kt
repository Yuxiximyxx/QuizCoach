package io.github.yuxiximyxx.quizcoach.data.ai

import io.github.yuxiximyxx.quizcoach.data.db.OptionItem
import io.github.yuxiximyxx.quizcoach.data.db.QuestionType
import io.github.yuxiximyxx.quizcoach.data.parser.LocalQuestionParser
import io.github.yuxiximyxx.quizcoach.data.parser.ParsedQuestionDraft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

class GeminiApiException(message: String) : IOException(message)

/**
 * OpenAI 兼容 API 客户端（默认腾讯 TokenHub）：
 * - 通过 Authorization: Bearer 请求头传 Key，绝不拼入 URL，绝不打印或回显 API Key
 * - Base URL 留空默认 https://tokenhub.tencentmaas.com/v1，可改任意 OpenAI 兼容网关
 */
class GeminiApiClient {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun fetchModels(apiKey: String, baseUrl: String): List<GeminiModelOption> =
        withContext(Dispatchers.IO) {
            requireKey(apiKey)
            val url = "${normalizeBaseUrl(baseUrl)}/models"
            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $apiKey")
                .get()
                .build()

            val bodyStr = executeSafely(request, apiKey)
            val root = json.parseToJsonElement(bodyStr).jsonObject
            val modelsArr = root["data"] as? JsonArray ?: return@withContext emptyList()
            modelsArr.mapNotNull { elem ->
                val obj = elem as? JsonObject ?: return@mapNotNull null
                val id = obj["id"]?.jsonPrimitive?.contentOrNull?.trim()
                    ?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                GeminiModelOption(id = id, displayName = id, description = "")
            }.distinctBy { it.id }.sortedWith(
                compareBy<GeminiModelOption> { RECOMMENDED_MODELS.indexOf(it.id).let { i -> if (i < 0) Int.MAX_VALUE else i } }
                    .thenBy { it.id },
            )
        }

    suspend fun parseQuestionsChunk(
        apiKey: String,
        baseUrl: String,
        model: String,
        chunkText: String,
    ): Pair<String?, List<ParsedQuestionDraft>> = withContext(Dispatchers.IO) {
        requireKey(apiKey)
        val systemPrompt = """
            你是专业的题库结构化解析助手。请把用户提供的题库原始文本完整解析为严格 JSON，不要漏题，不要捏造原文不存在的题目。
            输出必须是 JSON 对象，格式如下：
            {
              "title": "试卷标题（可为 null）",
              "questions": [
                {
                  "stem": "题干正文（保留代码/换行，去除题干中泄露的参考答案字母）",
                  "options": [
                    {"label": "A", "text": "选项A文本"},
                    {"label": "B", "text": "选项B文本"}
                  ],
                  "correctAnswers": ["A"],
                  "type": "SINGLE 或 MULTIPLE",
                  "knowledgePoint": "简短知识点标签（2-10字，如 HTTP协议、进程调度）",
                  "explanation": "原文附带的解析（无则空字符串）"
                }
              ]
            }
            规则：
            1. options 的 label 统一用大写字母 A/B/C/D/...。
            2. correctAnswers 为大写字母数组；若超过1个正确答案则 type 必须为 MULTIPLE。
            3. 若某题原文确实缺失答案，correctAnswers 返回空数组 []，保留题干与选项供用户手动修正。
            4. 如果原文把多个选项写在同一行（例如「A. xxx B. yyy C. zzz D. www」），必须拆成独立的 A/B/C/D 对象放入 options 数组，严禁合并成一个选项 A。
            5. 只输出合法 JSON，不要附带任何解释文字。
        """.trimIndent()

        val rawResponse = generateContent(
            apiKey = apiKey,
            baseUrl = baseUrl,
            model = model,
            systemInstruction = systemPrompt,
            contents = buildJsonArray {
                add(
                    buildJsonObject {
                        put("role", "user")
                        put(
                            "parts",
                            buildJsonArray {
                                add(buildJsonObject { put("text", chunkText) })
                            },
                        )
                    },
                )
            },
            jsonMode = true,
            temperature = 0.1,
        )

        val cleaned = LocalQuestionParser.stripMarkdownCodeFence(rawResponse)
        val parsed = runCatching { json.decodeFromString<AiParsedBatchResponse>(cleaned) }
            .getOrElse {
                // 兜底：若模型直接返回数组而非包装对象，复用 LocalQuestionParser 容错解析
                val fallback = LocalQuestionParser.parseJson(cleaned)
                return@withContext null to fallback.drafts
            }

        val drafts = parsed.questions.map { dto ->
            val normalizedAnswers = dto.correctAnswers
                .flatMap { LocalQuestionParser.extractAnswerLetters(it) }
                .distinct()
                .sorted()
            val type = if (normalizedAnswers.size > 1) {
                QuestionType.MULTIPLE
            } else {
                QuestionType.fromName(dto.type)
            }
            val rawOptions = dto.options
                .mapIndexed { idx, opt ->
                    OptionItem(
                        label = opt.label.trim().uppercase().ifEmpty { ('A' + idx).toString() },
                        text = opt.text.trim(),
                    )
                }
            val options = LocalQuestionParser.normalizeParsedOptions(rawOptions)
                .ifEmpty { LocalQuestionParser.defaultEmptyOptions() }

            ParsedQuestionDraft(
                localId = LocalQuestionParser.newId(),
                stem = dto.stem.trim(),
                options = options,
                correctAnswers = normalizedAnswers,
                type = type,
                knowledgePoint = dto.knowledgePoint.trim().ifEmpty { "综合" },
                baseExplanation = dto.explanation.trim(),
            )
        }
        parsed.title?.trim()?.takeIf { it.isNotEmpty() } to drafts
    }

    suspend fun explainWrongQuestions(
        apiKey: String,
        baseUrl: String,
        model: String,
        wrongItems: List<WrongQuestionForAi>,
    ): List<AiExplanationItem> = withContext(Dispatchers.IO) {
        requireKey(apiKey)
        if (wrongItems.isEmpty()) return@withContext emptyList()

        val systemPrompt = """
            你是耐心精准的刷题教练。请对用户提交的每一道错题给出结构化中文讲解，返回严格 JSON：
            {
              "explanations": [
                {
                  "questionId": 123,
                  "wrongReason": "针对用户所选答案分析错因（2-4句，直击误区）",
                  "correctConcept": "讲清正确选项背后的核心概念与判断依据（清晰易懂）",
                  "mnemonic": "一句朗朗上口的记忆口诀（15-35字）"
                }
              ]
            }
            要求：必须覆盖输入的每一道 questionId，保持 questionId 原样返回；只输出 JSON。
        """.trimIndent()

        val allResults = mutableListOf<AiExplanationItem>()
        for (batch in wrongItems.chunked(8)) {
            val payloadText = buildString {
                appendLine("以下是需要讲解的错题列表：")
                batch.forEach { q ->
                    appendLine("---")
                    appendLine("questionId: ${q.questionId}")
                    appendLine("知识点: ${q.knowledgePoint}")
                    appendLine("题干: ${q.stem}")
                    appendLine("选项:")
                    q.options.forEach { opt -> appendLine("  ${opt.label}. ${opt.text}") }
                    appendLine("用户作答: ${q.userSelected.joinToString(",").ifEmpty { "未作答" }}")
                    appendLine("正确答案: ${q.correctAnswers.joinToString(",")}")
                    if (q.baseExplanation.isNotBlank()) {
                        appendLine("原题解析参考: ${q.baseExplanation}")
                    }
                }
            }
            val rawResponse = generateContent(
                apiKey = apiKey,
                baseUrl = baseUrl,
                model = model,
                systemInstruction = systemPrompt,
                contents = buildJsonArray {
                    add(
                        buildJsonObject {
                            put("role", "user")
                            put(
                                "parts",
                                buildJsonArray {
                                    add(buildJsonObject { put("text", payloadText) })
                                },
                            )
                        },
                    )
                },
                jsonMode = true,
                temperature = 0.3,
            )
            val cleaned = LocalQuestionParser.stripMarkdownCodeFence(rawResponse)
            val parsed = json.decodeFromString<AiExplanationBatchResponse>(cleaned)
            allResults.addAll(parsed.explanations)
        }
        allResults
    }

    suspend fun chatFollowUp(
        apiKey: String,
        baseUrl: String,
        model: String,
        question: WrongQuestionForAi,
        priorWrongReason: String?,
        priorCorrectConcept: String?,
        history: List<TutorChatTurn>,
        userMessage: String,
    ): String = withContext(Dispatchers.IO) {
        requireKey(apiKey)
        val systemPrompt = buildString {
            appendLine("你是刷题教练 App 的一对一答疑导师。请围绕下面这道题用清晰、精炼的中文回答用户追问，可适度使用加粗和行内代码帮助理解。")
            appendLine("【题目信息】")
            appendLine("知识点：${question.knowledgePoint}")
            appendLine("题干：${question.stem}")
            question.options.forEach { appendLine("${it.label}. ${it.text}") }
            appendLine("用户当时作答：${question.userSelected.joinToString(",").ifEmpty { "未作答" }}")
            appendLine("正确答案：${question.correctAnswers.joinToString(",")}")
            if (!priorWrongReason.isNullOrBlank()) appendLine("已给错因：$priorWrongReason")
            if (!priorCorrectConcept.isNullOrBlank()) appendLine("已给核心概念：$priorCorrectConcept")
            if (question.baseExplanation.isNotBlank()) appendLine("原解析：${question.baseExplanation}")
        }

        val contents = buildJsonArray {
            history.takeLast(14).forEach { turn ->
                add(
                    buildJsonObject {
                        put("role", if (turn.role == "model") "model" else "user")
                        put(
                            "parts",
                            buildJsonArray {
                                add(buildJsonObject { put("text", turn.content) })
                            },
                        )
                    },
                )
            }
            add(
                buildJsonObject {
                    put("role", "user")
                    put(
                        "parts",
                        buildJsonArray {
                            add(buildJsonObject { put("text", userMessage) })
                        },
                    )
                },
            )
        }

        generateContent(
            apiKey = apiKey,
            baseUrl = baseUrl,
            model = model,
            systemInstruction = systemPrompt,
            contents = contents,
            jsonMode = false,
            temperature = 0.4,
        ).trim()
    }

    suspend fun generateSimilarQuestions(
        apiKey: String,
        baseUrl: String,
        model: String,
        seedQuestions: List<WrongQuestionForAi>,
        count: Int,
    ): List<ParsedQuestionDraft> = withContext(Dispatchers.IO) {
        requireKey(apiKey)
        val safeCount = count.coerceIn(1, 30)
        val knowledgeSummary = seedQuestions.map { it.knowledgePoint }.distinct().joinToString("、")
        val systemPrompt = """
            你是专业命题老师。请根据用户的错题和薄弱知识点，全新命制 $safeCount 道同类型、同难度的巩固练习题（不要照抄原题题干，要换场景/换角度考察同一知识点）。
            输出严格 JSON：
            {
              "questions": [
                {
                  "stem": "新题题干",
                  "options": [
                    {"label": "A", "text": "选项A"},
                    {"label": "B", "text": "选项B"},
                    {"label": "C", "text": "选项C"},
                    {"label": "D", "text": "选项D"}
                  ],
                  "correctAnswers": ["B"],
                  "type": "SINGLE 或 MULTIPLE",
                  "knowledgePoint": "对应的薄弱知识点标签（尽量复用原题知识点名称）",
                  "explanation": "清晰解析（为什么选该项、其余干扰项错在哪）"
                }
              ]
            }
            规则：
            1. 严格生成 $safeCount 道题，每题 4 个选项（A-D），且答案必须准确无歧义。
            2. 多选题时 correctAnswers 含 2-4 个字母且 type 为 MULTIPLE。
            3. 只输出合法 JSON。
        """.trimIndent()

        val userPrompt = buildString {
            appendLine("重点巩固的知识点：$knowledgeSummary")
            appendLine("参考错题（最多取前 12 道作为命题风格参考）：")
            seedQuestions.take(12).forEachIndexed { idx, q ->
                appendLine("${idx + 1}. [${q.knowledgePoint}] ${q.stem}")
                q.options.forEach { appendLine("   ${it.label}. ${it.text}") }
                appendLine("   正确答案：${q.correctAnswers.joinToString(",")}")
            }
        }

        val rawResponse = generateContent(
            apiKey = apiKey,
            baseUrl = baseUrl,
            model = model,
            systemInstruction = systemPrompt,
            contents = buildJsonArray {
                add(
                    buildJsonObject {
                        put("role", "user")
                        put(
                            "parts",
                            buildJsonArray {
                                add(buildJsonObject { put("text", userPrompt) })
                            },
                        )
                    },
                )
            },
            jsonMode = true,
            temperature = 0.65,
        )

        val cleaned = LocalQuestionParser.stripMarkdownCodeFence(rawResponse)
        val parsed = json.decodeFromString<AiParsedBatchResponse>(cleaned)
        parsed.questions.mapNotNull { dto ->
            val answers = dto.correctAnswers
                .flatMap { LocalQuestionParser.extractAnswerLetters(it) }
                .distinct()
                .sorted()
            val rawOptions = dto.options
                .mapIndexed { i, opt ->
                    OptionItem(
                        label = opt.label.trim().uppercase().ifEmpty { ('A' + i).toString() },
                        text = opt.text.trim(),
                    )
                }
                .filter { it.text.isNotBlank() }
            val options = LocalQuestionParser.normalizeParsedOptions(rawOptions)
            if (dto.stem.isBlank() || options.size < 2 || answers.isEmpty()) return@mapNotNull null
            ParsedQuestionDraft(
                localId = LocalQuestionParser.newId(),
                stem = dto.stem.trim(),
                options = options,
                correctAnswers = answers,
                type = if (answers.size > 1) QuestionType.MULTIPLE else QuestionType.fromName(dto.type),
                knowledgePoint = dto.knowledgePoint.trim().ifEmpty {
                    seedQuestions.firstOrNull()?.knowledgePoint ?: "综合"
                },
                baseExplanation = dto.explanation.trim(),
            )
        }
    }

    private fun generateContent(
        apiKey: String,
        baseUrl: String,
        model: String,
        systemInstruction: String,
        contents: JsonArray,
        jsonMode: Boolean,
        temperature: Double,
    ): String {
        val cleanModel = model.trim().removePrefix("models/")
        val url = "${normalizeBaseUrl(baseUrl)}/chat/completions"
        // Gemini 风格 contents（role user/model + parts[].text）转 OpenAI messages
        val messages = buildJsonArray {
            add(buildJsonObject {
                put("role", "system")
                put("content", systemInstruction)
            })
            contents.forEach { elem ->
                val obj = elem as? JsonObject ?: return@forEach
                val role = when (obj["role"]?.jsonPrimitive?.contentOrNull) {
                    "model", "assistant" -> "assistant"
                    "system" -> "system"
                    else -> "user"
                }
                val text = (obj["parts"] as? JsonArray)
                    ?.mapNotNull { (it as? JsonObject)?.get("text")?.jsonPrimitive?.contentOrNull }
                    ?.joinToString("\n")
                    ?: obj["content"]?.jsonPrimitive?.contentOrNull
                    ?: return@forEach
                add(buildJsonObject {
                    put("role", role)
                    put("content", text)
                })
            }
        }
        fun payload(withJsonFormat: Boolean) = buildJsonObject {
            put("model", cleanModel)
            put("messages", messages)
            put("temperature", temperature)
            if (withJsonFormat) {
                put("response_format", buildJsonObject { put("type", "json_object") })
            }
        }
        fun call(withJsonFormat: Boolean): String {
            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $apiKey")
                .post(payload(withJsonFormat).toString().toRequestBody(jsonMediaType))
                .build()
            return executeSafely(request, apiKey)
        }
        // 个别模型不支持 response_format：400 时去掉该字段重试，靠提示词的 JSON 约束兜底
        val bodyStr = try {
            call(jsonMode)
        } catch (e: GeminiApiException) {
            if (jsonMode && e.message?.contains("请求参数有误") == true) call(false) else throw e
        }
        val root = json.parseToJsonElement(bodyStr).jsonObject
        val choices = root["choices"] as? JsonArray
            ?: throw GeminiApiException("模型未返回有效候选结果")
        val first = choices.firstOrNull()?.jsonObject
            ?: throw GeminiApiException("模型返回内容为空")
        val text = first["message"]?.jsonObject?.get("content")
            ?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (text.isEmpty()) throw GeminiApiException("模型返回文本为空")
        return text
    }

    private fun executeSafely(request: Request, apiKey: String): String {
        return try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val serverMsg = runCatching {
                        json.parseToJsonElement(body).jsonObject["error"]
                            ?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
                    }.getOrNull()
                    val cleanMsg = sanitize(serverMsg ?: "HTTP ${response.code}", apiKey)
                    val hint = when (response.code) {
                        400 -> "请求参数有误（请检查模型名称或输入内容）：$cleanMsg"
                        401, 403 -> "API Key 无效或无权限，请到设置页核对 Key"
                        404 -> "模型或接口不存在，请到设置页重新拉取模型列表"
                        429 -> "请求频率或配额超限，请稍后重试"
                        else -> "AI 请求失败（${response.code}）：$cleanMsg"
                    }
                    throw GeminiApiException(hint)
                }
                body
            }
        } catch (e: GeminiApiException) {
            throw e
        } catch (e: Exception) {
            throw GeminiApiException("网络连接失败：${sanitize(e.message ?: "请检查网络或自定义地址", apiKey)}")
        }
    }

    private fun requireKey(apiKey: String) {
        if (apiKey.isBlank()) {
            throw GeminiApiException("请先在「设置 → AI 服务」中填写 TokenHub API Key")
        }
    }

    private fun normalizeBaseUrl(baseUrl: String): String =
        baseUrl.trim().trimEnd('/').ifEmpty { "https://tokenhub.tencentmaas.com/v1" }

    private fun sanitize(message: String, apiKey: String): String {
        if (apiKey.isBlank()) return message
        return message.replace(apiKey, "***")
    }

    companion object {
        /** 刷题推荐模型（免费额度内），拉列表时排前面。 */
        val RECOMMENDED_MODELS = listOf(
            "deepseek-v4.1-flash-1214",
            "glm-5.3-flash",
            "glm-5.4",
            "kimi-k3.1-pro",
            "deepseek-v4-pro",
        )
    }
}
