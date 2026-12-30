package io.github.yuxiximyxx.quizcoach.data.prefs

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * TokenHub API Key 加密存储（仅使用 EncryptedSharedPreferences，绝不写明文、绝不打日志）。
 */
class SecureKeyStore(context: Context) {
    private val appContext = context.applicationContext

    private val prefs: SharedPreferences by lazy {
        createEncryptedPrefs()
    }

    private fun createEncryptedPrefs(): SharedPreferences {
        return runCatching {
            buildEncryptedPrefs()
        }.getOrElse {
            // 若 Keystore 密钥损坏（如系统恢复后残留旧密文），清理后重建空加密库，不回退明文
            appContext.deleteSharedPreferences(PREFS_NAME)
            buildEncryptedPrefs()
        }
    }

    private fun buildEncryptedPrefs(): SharedPreferences {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            appContext,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    fun getApiKey(): String = prefs.getString(KEY_GEMINI_API_KEY, "")?.trim().orEmpty()

    fun hasApiKey(): Boolean = getApiKey().isNotEmpty()

    fun saveApiKey(rawKey: String) {
        val trimmed = rawKey.trim()
        if (trimmed.isEmpty()) {
            clearApiKey()
        } else {
            prefs.edit().putString(KEY_GEMINI_API_KEY, trimmed).apply()
        }
    }

    fun clearApiKey() {
        prefs.edit().remove(KEY_GEMINI_API_KEY).apply()
    }

    /** 仅返回脱敏摘要供设置页展示，绝不暴露完整 Key。 */
    fun maskedSummary(): String {
        val key = getApiKey()
        if (key.isEmpty()) return "未配置"
        if (key.length <= 8) return "已配置（****）"
        return "${key.take(4)}••••${key.takeLast(4)}"
    }

    companion object {
        private const val PREFS_NAME = "quizcoach_secure_prefs"
        private const val KEY_GEMINI_API_KEY = "gemini_api_key"
    }
}
