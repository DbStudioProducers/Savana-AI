package com.savana.ai.core.tools.android

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.savana.ai.core.tools.ToolFunction
import com.savana.ai.core.tools.ToolProvider

/** Ferramentas de apps no Android (stub funcional). */
class AppTools(private val context: Context) : ToolProvider {
    override val toolNames = listOf("list_open_apps", "open_app", "close_app")
    override fun getFunction(name: String) = when (name) {
        "list_open_apps" -> ToolFunction(
            "list_open_apps", "Lista os aplicativos instalados (limitado por segurança).",
            emptyMap()
        ) { _ ->
            val pm = context.packageManager
            val apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
                .filter { pm.getLaunchIntentForPackage(it.packageName) != null }
                .take(15)
            if (apps.isEmpty()) "Não encontrei aplicativos."
            else apps.joinToString(" | ") { pm.getApplicationLabel(it).toString() }
        }
        "open_app" -> ToolFunction(
            "open_app", "Abre um aplicativo pelo nome.",
            mapOf("nome" to "nome do app")
        ) { args ->
            val nome = (args["nome"] as? String ?: "").lowercase()
            val pm = context.packageManager
            val alvo = pm.getInstalledApplications(PackageManager.GET_META_DATA)
                .firstOrNull { pm.getApplicationLabel(it).toString().lowercase().contains(nome) }
                ?: return@ToolFunction "Senhor, não encontrei o app '$nome'."
            pm.getLaunchIntentForPackage(alvo.packageName)?.let {
                context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                "Aberto: \${pm.getApplicationLabel(alvo)}"
            } ?: "Senhor, não consegui abrir '\${pm.getApplicationLabel(alvo)}'."
        }
        "close_app" -> ToolFunction(
            "close_app", "Fecha um aplicativo (no Android, apenas volta à tela inicial).",
            mapOf("nome" to "nome do app")
        ) { _ -> "No Android não consigo fechar apps diretamente; use o botão Início." }
        else -> error("desconhecida: $name")
    }
}