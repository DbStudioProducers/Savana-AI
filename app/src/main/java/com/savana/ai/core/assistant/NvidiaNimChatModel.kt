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
 * Adaptador OpenAI-compatible para NVIDIA NIM hosted inference.
 * A chave é enviada somente no cabeçalho Authorization e nunca incluída em logs/erros.
 */
class NvidiaNimChatModel(
    private val apiKey: String,
    private val model: String,
    private val systemInstruction: String,
    private val transport: NvidiaNimHttpTransport = OkHttpNvidiaNimHttpTransport()
) : AssistantModel {
    init {
        require(apiKey.isNotBlank()) { "A chave NVIDIA NIM não foi configurada." }
        require(model.isNotBlank() && model.length <= 200) { "Identificador de modelo NVIDIA inválido." }
    }

    override suspend fun respond(
        messages: List<AssistantMessage>,
        tools: List<ToolFunction>
    ): AssistantModelResponse {
        val response = transport.post(
            url = ENDPOINT,
            apiKey = apiKey,
            body = buildRequest(messages, tools).toString()
        )
        if (response.statusCode !in 200..299) {
            throw IOException("NVIDIA NIM retornou HTTP ${response.statusCode}.")
        }
        return parseResponse(response.body)
    }

    internal fun buildRequest(messages: List<AssistantMessage>, tools: List<ToolFunction>): JSONObject {
        val payload = JSONArray()
        payload.put(JSONObject().put("role", "system").put("content", systemInstruction))
        messages.forEach { message ->
            when (message.role) {
                AssistantEngine.ROLE_USER -> payload.put(
                    JSONObject().put("role", "user").put("content", message.content)
                )
                AssistantEngine.ROLE_ASSISTANT -> {
                    val preserved = message.providerPayload?.takeIf { it.isNotBlank() }
                    if (preserved != null) {
                        payload.put(JSONObject(preserved))
                    } else {
                        val item = JSONObject().put("role", "assistant").put("content", message.content)
                        if (message.toolCalls.isNotEmpty()) {
                            val calls = JSONArray()
                            message.toolCalls.forEach { call ->
                                calls.put(
                                    JSONObject().put("id", call.id).put("type", "function")
                                        .put("function", JSONObject().put("name", call.name)
                                            .put("arguments", JSONObject(call.arguments).toString()))
                                )
                            }
                            item.put("tool_calls", calls)
                        }
                        payload.put(item)
                    }
                }
                AssistantEngine.ROLE_TOOL -> {
                    payload.put(
                        JSONObject().put("role", "tool")
                            .put("tool_call_id", message.toolCallId ?: "")
                            .put("content", message.content)
                    )
                }
            }
        }

        val request = JSONObject()
            .put("model", model)
            .put("messages", payload)
            .put("stream", false)

        if (tools.isNotEmpty()) {
            val declarations = JSONArray()
            tools.forEach { tool ->
                val properties = JSONObject()
                tool.parameters.forEach { (name, description) ->
                    properties.put(name, JSONObject().put("type", "string").put("description", description))
                }
                val schema = JSONObject().put("type", "object").put("properties", properties)
                if (tool.parameters.isNotEmpty()) schema.put("required", JSONArray(tool.parameters.keys.toList()))
                declarations.put(
                    JSONObject().put("type", "function")
                        .put("function", JSONObject().put("name", tool.name)
                            .put("description", tool.description).put("parameters", schema))
                )
            }
            request.put("tools", declarations)
        }
        return request
    }

    internal fun parseResponse(body: String): AssistantModelResponse {
        val root = JSONObject(body)
        val choice = root.optJSONArray("choices")?.optJSONObject(0)
            ?: throw IOException("Resposta NVIDIA NIM sem escolhas.")
        val message = choice.optJSONObject("message")
            ?: throw IOException("Resposta NVIDIA NIM sem mensagem.")
        val calls = mutableListOf<AssistantToolCall>()
        val toolCalls = message.optJSONArray("tool_calls") ?: JSONArray()
        for (index in 0 until toolCalls.length()) {
            val call = toolCalls.optJSONObject(index) ?: continue
            val function = call.optJSONObject("function") ?: continue
            val name = function.optString("name").takeIf { it.isNotBlank() } ?: continue
            val rawArgs = function.optString("arguments", "{}")
            val argsObject = try { JSONObject(rawArgs) } catch (_: Exception) { JSONObject() }
            val args = LinkedHashMap<String, Any?>()
            argsObject.keys().forEach { key -> args[key] = argsObject.get(key) }
            calls += AssistantToolCall(
                id = call.optString("id").ifBlank { "nvidia_call_$index" },
                name = name,
                arguments = args
            )
        }
        return AssistantModelResponse(
            text = message.optString("content").takeIf { it.isNotBlank() },
            toolCalls = calls,
            providerPayload = message.toString()
        )
    }

    companion object {
        const val DEFAULT_MODEL = "meta/llama-3.1-70b-instruct"
        const val ENDPOINT = "https://integrate.api.nvidia.com/v1/chat/completions"
    }
}

data class NvidiaNimHttpResponse(val statusCode: Int, val body: String)

interface NvidiaNimHttpTransport {
    suspend fun post(url: String, apiKey: String, body: String): NvidiaNimHttpResponse
}

class OkHttpNvidiaNimHttpTransport(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()
) : NvidiaNimHttpTransport {
    override suspend fun post(url: String, apiKey: String, body: String): NvidiaNimHttpResponse =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $apiKey")
                .header("Content-Type", "application/json")
                .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                NvidiaNimHttpResponse(response.code, response.body?.string().orEmpty())
            }
        }
}
