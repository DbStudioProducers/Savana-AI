package com.savana.ai.core.tools

import com.savana.ai.core.Errors
import com.savana.ai.core.permissions.PermissionsRepository
import com.savana.ai.core.security.PathGuard
import com.savana.ai.skills.SkillExecutionAuthorizer
import kotlinx.coroutines.withTimeout

/** Registro fechado de ferramentas e ponto único de aplicação das permissões. */
class ToolRegistry(
    private val permissions: PermissionsRepository,
    val guard: PathGuard,
    private val tools: List<ToolProvider>,
    private val skillAuthorizer: SkillExecutionAuthorizer? = null
) : ToolExecutionPort {
    private val toolMap: Map<String, ToolFunction> = buildMap {
        for (provider in tools) for (name in provider.toolNames) {
            require(name.isNotBlank()) { "nome de ferramenta vazio" }
            if (containsKey(name)) error("ferramenta duplicada: $name")
            val function = provider.getFunction(name)
            require(function.name == name) { "identificador divergente para ferramenta: $name" }
            put(name, function)
        }
    }

    val functions: List<ToolFunction> get() = toolMap.values.toList()
    val names: List<String> get() = toolMap.keys.toList()
    fun get(name: String): ToolFunction? = toolMap[name]

    /** Chamadas do núcleo do assistente ainda passam pela permissão global. */
    override suspend fun execute(name: String, args: Map<String, Any?>): String =
        executeAuthorized(name, args)

    /** Chamadas de Skills exigem autorização individual antes da permissão global. */
    override suspend fun executeForSkill(skillId: String, name: String, args: Map<String, Any?>): String {
        if (skillAuthorizer?.isAuthorized(skillId, name) != true) {
            return "Ação bloqueada: a Skill não está ativa ou não possui a permissão individual necessária."
        }
        return executeAuthorized(name, args)
    }

    private suspend fun executeAuthorized(name: String, args: Map<String, Any?>): String {
        val func = toolMap[name] ?: return "Ação não permitida."
        val model = permissions.load()
        if (!permissions.isPermitted(name, model)) return permissions.blockMessage(name)
        return try {
            withTimeout((timeoutFor(name) * 1000).toLong()) { Errors.safeTool { func.run(args) } }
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

/** Contrato pequeno que permite testar o roteamento sem depender do Android. */
interface ToolExecutionPort {
    suspend fun execute(name: String, args: Map<String, Any?>): String
    suspend fun executeForSkill(skillId: String, name: String, args: Map<String, Any?>): String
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
