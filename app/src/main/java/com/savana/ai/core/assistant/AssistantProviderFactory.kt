package com.savana.ai.core.assistant

import com.savana.ai.core.AppSettings

/**
 * Constrói o adaptador de conversa conforme o provedor escolhido.
 * Não tenta usar uma chave vazia e não registra credenciais.
 */
object AssistantProviderFactory {
    fun create(
        settings: AppSettings,
        systemInstruction: String
    ): AssistantModel {
        return when (settings.assistantProvider) {
            AppSettings.PROVIDER_GEMINI -> GeminiGenerateContentModel(
                apiKey = settings.apiKey,
                model = GeminiGenerateContentModel.DEFAULT_MODEL,
                systemInstruction = systemInstruction
            )
            AppSettings.PROVIDER_NVIDIA_NIM -> NvidiaNimChatModel(
                apiKey = settings.nvidiaNimApiKey,
                model = settings.nvidiaNimModel,
                systemInstruction = systemInstruction
            )
            else -> throw IllegalArgumentException("Provedor de IA não reconhecido.")
        }
    }

    fun hasCredentials(settings: AppSettings): Boolean =
        when (settings.assistantProvider) {
            AppSettings.PROVIDER_GEMINI -> settings.apiKey.isNotBlank()
            AppSettings.PROVIDER_NVIDIA_NIM -> settings.nvidiaNimApiKey.isNotBlank()
            else -> false
        }
}
