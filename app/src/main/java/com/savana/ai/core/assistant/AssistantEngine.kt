package com.savana.ai.core.assistant

import com.savana.ai.core.tools.ToolExecutionGateway
import com.savana.ai.core.tools.ToolFunction
import com.savana.ai.core.tools.ToolOrigin
import kotlinx.coroutines.CancellationException

/**
 * Orquestra um turno de conversa e um número limitado de chamadas de ferramentas.
 * A implementação concreta do modelo fica atrás de AssistantModel (Gemini, NVIDIA etc.).
 */
class AssistantEngine(
    private val model: AssistantModel,
    private val gateway: ToolExecutionGateway,
    private val availableTools: () -> List<ToolFunction>,
    private val maxToolCallsPerTurn: Int = DEFAULT_MAX_TOOL_CALLS
) {
    init {
        require(maxToolCallsPerTurn in 1..MAX_ALLOWED_TOOL_CALLS) {
            "Limite de chamadas de ferramentas fora do intervalo permitido."
        }
    }

    suspend fun reply(history: List<AssistantMessage>, userText: String): AssistantTurnResult {
        val prompt = userText.trim()
        if (prompt.isEmpty()) return AssistantTurnResult.Text("Pode falar, senhor.")
        if (prompt.length > MAX_USER_CHARS) {
            return AssistantTurnResult.Text("A mensagem é longa demais. Pode dividi-la em partes, senhor.")
        }

        // Mantém o contexto limitado para evitar crescimento ilimitado de memória e requisições.
        val messages = history.takeLast(MAX_HISTORY_MESSAGES).toMutableList()
        messages += AssistantMessage(role = ROLE_USER, content = prompt)
        var callsUsed = 0

        repeat(maxToolCallsPerTurn + 1) {
            val response = try {
                model.respond(messages.toList(), availableTools())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                return AssistantTurnResult.Text("Não consegui obter uma resposta agora. Verifique a conexão e tente novamente, senhor.")
            }

            if (response.toolCalls.isEmpty()) {
                val answer = response.text?.trim().orEmpty()
                return AssistantTurnResult.Completed(
                    messages = messages + AssistantMessage(ROLE_ASSISTANT, answer),
                    text = answer.ifEmpty { "Não recebi uma resposta utilizável, senhor." },
                    toolCallsExecuted = callsUsed
                )
            }

            messages += AssistantMessage(
                role = ROLE_ASSISTANT,
                content = response.text.orEmpty(),
                toolCalls = response.toolCalls,
                providerPayload = response.providerPayload
            )

            for (call in response.toolCalls) {
                if (callsUsed >= maxToolCallsPerTurn) {
                    return AssistantTurnResult.LimitReached(
                        messages = messages.toList(),
                        text = "Interrompi a sequência para evitar uma cadeia excessiva de ações, senhor.",
                        toolCallsExecuted = callsUsed
                    )
                }

                val result = gateway.execute(
                    origin = ToolOrigin.Assistant,
                    name = call.name,
                    args = call.arguments
                )
                messages += AssistantMessage(
                    role = ROLE_TOOL,
                    content = result,
                    toolCallId = call.id,
                    toolName = call.name
                )
                callsUsed++
            }
        }

        return AssistantTurnResult.LimitReached(
            messages = messages.toList(),
            text = "Interrompi a sequência para evitar uma cadeia excessiva de ações, senhor.",
            toolCallsExecuted = callsUsed
        )
    }

    companion object {
        const val DEFAULT_MAX_TOOL_CALLS = 4
        const val MAX_ALLOWED_TOOL_CALLS = 8
        const val MAX_USER_CHARS = 8_000
        const val MAX_HISTORY_MESSAGES = 40
        const val ROLE_USER = "user"
        const val ROLE_ASSISTANT = "assistant"
        const val ROLE_TOOL = "tool"
    }
}

interface AssistantModel {
    suspend fun respond(
        messages: List<AssistantMessage>,
        tools: List<ToolFunction>
    ): AssistantModelResponse
}

data class AssistantMessage(
    val role: String,
    val content: String,
    val toolCallId: String? = null,
    val toolName: String? = null,
    val toolCalls: List<AssistantToolCall> = emptyList(),
    /** Conteúdo bruto do provedor, preservado para metadados como thought signatures. */
    val providerPayload: String? = null
)

data class AssistantToolCall(
    val id: String,
    val name: String,
    val arguments: Map<String, Any?>
)

data class AssistantModelResponse(
    val text: String? = null,
    val toolCalls: List<AssistantToolCall> = emptyList(),
    val providerPayload: String? = null
)

sealed class AssistantTurnResult {
    data class Text(val text: String) : AssistantTurnResult()
    data class Completed(
        val messages: List<AssistantMessage>,
        val text: String,
        val toolCallsExecuted: Int
    ) : AssistantTurnResult()
    data class LimitReached(
        val messages: List<AssistantMessage>,
        val text: String,
        val toolCallsExecuted: Int
    ) : AssistantTurnResult()
}
