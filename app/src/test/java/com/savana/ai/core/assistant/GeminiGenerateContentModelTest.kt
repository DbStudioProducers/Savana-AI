package com.savana.ai.core.assistant

import com.savana.ai.core.tools.ToolFunction
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiGenerateContentModelTest {

    @Test
    fun parsesTextAndFunctionCalls() {
        val model = model()
        val response = model.parseResponse(
            """{"candidates":[{"content":{"parts":[{"text":"Vou verificar."},{"functionCall":{"name":"open_app","args":{"nome":"Calculadora"}}}]}}]}"""
        )

        assertEquals("Vou verificar.", response.text)
        assertEquals(1, response.toolCalls.size)
        assertEquals("open_app", response.toolCalls.single().name)
        assertEquals("Calculadora", response.toolCalls.single().arguments["nome"])
    }

    @Test
    fun buildsGeminiHistoryAndFunctionDeclarations() {
        val model = model()
        val tool = ToolFunction("open_app", "Abre um aplicativo.", mapOf("nome" to "Nome do app")) { "ok" }
        val request = model.buildRequest(
            listOf(
                AssistantMessage(AssistantEngine.ROLE_USER, "Abra a calculadora."),
                AssistantMessage(
                    role = AssistantEngine.ROLE_ASSISTANT,
                    content = "Abrindo.",
                    toolCalls = listOf(AssistantToolCall("call-1", "open_app", mapOf("nome" to "Calculadora")))
                ),
                AssistantMessage(AssistantEngine.ROLE_TOOL, "Aberto.", toolName = "open_app")
            ),
            listOf(tool)
        )

        assertEquals("Instruções de teste", request.getJSONObject("systemInstruction")
            .getJSONArray("parts").getJSONObject(0).getString("text"))
        assertEquals(3, request.getJSONArray("contents").length())
        val declarations = request.getJSONArray("tools").getJSONObject(0)
            .getJSONArray("function_declarations")
        assertEquals("open_app", declarations.getJSONObject(0).getString("name"))
        assertEquals("STRING", declarations.getJSONObject(0).getJSONObject("parameters")
            .getJSONObject("properties").getJSONObject("nome").getString("type"))
        assertNotNull(request.getJSONArray("contents").getJSONObject(1)
            .getJSONArray("parts").getJSONObject(1).optJSONObject("functionCall"))
    }

    @Test
    fun preservesProviderPayloadForFollowUpFunctionResponse() {
        val model = model()
        val rawModelContent = """{"role":"model","parts":[{"functionCall":{"name":"open_app","args":{"nome":"Relógio"},"thoughtSignature":"signed-metadata"}}]}"""
        val request = model.buildRequest(
            listOf(
                AssistantMessage(
                    role = AssistantEngine.ROLE_ASSISTANT,
                    content = "",
                    toolCalls = listOf(AssistantToolCall("id", "open_app", mapOf("nome" to "Relógio"))),
                    providerPayload = rawModelContent
                ),
                AssistantMessage(AssistantEngine.ROLE_TOOL, "Aberto.", toolName = "open_app")
            ),
            emptyList()
        )
        val sentModelTurn = request.getJSONArray("contents").getJSONObject(0)
        assertEquals(
            "signed-metadata",
            sentModelTurn.getJSONArray("parts").getJSONObject(0)
                .getJSONObject("functionCall").getString("thoughtSignature")
        )
    }

    @Test
    fun sendsApiKeyInHeaderAndReturnsParsedResponse() = runBlocking {
        var capturedUrl = ""
        var capturedKey = ""
        var capturedBody = ""
        val transport = object : GeminiHttpTransport {
            override suspend fun post(url: String, apiKey: String, body: String): GeminiHttpResponse {
                capturedUrl = url
                capturedKey = apiKey
                capturedBody = body
                return GeminiHttpResponse(
                    200,
                    """{"candidates":[{"content":{"parts":[{"text":"Olá, senhor."}]}}]}"""
                )
            }
        }
        val model = model(transport)
        val result = model.respond(listOf(AssistantMessage(AssistantEngine.ROLE_USER, "Oi")), emptyList())

        assertEquals("Olá, senhor.", result.text)
        assertTrue(capturedUrl.endsWith("/models/gemini-2.5-flash:generateContent"))
        assertEquals("test-key", capturedKey)
        assertTrue(JSONObject(capturedBody).has("contents"))
    }

    private fun model(transport: GeminiHttpTransport = object : GeminiHttpTransport {
        override suspend fun post(url: String, apiKey: String, body: String) =
            GeminiHttpResponse(200, """{"candidates":[{"content":{"parts":[{"text":"ok"}]}}]}""")
    }) = GeminiGenerateContentModel(
        apiKey = "test-key",
        model = "gemini-2.5-flash",
        systemInstruction = "Instruções de teste",
        transport = transport
    )
}
