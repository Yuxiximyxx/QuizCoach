package io.github.yuxiximyxx.quizcoach

import android.app.Application
import io.github.yuxiximyxx.quizcoach.data.ai.GeminiApiClient
import io.github.yuxiximyxx.quizcoach.data.db.QuizDatabase
import io.github.yuxiximyxx.quizcoach.data.parser.QuestionImportService
import io.github.yuxiximyxx.quizcoach.data.prefs.AppSettingsStore
import io.github.yuxiximyxx.quizcoach.data.prefs.SecureKeyStore
import io.github.yuxiximyxx.quizcoach.data.repo.QuizRepository

class QuizCoachApp : Application() {
    val database: QuizDatabase by lazy { QuizDatabase.getInstance(this) }
    val secureKeyStore: SecureKeyStore by lazy { SecureKeyStore(this) }
    val settingsStore: AppSettingsStore by lazy { AppSettingsStore(this) }
    val geminiApiClient: GeminiApiClient by lazy { GeminiApiClient() }
    val importService: QuestionImportService by lazy { QuestionImportService(geminiApiClient) }
    val repository: QuizRepository by lazy {
        QuizRepository(
            db = database,
            settingsStore = settingsStore,
            secureKeyStore = secureKeyStore,
            geminiApiClient = geminiApiClient,
            importService = importService,
        )
    }
}
