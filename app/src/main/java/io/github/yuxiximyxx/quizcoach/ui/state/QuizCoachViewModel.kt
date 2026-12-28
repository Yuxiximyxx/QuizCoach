package io.github.yuxiximyxx.quizcoach.ui.state

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.yuxiximyxx.quizcoach.QuizCoachApp
import io.github.yuxiximyxx.quizcoach.data.ai.GeminiModelOption
import io.github.yuxiximyxx.quizcoach.data.db.ExamSessionEntity
import io.github.yuxiximyxx.quizcoach.data.db.PracticeMode
import io.github.yuxiximyxx.quizcoach.data.db.QuizSetSummaryRow
import io.github.yuxiximyxx.quizcoach.data.parser.ParsedQuestionDraft
import io.github.yuxiximyxx.quizcoach.data.prefs.AppSettingsState
import io.github.yuxiximyxx.quizcoach.data.repo.WrongQuestionUiItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class QuizCoachViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as QuizCoachApp
    val repository = app.repository
    val settingsStore = app.settingsStore
    val secureKeyStore = app.secureKeyStore

    val settings: StateFlow<AppSettingsState> = settingsStore.state

    private val _hasApiKey = MutableStateFlow(secureKeyStore.hasApiKey())
    val hasApiKey: StateFlow<Boolean> = _hasApiKey.asStateFlow()

    private val _maskedApiKey = MutableStateFlow(secureKeyStore.maskedSummary())
    val maskedApiKey: StateFlow<String> = _maskedApiKey.asStateFlow()

    val quizSets: StateFlow<List<QuizSetSummaryRow>> = repository.observeQuizSets()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalQuestionCount: StateFlow<Int> = repository.observeTotalQuestionCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val latestInProgress: StateFlow<ExamSessionEntity?> = repository.observeLatestInProgress()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val completedHistory: StateFlow<List<ExamSessionEntity>> = repository.observeCompletedHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendingWrongCount: StateFlow<Int> = repository.observePendingWrongCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val wrongQuestions: StateFlow<List<WrongQuestionUiItem>> = repository.observeWrongQuestionDetails()
        .map { list -> list.map { repository.toWrongUiItem(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // 导入预览草稿缓冲
    private val _importDrafts = MutableStateFlow<List<ParsedQuestionDraft>>(emptyList())
    val importDrafts: StateFlow<List<ParsedQuestionDraft>> = _importDrafts.asStateFlow()

    // 设置页模型列表缓存
    private val _fetchedModels = MutableStateFlow<List<GeminiModelOption>>(emptyList())
    val fetchedModels: StateFlow<List<GeminiModelOption>> = _fetchedModels.asStateFlow()

    private val _fetchingModels = MutableStateFlow(false)
    val fetchingModels: StateFlow<Boolean> = _fetchingModels.asStateFlow()

    fun setImportDrafts(drafts: List<ParsedQuestionDraft>) {
        _importDrafts.value = drafts
    }

    fun updateImportDraft(updated: ParsedQuestionDraft) {
        _importDrafts.value = _importDrafts.value.map {
            if (it.localId == updated.localId) updated.copy(fixNote = null) else it
        }
    }

    fun addImportDraft(draft: ParsedQuestionDraft) {
        _importDrafts.value = _importDrafts.value + draft
    }

    fun removeImportDraft(localId: String) {
        _importDrafts.value = _importDrafts.value.filterNot { it.localId == localId }
    }

    fun saveApiKey(rawKey: String) {
        secureKeyStore.saveApiKey(rawKey)
        refreshKeyState()
    }

    fun clearApiKey() {
        secureKeyStore.clearApiKey()
        refreshKeyState()
    }

    fun refreshKeyState() {
        _hasApiKey.value = secureKeyStore.hasApiKey()
        _maskedApiKey.value = secureKeyStore.maskedSummary()
    }

    fun fetchModels(onResult: (Result<List<GeminiModelOption>>) -> Unit) {
        if (_fetchingModels.value) return
        _fetchingModels.value = true
        viewModelScope.launch {
            val res = runCatching { repository.fetchGeminiModels() }
            res.onSuccess { list -> _fetchedModels.value = list }
            _fetchingModels.value = false
            onResult(res)
        }
    }

    fun startQuizSet(
        quizSetId: Long,
        mode: PracticeMode,
        pointsPerQuestion: Double,
        timerLimitMinutes: Int,
        onStarted: (Long) -> Unit,
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                repository.startQuizSetSession(
                    quizSetId = quizSetId,
                    mode = mode,
                    pointsPerQuestion = pointsPerQuestion,
                    timerLimitMinutes = timerLimitMinutes,
                )
            }.onSuccess(onStarted).onFailure { onError(it.message ?: "启动练习失败") }
        }
    }

    fun startWrongPractice(
        items: List<WrongQuestionUiItem>,
        title: String,
        mode: PracticeMode,
        pointsPerQuestion: Double,
        timerLimitMinutes: Int,
        onStarted: (Long) -> Unit,
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                repository.startWrongBookSession(
                    questionIds = items.map { it.row.questionId },
                    title = title,
                    mode = mode,
                    pointsPerQuestion = pointsPerQuestion,
                    timerLimitMinutes = timerLimitMinutes,
                )
            }.onSuccess(onStarted).onFailure { onError(it.message ?: "无法开始错题练习") }
        }
    }
}
