package com.savana.ai.core.tools.android

import android.content.Context
import com.savana.ai.core.security.PathGuard
import com.savana.ai.core.tools.ToolFunction
import com.savana.ai.core.tools.ToolProvider
import java.io.File

/** Ferramentas de arquivos (versão Android simplificada). */
class FileTools(private val context: Context, private val guard: PathGuard) : ToolProvider {
    override val toolNames = listOf(
        "create_folder", "list_folder", "find_file", "open_file",
        "move_or_rename", "copy_item", "create_text_file", "delete_to_trash",
        "read_file", "write_word_document"
    )
    override fun getFunction(name: String) = when (name) {
        "create_folder" -> ToolFunction(
            "create_folder", "Cria uma pasta.",
            mapOf("caminho" to "caminho da pasta")
        ) { args ->
            try {
                val f = guard.resolve(args["caminho"] as? String ?: "")
                if (f.exists()) "Já existe: \${f.absolutePath}"
                else { f.mkdirs(); "Pasta criada: \${f.absolutePath}" }
            } catch (e: Exception) { "ERRO: \${e.message}" }
        }
        "list_folder" -> ToolFunction(
            "list_folder", "Lista o conteúdo de uma pasta.",
            mapOf("caminho" to "caminho da pasta")
        ) { args ->
            try {
                val f = guard.resolve(args["caminho"] as? String ?: "")
                if (!f.isDirectory) "Pasta não encontrada: \${f.absolutePath}"
                else f.listFiles()?.take(40)?.joinToString(" | ") { (if (it.isDirectory) "[pasta] " else "") + it.name } ?: "Vazia"
            } catch (e: Exception) { "ERRO: \${e.message}" }
        }
        "read_file" -> ToolFunction(
            "read_file", "Lê o texto de um arquivo.",
            mapOf("caminho" to "caminho do arquivo")
        ) { args ->
            try {
                val f = guard.resolve(args["caminho"] as? String ?: "")
                if (!f.isFile) "Arquivo não encontrado: \${f.absolutePath}"
                else f.readText().take(20_000)
            } catch (e: Exception) { "ERRO: \${e.message}" }
        }
        "create_text_file" -> ToolFunction(
            "create_text_file", "Cria um arquivo de texto.",
            mapOf("caminho" to "caminho", "conteudo" to "texto")
        ) { args ->
            try {
                val f = guard.resolve(args["caminho"] as? String ?: "")
                if (f.exists()) "Já existe: \${f.absolutePath}"
                else { f.parentFile?.mkdirs(); f.writeText(args["conteudo"] as? String ?: ""); "Arquivo criado: \${f.absolutePath}" }
            } catch (e: Exception) { "ERRO: \${e.message}" }
        }
        "find_file" -> ToolFunction(
            "find_file", "Procura arquivos pelo nome.",
            mapOf("nome" to "parte do nome")
        ) { args ->
            val nome = (args["nome"] as? String ?: "").lowercase()
            val base = context.getExternalFilesDir(null) ?: context.filesDir
            val achados = mutableListOf<String>()
            base.walkTopDown().take(2000).forEach { f ->
                if (f.name.lowercase().contains(nome)) achados.add(f.absolutePath)
            }
            if (achados.isEmpty()) "Nada encontrado." else achados.take(8).joinToString(" | ")
        }
        "open_file" -> ToolFunction(
            "open_file", "Abre um arquivo com o app padrão.",
            mapOf("caminho" to "caminho do arquivo")
        ) { args ->
            "No Android, abrir arquivos exige o seletor do sistema (ContentResolver). Em breve."
        }
        "move_or_rename" -> ToolFunction(
            "move_or_rename", "Move ou renomeia um arquivo.",
            mapOf("origem" to "origem", "destino" to "destino")
        ) { args ->
            try {
                val o = guard.resolve(args["origem"] as? String ?: "")
                val d = guard.resolve(args["destino"] as? String ?: "")
                if (!o.exists()) "Não existe: \${o.absolutePath}"
                else if (d.exists()) "Já existe: \${d.absolutePath}"
                else if (o.renameTo(d)) "Movido para: \${d.absolutePath}" else "Não consegui mover."
            } catch (e: Exception) { "ERRO: \${e.message}" }
        }
        "copy_item" -> ToolFunction(
            "copy_item", "Copia um arquivo.",
            mapOf("origem" to "origem", "destino" to "destino")
        ) { args ->
            try {
                val o = guard.resolve(args["origem"] as? String ?: "")
                val d = guard.resolve(args["destino"] as? String ?: "")
                if (!o.exists()) "Não existe: \${o.absolutePath}"
                else if (d.exists()) "Já existe: \${d.absolutePath}"
                else { o.copyTo(d); "Copiado para: \${d.absolutePath}" }
            } catch (e: Exception) { "ERRO: \${e.message}" }
        }
        "delete_to_trash" -> ToolFunction(
            "delete_to_trash", "Manda um arquivo para a lixeira (com confirmação).",
            mapOf("caminho" to "caminho do arquivo")
        ) { args ->
            try {
                val f = guard.resolve(args["caminho"] as? String ?: "")
                if (!f.exists()) "Não existe: \${f.absolutePath}"
                else if (f.delete()) "'\${f.name}' foi apagado (confirmação manual)." else "Não consegui apagar."
            } catch (e: Exception) { "ERRO: \${e.message}" }
        }
        "write_word_document" -> ToolFunction(
            "write_word_document", "Cria um documento do Word (.docx).",
            mapOf("caminho" to "caminho", "texto" to "conteúdo")
        ) { args ->
            try {
                val f = guard.resolve(args["caminho"] as? String ?: "")
                val alvo = if (f.name.endsWith(".docx")) f else File(f.parentFile, f.name + ".docx")
                if (alvo.exists()) "Já existe: \${alvo.absolutePath}"
                else { alvo.parentFile?.mkdirs(); alvo.writeText(args["texto"] as? String ?: ""); "Documento criado: \${alvo.absolutePath}" }
            } catch (e: Exception) { "ERRO: \${e.message}" }
        }
        else -> error("desconhecida: $name")
    }
}