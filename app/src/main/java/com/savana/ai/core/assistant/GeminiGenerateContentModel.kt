package com.savana.ai.core.assistant

import com.savana.ai.core.tools.ToolFunction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Adaptador REST do Gemini GenerateContent. Não mantém estado remoto: todo o histórico
 * necessário é enviado pelo AssistantEngine, facilitando troca futura de provedores.
 */
class GeminiGenerateContentModel(
    private val apiKey: String,
    private val model: String = DEFAULT_MODEL,
    private val systemInstruction: String,
    private val transport: GeminiHttpTransport = OkHttpGeminiHttpTransport()
) : AssistantModel {

    init {
        require(apiKey.isNotBlank()) { "A chave Gemini não foi configurada." }
        require(model.matches(Regex("[A-Za-z0-9._-]{1,100}"))) { "Identificador de modelo inválido." }
    }

    override suspend fun respond(
        messages: List<AssistantMessage>,
        tools: List<ToolFunction>
    ): AssistantModelResponse {
        val requestBody = buildRequest(messages, tools).toString()
        val response = transport.post(
            url = "$BASE_URL/models/$model:generateContent",
            apiKey = apiKey,
            body = requestBody
        )
        if (response.statusCode !in 200..299) {
            throw IOException("Gemini retornou HTTP ${response.statusCode}.")
        }
        return parseResponse(response.body)
    }

    internal fun buildRequest(
        messages: List<AssistantMessage>,
        tools: List<ToolFunction>
    ): JSONObject {
        val contents = JSONArray()
        messages.forEach { message ->
            when (message.role) {
                AssistantEngine.ROLE_USER -> contents.put(
                    JSONObject().put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", message.content)))
                )
                AssistantEngine.ROLE_ASSISTANT -> {
                    val preserved = message.providerPayload?.takeIf { it.isNotBlank() }
                    if (preserved != null) {
                        // Reenvia o conteúdo original do modelo sem descartar metadados exigidos por alguns modelos.
                        contents.put(JSONObject(preserved))
                    } else {
                        val parts = JSONArray()
                        if (message.content.isNotBlank()) parts.put(JSONObject().put("text", message.content))
                        message.toolCalls.forEach { call ->
                            parts.put(
                                JSONObject().put(
                                    "functionCall",
                                    JSONObject().put("name", call.name)
                                        .put("args", JSONObject(call.arguments))
                                )
                            )
                        }
                        if (parts.length() > 0) contents.put(JSONObject().put("role", "model").put("parts", parts))
                    }
                }
                AssistantEngine.ROLE_TOOL -> {
                    val functionName = message.toolName ?: return@forEach
                    contents.put(
                        JSONObject().put("role", "user").put(
                            "parts",
                            JSONArray().put(
                                JSONObject().put(
                                    "functionResponse",
                                    JSONObject().put("name", functionName)
                                        .put("response", JSONObject().put("result", message.content))
                                )
                            )
                        )
                    )
                }
            }
        }

        val request = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemInstruction))))
            .put("contents", contents)

        if (tools.isNotEmpty()) {
            val declarations = JSONArray()
            tools.forEach { tool ->
                val properties = JSONObject()
                tool.parameters.forEach { (name, description) ->
                    properties.put(name, JSONObject().put("type", "STRING").put("description", description))
                }
                val schema = JSONObject().put("type", "OBJECT").put("properties", properties)
                if (tool.parameters.isNotEmpty()) {
                    schema.put("required", JSONArray(tool.parameters.keys.toList()))
                }
                declarations.put(
                    JSONObject().put("name", tool.name)
                        .put("description", tool.description)
                        .put("parameters", schema)
                )
            }
            request.put("tools", JSONArray().put(JSONObject().put("function_declarations", declarations)))
        }
        return request
    }

    internal fun parseResponse(body: String): AssistantModelResponse {
        val root = JSONObject(body)
        val candidates = root.optJSONArray("candidates")
            ?: throw IOException("Resposta Gemini sem candidatos.")
        if (candidates.length() == 0) throw IOException("Gemini não retornou conteúdo.")
        val parts = candidates.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
            ?: throw IOException("Resposta Gemini sem partes de conteúdo.")

        val text = StringBuilder()
        val calls = mutableListOf<AssistantToolCall>()
        for (index in 0 until parts.length()) {
            val part = parts.optJSONObject(index) ?: continue
            val partText = part.optString("text")
            if (part.has("text") && partText.isNotBlank()) {
                if (text.isNotEmpty()) text.append('\n')
                text.append(partText)
            }
            val functionCall = part.optJSONObject("functionCall") ?: continue
            val name = functionCall.optString("name").takeIf { it.isNotBlank() } ?: continue
            val argsObject = functionCall.optJSONObject("args") ?: JSONObject()
            val args = LinkedHashMap<String, Any?>()
            argsObject.keys().forEach { key -> args[key] = argsObject.get(key) }
            calls += AssistantToolCall(
                id = functionCall.optString("id").ifBlank { "gemini_call_$index" },
                name = name,
                arguments = args
            )
        }
        return AssistantModelResponse(\n            text = text.toString().ifBlank { null },\n            toolCalls = calls,\n            providerPayload = candidates.optJSONObject(0)?.optJSONObject("content")?.toString()\n        )
    }

    companion object {
        const val DEFAULT_MODEL = "gemini-2.5-flash"
        private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
    }
}

data class GeminiHttpResponse(val statusCode: Int, val body: String)

interface GeminiHttpTransport {
    suspend fun post(url: String, apiKey: String, body: String): GeminiHttpResponse
}

class OkHttpGeminiHttpTransport(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()
) : GeminiHttpTransport {
    override suspend fun post(url: String, apiKey: String, body: String): GeminiHttpResponse =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(url)
                .header("x-goog-api-key", apiKey)
                .header("Content-Type", "application/json")
                .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                GeminiHttpResponse(response.code, response.body?.string().orEmpty())
            }
        }
}
