package com.savana.ai.core.tools

/**
 * Preserva a origem da solicitação até o último ponto antes da execução.
 * Chamadas de Skills nunca podem cair no caminho privilegiado do assistente.
 */
sealed class ToolOrigin {
    object Assistant : ToolOrigin()
    data class Skill(val id: String) : ToolOrigin()
}

class ToolExecutionGateway(private val registry: ToolExecutionPort) {
    suspend fun execute(
        origin: ToolOrigin,
        name: String,
        args: Map<String, Any?>
    ): String = when (origin) {
        ToolOrigin.Assistant -> registry.execute(name, args)
        is ToolOrigin.Skill -> {
            if (origin.id.isBlank()) "Ação bloqueada: Skill inválida."
            else registry.executeForSkill(origin.id, name, args)
        }
    }
}
