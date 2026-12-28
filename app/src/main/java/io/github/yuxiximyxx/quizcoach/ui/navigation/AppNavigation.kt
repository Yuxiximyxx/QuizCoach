package io.github.yuxiximyxx.quizcoach.ui.navigation

enum class RootTab(val label: String) {
    Home("首页"),
    Bank("题库"),
    WrongBook("错题本"),
    Settings("设置"),
}

sealed interface AppScreen {
    data object RootTabs : AppScreen
    data class ImportPaste(val initialText: String = "", val fileName: String? = null) : AppScreen
    data class ImportPreview(
        val suggestedTitle: String,
        val sourceType: String,
        val notice: String? = null,
    ) : AppScreen

    data class QuizSetDetail(val quizSetId: Long) : AppScreen
    data class Practice(val sessionId: Long) : AppScreen
    data class ResultReview(val sessionId: Long) : AppScreen
    data class TutorChat(
        val questionId: Long,
        val sessionId: Long? = null,
        val userSelected: List<String> = emptyList(),
        val priorWrongReason: String? = null,
        val priorCorrectConcept: String? = null,
    ) : AppScreen

    data object About : AppScreen
}
