package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.itachiDataStore by preferencesDataStore(name = "itachi_preferences")

class PreferencesStore(private val context: Context) {
    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val VOICE_SPEED = floatPreferencesKey("voice_speed")
        val CLOUD_SYNC = booleanPreferencesKey("cloud_sync")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val DAILY_REQUEST_LIMIT = intPreferencesKey("daily_request_limit")
        val EXTRA_SPEND_BUDGET = doublePreferencesKey("extra_spend_budget")
        val AVIE_SIZE_DP = intPreferencesKey("avie_size_dp")
        val AVIE_OPACITY = floatPreferencesKey("avie_opacity")
        val AVIE_DOCK_RIGHT = booleanPreferencesKey("avie_dock_right")
        val ACTIVE_PROVIDER_ID = stringPreferencesKey("active_provider_id")
        val API_REQUESTS_TODAY = intPreferencesKey("api_requests_today")
        val LAST_LATENCY_MS = longPreferencesKey("last_latency_ms")
    }

    val preferences: Flow<AppPreferences> = context.itachiDataStore.data.map { p ->
        AppPreferences(
            darkTheme = p[Keys.DARK_THEME] ?: true,
            languageCode = p[Keys.LANGUAGE_CODE] ?: "bn",
            voiceSpeed = p[Keys.VOICE_SPEED] ?: 1.0f,
            cloudSyncEnabled = p[Keys.CLOUD_SYNC] ?: true,
            onboardingDone = p[Keys.ONBOARDING_DONE] ?: false,
            dailyRequestLimit = p[Keys.DAILY_REQUEST_LIMIT] ?: 200,
            extraSpendBudgetUsd = p[Keys.EXTRA_SPEND_BUDGET] ?: 0.0,
            avieSizeDp = p[Keys.AVIE_SIZE_DP] ?: 56,
            avieOpacity = p[Keys.AVIE_OPACITY] ?: 0.94f,
            avieDockRight = p[Keys.AVIE_DOCK_RIGHT] ?: true,
            activeProviderId = p[Keys.ACTIVE_PROVIDER_ID] ?: "default_gemini",
            apiRequestsToday = p[Keys.API_REQUESTS_TODAY] ?: 0,
            lastLatencyMs = p[Keys.LAST_LATENCY_MS] ?: 0L
        )
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.itachiDataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setLanguage(code: String) {
        context.itachiDataStore.edit { it[Keys.LANGUAGE_CODE] = code }
    }

    suspend fun setVoiceSpeed(speed: Float) {
        context.itachiDataStore.edit { it[Keys.VOICE_SPEED] = speed.coerceIn(0.6f, 1.8f) }
    }

    suspend fun setCloudSync(enabled: Boolean) {
        context.itachiDataStore.edit { it[Keys.CLOUD_SYNC] = enabled }
    }

    suspend fun setOnboardingDone(done: Boolean) {
        context.itachiDataStore.edit { it[Keys.ONBOARDING_DONE] = done }
    }

    suspend fun setDailyRequestLimit(limit: Int) {
        context.itachiDataStore.edit { it[Keys.DAILY_REQUEST_LIMIT] = limit.coerceIn(10, 10000) }
    }

    suspend fun setExtraSpendBudget(usd: Double) {
        context.itachiDataStore.edit { it[Keys.EXTRA_SPEND_BUDGET] = usd.coerceAtLeast(0.0) }
    }

    suspend fun updateAvie(sizeDp: Int, opacity: Float, dockRight: Boolean) {
        context.itachiDataStore.edit {
            it[Keys.AVIE_SIZE_DP] = sizeDp.coerceIn(48, 84)
            it[Keys.AVIE_OPACITY] = opacity.coerceIn(0.45f, 1.0f)
            it[Keys.AVIE_DOCK_RIGHT] = dockRight
        }
    }

    suspend fun setActiveProvider(id: String) {
        context.itachiDataStore.edit { it[Keys.ACTIVE_PROVIDER_ID] = id }
    }

    suspend fun recordAiUsage(latencyMs: Long) {
        context.itachiDataStore.edit {
            it[Keys.API_REQUESTS_TODAY] = (it[Keys.API_REQUESTS_TODAY] ?: 0) + 1
            it[Keys.LAST_LATENCY_MS] = latencyMs.coerceAtLeast(0L)
        }
    }

    suspend fun resetDailyUsage() {
        context.itachiDataStore.edit { it[Keys.API_REQUESTS_TODAY] = 0 }
    }
}
