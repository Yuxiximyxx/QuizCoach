package io.github.yuxiximyxx.quizcoach.data.ai

import io.github.yuxiximyxx.quizcoach.data.db.OptionItem
import kotlinx.serialization.Serializable

data class GeminiModelOption(
    val id: String, // e.g. "gemini-2.5-flash"
    val displayName: String,
    val description: String = "",
)

data class WrongQuestionForAi(
    val questionId: Long,
    val stem: String,
    val options: List<OptionItem>,
    val userSelected: List<String>,
    val correctAnswers: List<String>,
    val knowledgePoint: String,
    val baseExplanation: String = "",
)

@Serializable
data class AiExplanationItem(
    val questionId: Long,
    val wrongReason: String,
    val correctConcept: String,
    val mnemonic: String,
)

@Serializable
data class AiExplanationBatchResponse(
    val explanations: List<AiExplanationItem> = emptyList(),
)

data class TutorChatTurn(
    val role: String, // "user" or "model"
    val content: String,
)

@Serializable
data class AiParsedQuestionDto(
    val stem: String = "",
    val options: List<OptionItem> = emptyList(),
    val correctAnswers: List<String> = emptyList(),
    val type: String = "SINGLE",
    val knowledgePoint: String = "综合",
    val explanation: String = "",
)

@Serializable
data class AiParsedBatchResponse(
    val title: String? = null,
    val questions: List<AiParsedQuestionDto> = emptyList(),
)
