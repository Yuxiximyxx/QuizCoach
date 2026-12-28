package io.github.yuxiximyxx.quizcoach.data.parser

import io.github.yuxiximyxx.quizcoach.data.db.OptionItem
import io.github.yuxiximyxx.quizcoach.data.db.QuestionType

data class ParsedQuestionDraft(
    val localId: String,
    val stem: String,
    val options: List<OptionItem>,
    val correctAnswers: List<String>,
    val type: QuestionType,
    val knowledgePoint: String,
    val baseExplanation: String = "",
    val rawExcerpt: String = "",
    val fixNote: String? = null,
) {
    val validationError: String?
        get() = when {
            stem.isBlank() -> "题干为空"
            options.size < 2 -> "选项不足 2 个"
            options.any { it.text.isBlank() } -> "存在空选项内容"
            correctAnswers.isEmpty() -> "未识别到正确答案"
            correctAnswers.any { ans -> options.none { it.label.equals(ans, ignoreCase = true) } } ->
                "正确答案与选项字母不匹配"
            else -> null
        }

    val needsFix: Boolean get() = validationError != null || !fixNote.isNullOrBlank()
}

data class ImportParseOutcome(
    val suggestedTitle: String,
    val drafts: List<ParsedQuestionDraft>,
    val usedAi: Boolean,
    val notice: String? = null,
)
