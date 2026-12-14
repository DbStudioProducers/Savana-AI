package com.savana.ai.core.tools.android

import com.savana.ai.core.tools.ToolFunction
import com.savana.ai.core.tools.ToolProvider
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class SystemTools : ToolProvider {
    override val toolNames = listOf("current_time")
    override fun getFunction(name: String) = when (name) {
        "current_time" -> ToolFunction(
            "current_time", "Informa a data, o dia da semana e a hora atuais do celular.",
            emptyMap()
        ) { _ ->
            val now = LocalDateTime.now()
            val dias = listOf("segunda-feira","terca-feira","quarta-feira","quinta-feira","sexta-feira","sabado","domingo")
            val dataHora = now.format(DateTimeFormatter.ofPattern("dd/MM/yyyy, HH:mm"))
            "${dias[now.dayOfWeek.value - 1]}, $dataHora"
        }
        else -> error("desconhecida: $name")
    }
}