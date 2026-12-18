package com.savana.ai.core.assistant

import com.savana.ai.core.AppSettings
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AssistantProviderFactoryTest {
    @Test
    fun detectsCredentialsForSelectedProviderOnly() {
        val settings = AppSettings(
            apiKey = "gemini-key",
            nvidiaNimApiKey = "",
            assistantProvider = AppSettings.PROVIDER_NVIDIA_NIM
        )
        assertFalse(AssistantProviderFactory.hasCredentials(settings))

        val withNvidia = settings.copy(nvidiaNimApiKey = "nvidia-key")
        assertTrue(AssistantProviderFactory.hasCredentials(withNvidia))
        assertFalse(
            AssistantProviderFactory.hasCredentials(
                withNvidia.copy(assistantProvider = AppSettings.PROVIDER_GEMINI, apiKey = "")
            )
        )
    }

    @Test
    fun createsSelectedProviderAdapter() {
        val base = AppSettings(apiKey = "gemini-key")
        assertTrue(
            AssistantProviderFactory.create(base, "system") is GeminiGenerateContentModel
        )

        val nvidia = base.copy(
            assistantProvider = AppSettings.PROVIDER_NVIDIA_NIM,
            nvidiaNimApiKey = "nvidia-key",
            nvidiaNimModel = "meta/test-model"
        )
        assertTrue(
            AssistantProviderFactory.create(nvidia, "system") is NvidiaNimChatModel
        )
    }
}
