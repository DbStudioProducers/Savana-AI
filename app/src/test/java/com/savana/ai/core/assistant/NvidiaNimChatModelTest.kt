package com.savana.ai.core.assistant

import com.savana.ai.core.tools.ToolFunction
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject

class NvidiaNimChatModelTest {
    @Test fun buildsOpenAiCompatibleRequestAndToolSchema() {
        val model = NvidiaNimChatModel("secret", "meta/test", "system", FakeTransport())
        val request = model.buildRequest(
            listOf(AssistantMessage("user", "Olá")),
            listOf(ToolFunction("get_time", "Obtém horário", mapOf("zone" to "Fuso"), { "" }))
        )
        assertEquals("meta/test", request.getString("model"))
        assertEquals("system", request.getJSONArray("messages").getJSONObject(0).getString("content"))
        assertEquals("Olá", request.getJSONArray("messages").getJSONObject(1).getString("content"))
        assertEquals("get_time", request.getJSONArray("tools").getJSONObject(0)
            .getJSONObject("function").getString("name"))
    }

    @Test fun parsesFunctionCallsAndPreservesProviderMessage() {
        val model = NvidiaNimChatModel("secret", "meta/test", "system", FakeTransport())
        val response = model.parseResponse(
            """{"choices":[{"message":{"role":"assistant","content":"","tool_calls":[{"id":"call_1","type":"function","function":{"name":"get_time","arguments":"{\"zone\":\"UTC\"}"}}]}}]}"""
        )
        assertEquals("get_time", response.toolCalls.single().name)
        assertEquals("UTC", response.toolCalls.single().arguments["zone"])
        assertNotNull(response.providerPayload)
        val history = model.buildRequest(
            listOf(
                AssistantMessage("assistant", "", toolCalls = response.toolCalls, providerPayload = response.providerPayload),
                AssistantMessage("tool", "12:00", toolCallId = "call_1", toolName = "get_time")
            ), emptyList()
        ).getJSONArray("messages")
        assertEquals("call_1", history.getJSONObject(1).getJSONArray("tool_calls")
            .getJSONObject(0).getString("id"))
        assertEquals("tool", history.getJSONObject(2).getString("role"))
    }

    @Test fun sendsBearerCredentialAndParsesText() = runBlocking {
        val transport = FakeTransport()
        val model = NvidiaNimChatModel("nvidia-secret", "meta/test", "system", transport)
        val result = model.respond(listOf(AssistantMessage("user", "Oi")), emptyList())
        assertEquals("Olá!", result.text)
        assertEquals("nvidia-secret", transport.apiKey)
    }

    private class FakeTransport : NvidiaNimHttpTransport {
        var apiKey = ""
        override suspend fun post(url: String, apiKey: String, body: String): NvidiaNimHttpResponse {
            this.apiKey = apiKey
            return NvidiaNimHttpResponse(
                200,
                """{"choices":[{"message":{"role":"assistant","content":"Olá!"}}]}"""
            )
        }
    }
}
