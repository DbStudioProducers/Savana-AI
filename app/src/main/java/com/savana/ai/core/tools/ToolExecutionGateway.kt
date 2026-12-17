package com.savana.ai.core.tools

/**
 * Explicit provenance for assistant tool requests. Callers must preserve the
 * origin when forwarding a request; Skill requests never use the core route.
 */
sealed class ToolOrigin {
    object Assistant : ToolOrigin()
    data class Skill(val id: String) : ToolOrigin()
}

class ToolExecutionGateway(private val registry: ToolRegistry) {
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
