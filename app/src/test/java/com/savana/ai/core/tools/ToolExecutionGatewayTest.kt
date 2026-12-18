package com.savana.ai.core.tools

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolExecutionGatewayTest {

    private class RecordingPort : ToolExecutionPort {
        var assistantCalls = 0
        var skillCalls = 0
        var lastSkillId: String? = null
        var lastName: String? = null
        var lastArgs: Map<String, Any?>? = null

        override suspend fun execute(name: String, args: Map<String, Any?>): String {
            assistantCalls++
            lastName = name
            lastArgs = args
            return "assistant:$name"
        }

        override suspend fun executeForSkill(
            skillId: String,
            name: String,
            args: Map<String, Any?>
        ): String {
            skillCalls++
            lastSkillId = skillId
            lastName = name
            lastArgs = args
            return "skill:$skillId:$name"
        }
    }

    @Test
    fun assistantRequestsUseAssistantRoute() = runBlocking {
        val port = RecordingPort()
        val gateway = ToolExecutionGateway(port)
        val args = mapOf<String, Any?>("termo" to "Savana")

        assertEquals("assistant:web_search", gateway.execute(ToolOrigin.Assistant, "web_search", args))
        assertEquals(1, port.assistantCalls)
        assertEquals(0, port.skillCalls)
        assertEquals("web_search", port.lastName)
        assertEquals(args, port.lastArgs)
    }

    @Test
    fun skillRequestsKeepSkillIdentityAndNeverUseAssistantRoute() = runBlocking {
        val port = RecordingPort()
        val gateway = ToolExecutionGateway(port)
        val args = mapOf<String, Any?>("caminho" to "documentos")

        assertEquals(
            "skill:files.helper:list_folder",
            gateway.execute(ToolOrigin.Skill("files.helper"), "list_folder", args)
        )
        assertEquals(0, port.assistantCalls)
        assertEquals(1, port.skillCalls)
        assertEquals("files.helper", port.lastSkillId)
        assertEquals(args, port.lastArgs)
    }

    @Test
    fun blankSkillIdIsRejectedBeforeAnyExecution() = runBlocking {
        val port = RecordingPort()
        val gateway = ToolExecutionGateway(port)

        val result = gateway.execute(ToolOrigin.Skill("  "), "current_time", emptyMap())

        assertTrue(result.contains("Skill inválida"))
        assertEquals(0, port.assistantCalls)
        assertEquals(0, port.skillCalls)
    }
}
