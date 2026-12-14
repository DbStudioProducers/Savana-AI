package com.savana.ai.core.tools

import com.savana.ai.core.Errors
import com.savana.ai.core.permissions.PermissionsRepository
import com.savana.ai.core.security.PathGuard
import kotlinx.coroutines.withTimeout

/** Registro das ferramentas: lista fechada de ações que a IA pode chamar. */
class ToolRegistry(
    private val permissions: PermissionsRepository,
    val guard: PathGuard,
    private val tools: List<ToolProvider>
) {
    private val toolMap: Map<String, ToolFunction> = buildMap {
        for (provider in tools) {
            for (name in provider.toolNames) {
                if (containsKey(name)) error("ferramenta duplicada: $name")
                put(name, provider.getFunction(name))
            }
        }
    }

    val functions: List<ToolFunction> get() = toolMap.values.toList()
    val names: List<String> get() = toolMap.keys.toList()
    fun get(name: String): ToolFunction? = toolMap[name]

    suspend fun execute(name: String, args: Map<String, Any?>): String {
        val func = toolMap[name] ?: return "Ação não permitida."
        val model = permissions.load()
        if (!permissions.isPermitted(name, model)) return permissions.blockMessage(name)
        return try {
            withTimeout((timeoutFor(name) * 1000).toLong()) {
                Errors.safeTool { func.run(args) }
            }
        } catch (_: kotlinx.coroutines.TimeoutCancellationException) {
            "ERRO: A ação demorou demais."
        } catch (e: Exception) {
            Errors.friendlyMessage(e)
        }
    }

    private fun timeoutFor(name: String): Int = when (name) {
        "delete_to_trash" -> 120
        else -> 20
    }
}

interface ToolProvider {
    val toolNames: List<String>
    fun getFunction(name: String): ToolFunction
}

data class ToolFunction(
    val name: String,
    val description: String,
    val parameters: Map<String, String>,
    val run: suspend (Map<String, Any?>) -> String
)