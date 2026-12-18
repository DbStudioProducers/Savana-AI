package com.savana.ai.core

import android.content.Context
import com.savana.ai.core.security.SecretSettingsStore

/** Preferências do Savana AI. As credenciais são protegidas pelo Android Keystore. */
data class AppSettings(
    val apiKey: String = "",
    val liveModel: String = "gemini-3.1-flash-live-preview",
    val voice: String = "Charon",
    val userName: String = "",
    val assistantName: String = "Savana",
    val elevenLabsApiKey: String = "",
    val nvidiaNimApiKey: String = "",
    val assistantProvider: String = PROVIDER_GEMINI,
    val nvidiaNimModel: String = "meta/llama-3.1-70b-instruct",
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
    val elevenLabsConfigurado: Boolean
        get() = elevenLabsApiKey.isNotBlank() && elevenLabsVoiceId.isNotBlank()
    val usesElevenLabs: Boolean get() = elevenLabsConfigurado && !elevenLabsPausado

    companion object {
        const val PROVIDER_GEMINI = "gemini"
        const val PROVIDER_NVIDIA_NIM = "nvidia_nim"
        private const val PREFS = "savana_settings"

        fun load(context: Context): AppSettings {
            val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val keys = SecretSettingsStore.load(context, p)
            val provider = p.getString("assistant_provider", PROVIDER_GEMINI)
                ?: PROVIDER_GEMINI
            return AppSettings(
                apiKey = keys.gemini,
                liveModel = p.getString("live_model", "gemini-3.1-flash-live-preview")
                    ?: "gemini-3.1-flash-live-preview",
                voice = p.getString("voice", "Charon") ?: "Charon",
                userName = p.getString("user_name", "") ?: "",
                assistantName = p.getString("assistant_name", "Savana") ?: "Savana",
                elevenLabsApiKey = keys.elevenLabs,
                nvidiaNimApiKey = keys.nvidiaNim,
                assistantProvider = provider.takeIf {
                    it == PROVIDER_GEMINI || it == PROVIDER_NVIDIA_NIM
                } ?: PROVIDER_GEMINI,
                nvidiaNimModel = p.getString(
                    "nvidia_nim_model",
                    "meta/llama-3.1-70b-instruct"
                ) ?: "meta/llama-3.1-70b-instruct",
                elevenLabsVoiceId = p.getString("el_voice_id", "") ?: "",
                elevenLabsModel = p.getString("el_model", "eleven_flash_v2_5")
                    ?: "eleven_flash_v2_5",
                elevenLabsPausado = p.getBoolean("el_pausado", false),
                silenceMs = p.getInt("silence_ms", 500),
                headphones = p.getBoolean("headphones", false),
                respostaTimeoutS = p.getFloat("resposta_timeout", 12f).toDouble(),
                logDetalhado = p.getBoolean("log_detalhado", false),
                deleteTimeoutS = p.getFloat("delete_timeout", 120f).toDouble(),
                visual = p.getString("visual", "galaxia") ?: "galaxia"
            )
        }

        fun save(context: Context, settings: AppSettings) {
            require(settings.assistantProvider == PROVIDER_GEMINI ||
                settings.assistantProvider == PROVIDER_NVIDIA_NIM) {
                "Provedor de IA inválido."
            }
            require(settings.nvidiaNimModel.isNotBlank() &&
                settings.nvidiaNimModel.length <= 200) {
                "Identificador de modelo NVIDIA inválido."
            }

            val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            check(
                SecretSettingsStore.save(
                    context,
                    p,
                    settings.apiKey,
                    settings.elevenLabsApiKey,
                    settings.nvidiaNimApiKey
                )
            ) {
                "Não foi possível proteger as chaves de API. As credenciais antigas foram preservadas."
            }

            p.edit()
                .remove("api_key")
                .remove("el_api_key")
                .putString("live_model", settings.liveModel)
                .putString("voice", settings.voice)
                .putString("user_name", settings.userName)
                .putString("assistant_name", settings.assistantName)
                .putString("assistant_provider", settings.assistantProvider)
                .putString("nvidia_nim_model", settings.nvidiaNimModel)
                .putString("el_voice_id", settings.elevenLabsVoiceId)
                .putString("el_model", settings.elevenLabsModel)
                .putBoolean("el_pausado", settings.elevenLabsPausado)
                .putInt("silence_ms", settings.silenceMs)
                .putBoolean("headphones", settings.headphones)
                .putFloat("resposta_timeout", settings.respostaTimeoutS.toFloat())
                .putBoolean("log_detalhado", settings.logDetalhado)
                .putFloat("delete_timeout", settings.deleteTimeoutS.toFloat())
                .putString("visual", settings.visual)
                .apply()
        }
    }
}
