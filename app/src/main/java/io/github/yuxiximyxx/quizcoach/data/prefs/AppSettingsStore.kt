package io.github.yuxiximyxx.quizcoach.data.prefs

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppSettingsState(
    val floatingBar: Boolean = true,
    val glassBar: Boolean = true,
    val geminiModel: String = DEFAULT_GEMINI_MODEL,
    val geminiBaseUrl: String = "",
    val pointsPerQuestion: Double = 2.5,
    val defaultTimerMinutes: Int = 60,
) {
    companion object {
        const val DEFAULT_GEMINI_MODEL = "gemini-2.5-flash"
        const val OFFICIAL_BASE_URL = "https://generativelanguage.googleapis.com"
    }

    val effectiveBaseUrl: String
        get() = geminiBaseUrl.trim().trimEnd('/').ifEmpty { OFFICIAL_BASE_URL }
}

class AppSettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(readState())
    val state: StateFlow<AppSettingsState> = _state.asStateFlow()

    private fun readState(): AppSettingsState = AppSettingsState(
        floatingBar = prefs.getBoolean(KEY_FLOATING_BAR, true),
        glassBar = prefs.getBoolean(KEY_GLASS_BAR, true),
        geminiModel = prefs.getString(KEY_GEMINI_MODEL, AppSettingsState.DEFAULT_GEMINI_MODEL)
            ?.trim().orEmpty().ifEmpty { AppSettingsState.DEFAULT_GEMINI_MODEL },
        geminiBaseUrl = prefs.getString(KEY_GEMINI_BASE_URL, "")?.trim().orEmpty(),
        pointsPerQuestion = prefs.getString(KEY_POINTS_PER_QUESTION, "2.5")
            ?.toDoubleOrNull()?.coerceIn(0.5, 100.0) ?: 2.5,
        defaultTimerMinutes = prefs.getInt(KEY_DEFAULT_TIMER_MINUTES, 60).coerceIn(0, 300),
    )

    fun setFloatingBar(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FLOATING_BAR, enabled).apply()
        _state.value = _state.value.copy(floatingBar = enabled)
    }

    fun setGlassBar(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_GLASS_BAR, enabled).apply()
        _state.value = _state.value.copy(glassBar = enabled)
    }

    fun setGeminiModel(model: String) {
        val cleaned = model.trim().removePrefix("models/").ifEmpty { AppSettingsState.DEFAULT_GEMINI_MODEL }
        prefs.edit().putString(KEY_GEMINI_MODEL, cleaned).apply()
        _state.value = _state.value.copy(geminiModel = cleaned)
    }

    fun setGeminiBaseUrl(url: String) {
        val cleaned = url.trim().trimEnd('/')
        prefs.edit().putString(KEY_GEMINI_BASE_URL, cleaned).apply()
        _state.value = _state.value.copy(geminiBaseUrl = cleaned)
    }

    fun setPointsPerQuestion(points: Double) {
        val safe = points.coerceIn(0.5, 100.0)
        prefs.edit().putString(KEY_POINTS_PER_QUESTION, safe.toString()).apply()
        _state.value = _state.value.copy(pointsPerQuestion = safe)
    }

    fun setDefaultTimerMinutes(minutes: Int) {
        val safe = minutes.coerceIn(0, 300)
        prefs.edit().putInt(KEY_DEFAULT_TIMER_MINUTES, safe).apply()
        _state.value = _state.value.copy(defaultTimerMinutes = safe)
    }

    companion object {
        private const val PREFS_NAME = "quizcoach_settings"
        private const val KEY_FLOATING_BAR = "floating_bar"
        private const val KEY_GLASS_BAR = "glass_bar"
        private const val KEY_GEMINI_MODEL = "gemini_model"
        private const val KEY_GEMINI_BASE_URL = "gemini_base_url"
        private const val KEY_POINTS_PER_QUESTION = "points_per_question"
        private const val KEY_DEFAULT_TIMER_MINUTES = "default_timer_minutes"
    }
}
