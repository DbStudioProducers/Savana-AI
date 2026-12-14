package com.savana.ai.core.tools.android

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.savana.ai.core.tools.ToolFunction
import com.savana.ai.core.tools.ToolProvider

class WebTools(private val context: Context) : ToolProvider {
    override val toolNames = listOf("open_website", "web_search")
    override fun getFunction(name: String) = when (name) {
        "open_website" -> ToolFunction(
            "open_website", "Abre um site no navegador padrão.",
            mapOf("endereco" to "endereço do site, ex.: youtube.com")
        ) { args ->
            val url = safeUrl(args["endereco"] as? String ?: "")
                ?: return@ToolFunction "Esse endereço não parece um site comum. Não abri."
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            "Site aberto: $url"
        }
        "web_search" -> ToolFunction(
            "web_search", "Pesquisa no Google.",
            mapOf("termo" to "o que pesquisar")
        ) { args ->
            val termo = (args["termo"] as? String ?: "").trim()
            if (termo.length > 200) return@ToolFunction "Essa pesquisa é comprida demais."
            context.startActivity(Intent(Intent.ACTION_WEB_SEARCH).apply {
                putExtra(android.app.SearchManager.QUERY, termo)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            "Pesquisa aberta: $termo"
        }
        else -> error("desconhecida: $name")
    }
    private fun safeUrl(raw: String): String? {
        val url = raw.trim()
        if (url.isEmpty() || url.length > 300) return null
        if (url.any { it.code < 0x20 || it == '\\' }) return null
        val withScheme = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
        val parsed = Uri.parse(withScheme)
        if (parsed.host.isNullOrBlank() || parsed.userInfo != null) return null
        return withScheme
    }
}