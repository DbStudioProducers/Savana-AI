package com.savana.ai.core.tools.android

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.savana.ai.core.security.PathGuard
import com.savana.ai.core.tools.ToolFunction
import com.savana.ai.core.tools.ToolProvider

/** Ferramenta de e-mail: prepara (nunca envia). */
class OfficeTools(private val context: Context, private val guard: PathGuard) : ToolProvider {
    override val toolNames = listOf("draft_email")
    override fun getFunction(name: String) = when (name) {
        "draft_email" -> ToolFunction(
            "draft_email", "Prepara um e-mail e abre no app de e-mail padrão. Nunca envia.",
            mapOf("para" to "destinatário", "assunto" to "assunto", "corpo" to "texto")
        ) { args ->
            try {
                val para = (args["para"] as? String ?: "").trim()
                val assunto = (args["assunto"] as? String ?: "").trim()
                val corpo = (args["corpo"] as? String ?: "").trim()
                val intent = Intent(Intent.ACTION_SENDTO).apply {
                    data = Uri.parse("mailto:")
                    putExtra(Intent.EXTRA_EMAIL, if (para.isEmpty()) arrayOf() else para.split(",", ";").map { it.trim() }.toTypedArray())
                    putExtra(Intent.EXTRA_SUBJECT, assunto)
                    putExtra(Intent.EXTRA_TEXT, corpo)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                "Deixei o e-mail pronto para o senhor revisar e enviar."
            } catch (e: Exception) { "ERRO: \${e.message}" }
        }
        else -> error("desconhecida: $name")
    }
}