package com.savana.ai.core

import android.content.Context

/**
 * Configuração do Savana no Android (SharedPreferences).
 * Inclui o nome do assistente (padrão "Savana", personalizável).
 */
data class AppSettings(
    val apiKey: String = "",
    val liveModel: String = "gemini-3.1-flash-live-preview",
    val voice: String = "Charon",
    val userName: String = "",
    val assistantName: String = "Savana",
    val elevenLabsApiKey: String = "",
    val elevenLabsVoiceId: String = "",
    val elevenLabsModel: String = "eleven_flash_v2_5",
    val elevenLabsPausado: Boolean = false,
    val silenceMs: Int = 500,
    val headphones: Boolean = false,
    val respostaTimeoutS: Double = 12.0,
    val logDetalhado: Boolean = false,
    val deleteTimeoutS: Double = 120.0,
    val visual: String = "galaxia"
) {
    val hasApiKey: Boolean get() = apiKey.isNotBlank()
    val elevenLabsConfigurado: Boolean get() = elevenLabsApiKey.isNotBlank() && elevenLabsVoiceId.isNotBlank()
    val usesElevenLabs: Boolean get() = elevenLabsConfigurado && !elevenLabsPausado

    companion object {
        private const val PREFS = "savana_settings"

        fun load(context: Context): AppSettings {
            val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            return AppSettings(
                apiKey = p.getString("api_key", "") ?: "",
                voice = p.getString("voice", "Charon") ?: "Charon",
                userName = p.getString("user_name", "") ?: "",
                assistantName = p.getString("assistant_name", "Savana") ?: "Savana",
                elevenLabsApiKey = p.getString("el_api_key", "") ?: "",
                elevenLabsVoiceId = p.getString("el_voice_id", "") ?: "",
                elevenLabsPausado = p.getBoolean("el_pausado", false),
                silenceMs = p.getInt("silence_ms", 500),
                headphones = p.getBoolean("headphones", false),
                respostaTimeoutS = p.getFloat("resposta_timeout", 12f).toDouble(),
                logDetalhado = p.getBoolean("log_detalhado", false),
                visual = p.getString("visual", "galaxia") ?: "galaxia"
            )
        }

        fun save(context: Context, s: AppSettings) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("api_key", s.apiKey)
                .putString("voice", s.voice)
                .putString("user_name", s.userName)
                .putString("assistant_name", s.assistantName)
                .putString("el_api_key", s.elevenLabsApiKey)
                .putString("el_voice_id", s.elevenLabsVoiceId)
                .putBoolean("el_pausado", s.elevenLabsPausado)
                .putInt("silence_ms", s.silenceMs)
                .putBoolean("headphones", s.headphones)
                .putFloat("resposta_timeout", s.respostaTimeoutS.toFloat())
                .putBoolean("log_detalhado", s.logDetalhado)
                .putString("visual", s.visual)
                .apply()
        }
    }
}