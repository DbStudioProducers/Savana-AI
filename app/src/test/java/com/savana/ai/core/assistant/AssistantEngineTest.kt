package com.savana.ai.core.assistant

import com.savana.ai.core.tools.ToolExecutionGateway
import com.savana.ai.core.tools.ToolExecutionPort
import com.savana.ai.core.tools.ToolFunction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AssistantEngineTest {

    private class FakePort : ToolExecutionPort {
        val executed = mutableListOf<String>()
        override suspend fun execute(name: String, args: Map<String, Any?>): String {
            executed += "assistant:$name"
            return "resultado:$name"
        }
        override suspend fun executeForSkill(skillId: String, name: String, args: Map<String, Any?>): String {
            executed += "skill:$skillId:$name"
            return "resultado:$name"
        }
    }

    private class QueueModel(private val responses: MutableList<AssistantModelResponse>) : AssistantModel {
        val received = mutableListOf<List<AssistantMessage>>()
        override suspend fun respond(
            messages: List<AssistantMessage>,
            tools: List<ToolFunction>
        ): AssistantModelResponse {
            received += messages
            return responses.removeAt(0)
        }
    }

    @Test
    fun toolCallIsRoutedAndItsResultReturnsToModelContext() = runBlocking {
        val port = FakePort()
        val model = QueueModel(mutableListOf(
            AssistantModelResponse(toolCalls = listOf(
                AssistantToolCall("call-1", "current_time", emptyMap())
            )),
            AssistantModelResponse(text = "São 10 horas, senhor.")
        ))
        val engine = AssistantEngine(model, ToolExecutionGateway(port), { emptyList() })

        val result = engine.reply(emptyList(), "Que horas são?")

        assertTrue(result is AssistantTurnResult.Completed)
        assertEquals(listOf("assistant:current_time"), port.executed)
        assertTrue(model.received.last().any { it.role == AssistantEngine.ROLE_TOOL && it.content == "resultado:current_time" })
        assertEquals(1, (result as AssistantTurnResult.Completed).toolCallsExecuted)
    }

    @Test
    fun tooManyToolCallsAreStoppedAtConfiguredLimit() = runBlocking {
        val port = FakePort()
        val model = QueueModel(mutableListOf(
            AssistantModelResponse(toolCalls = (1..3).map {
                AssistantToolCall("call-$it", "current_time", emptyMap())
            })
        ))
        val engine = AssistantEngine(model, ToolExecutionGateway(port), { emptyList() }, maxToolCallsPerTurn = 2)

        val result = engine.reply(emptyList(), "Execute várias ações")

        assertTrue(result is AssistantTurnResult.LimitReached)
        assertEquals(2, port.executed.size)
        assertEquals(2, (result as AssistantTurnResult.LimitReached).toolCallsExecuted)
    }

    @Test
    fun blankAndOversizedMessagesDoNotCallModel() = runBlocking {
        val port = FakePort()
        val model = QueueModel(mutableListOf())
        val engine = AssistantEngine(model, ToolExecutionGateway(port), { emptyList() })

        assertTrue(engine.reply(emptyList(), "   ") is AssistantTurnResult.Text)
        assertTrue(engine.reply(emptyList(), "x".repeat(AssistantEngine.MAX_USER_CHARS + 1)) is AssistantTurnResult.Text)
        assertTrue(model.received.isEmpty())
        assertTrue(port.executed.isEmpty())
    }

    @Test
    fun requestHistoryIsBounded() = runBlocking {
        val port = FakePort()
        val model = QueueModel(mutableListOf(AssistantModelResponse(text = "ok")))
        val engine = AssistantEngine(model, ToolExecutionGateway(port), { emptyList() })
        val history = (1..(AssistantEngine.MAX_HISTORY_MESSAGES + 7)).map {
            AssistantMessage(AssistantEngine.ROLE_USER, "mensagem-$it")
        }

        engine.reply(history, "nova mensagem")

        assertEquals(
            AssistantEngine.MAX_HISTORY_MESSAGES + 1,
            model.received.single().size
        )
        assertEquals("mensagem-8", model.received.single().first().content)
    }

    @Test
    fun cancellationIsNotConvertedIntoAnAssistantError() = runBlocking {
        val port = FakePort()
        val model = object : AssistantModel {
            override suspend fun respond(
                messages: List<AssistantMessage>,
                tools: List<ToolFunction>
            ): AssistantModelResponse = throw CancellationException("cancelled")
        }
        val engine = AssistantEngine(model, ToolExecutionGateway(port), { emptyList() })

        var propagated = false
        try {
            engine.reply(emptyList(), "teste")
        } catch (_: CancellationException) {
            propagated = true
        }
        assertTrue(propagated)
    }
}
