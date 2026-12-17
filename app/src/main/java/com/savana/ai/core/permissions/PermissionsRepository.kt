package com.savana.ai.core.permissions

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject

/**
 * Permissões das ferramentas: o que a pessoa liberou na engrenagem.
 * Padrão: TUDO DESLIGADO.
 */
class PermissionsRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("savana_permissoes", Context.MODE_PRIVATE)

    enum class FileLevel(val id: String, val rank: Int) {
        NENHUM("nenhum", 0),
        LER("ler", 1),
        LER_GRAVAR("ler_gravar", 2),
        LER_GRAVAR_EXCLUIR("ler_gravar_excluir", 3);

        companion object {
            fun fromId(id: String?): FileLevel =
                entries.firstOrNull { it.id == id } ?: NENHUM
        }
    }

    data class Model(
        val arquivos: FileLevel = FileLevel.NENHUM,
        val apps: Boolean = false,
        val internet: Boolean = false,
        val email: Boolean = false,
        val outrosDrives: Boolean = false
    )

    fun load(): Model {
        val nivel = FileLevel.fromId(prefs.getString(KEY_ARQUIVOS, null))
        return Model(
            arquivos = nivel,
            apps = prefs.getBoolean(KEY_APPS, false),
            internet = prefs.getBoolean(KEY_INTERNET, false),
            email = prefs.getBoolean(KEY_EMAIL, false),
            outrosDrives = prefs.getBoolean(KEY_OUTROS_DRIVES, false)
        )
    }

    fun save(model: Model) {
        prefs.edit()
            .putString(KEY_ARQUIVOS, model.arquivos.id)
            .putBoolean(KEY_APPS, model.apps)
            .putBoolean(KEY_INTERNET, model.internet)
            .putBoolean(KEY_EMAIL, model.email)
            .putBoolean(KEY_OUTROS_DRIVES, model.outrosDrives)
            .apply()
    }

    fun validate(json: JSONObject?): Model? {
        if (json == null) return null
        val keys = json.keys().asSequence().toSet()
        if (keys != setOf(KEY_ARQUIVOS, KEY_APPS, KEY_INTERNET, KEY_EMAIL, KEY_OUTROS_DRIVES)) return null
        val nivel = FileLevel.fromId(json.optString(KEY_ARQUIVOS))
        if (nivel == FileLevel.NENHUM && json.optString(KEY_ARQUIVOS) != "nenhum") return null
        return Model(
            arquivos = nivel,
            apps = json.optBoolean(KEY_APPS),
            internet = json.optBoolean(KEY_INTERNET),
            email = json.optBoolean(KEY_EMAIL),
            outrosDrives = json.optBoolean(KEY_OUTROS_DRIVES)
        )
    }

    fun isPermitted(tool: String, model: Model = load()): Boolean =
        isToolPermitted(tool, model)

    fun blockMessage(tool: String): String {
        val nome = NOMES_AMIGAVEIS[tool] ?: "ação desconhecida"
        return "Essa ação está desligada nas permissões ($nome). Para liberar, abra a engrenagem e vá em Permissões."
    }

    companion object {
        const val KEY_ARQUIVOS = "arquivos"
        const val KEY_APPS = "apps"
        const val KEY_INTERNET = "internet"
        const val KEY_EMAIL = "email"
        const val KEY_OUTROS_DRIVES = "outros_drives"

        const val CHAVE_ARQUIVOS = "arquivos"
        const val CHAVE_APPS = "apps"
        const val CHAVE_INTERNET = "internet"
        const val CHAVE_EMAIL = "email"
        const val CHAVE_OUTROS_DRIVES = "outros_drives"

        /**
         * Política pura para poder verificar as permissões sem depender de Android/SharedPreferences.
         * Uma ferramenta cadastrada com exigência null não precisa de permissão adicional;
         * ferramenta ausente do mapa continua bloqueada por padrão.
         */
        internal fun isToolPermitted(tool: String, model: Model): Boolean {
            if (!EXIGENCIAS.containsKey(tool)) return false
            val exigencia = EXIGENCIAS[tool] ?: return true
            val (chave, minimo) = exigencia
            return when (chave) {
                CHAVE_ARQUIVOS -> model.arquivos.rank >= FileLevel.fromId(minimo as String).rank
                CHAVE_APPS -> model.apps
                CHAVE_INTERNET -> model.internet
                CHAVE_EMAIL -> model.email
                CHAVE_OUTROS_DRIVES -> model.outrosDrives
                else -> false
            }
        }

        val EXIGENCIAS: Map<String, Pair<String, Any>?> = mapOf(
            "current_time" to null,
            "list_open_apps" to (CHAVE_APPS to true),
            "open_app" to (CHAVE_APPS to true),
            "close_app" to (CHAVE_APPS to true),
            "open_website" to (CHAVE_INTERNET to true),
            "web_search" to (CHAVE_INTERNET to true),
            "draft_email" to (CHAVE_EMAIL to true),
            "list_folder" to (CHAVE_ARQUIVOS to "ler"),
            "find_file" to (CHAVE_ARQUIVOS to "ler"),
            "open_file" to (CHAVE_ARQUIVOS to "ler"),
            "read_file" to (CHAVE_ARQUIVOS to "ler"),
            "create_folder" to (CHAVE_ARQUIVOS to "ler_gravar"),
            "move_or_rename" to (CHAVE_ARQUIVOS to "ler_gravar"),
            "copy_item" to (CHAVE_ARQUIVOS to "ler_gravar"),
            "create_text_file" to (CHAVE_ARQUIVOS to "ler_gravar"),
            "write_word_document" to (CHAVE_ARQUIVOS to "ler_gravar"),
            "delete_to_trash" to (CHAVE_ARQUIVOS to "ler_gravar_excluir")
        )

        val NOMES_AMIGAVEIS: Map<String, String> = mapOf(
            "list_open_apps" to "ver os programas abertos",
            "open_app" to "abrir programas",
            "close_app" to "fechar programas",
            "open_website" to "abrir sites",
            "web_search" to "pesquisar na internet",
            "draft_email" to "preparar e-mails",
            "list_folder" to "ver o que tem nas pastas",
            "find_file" to "procurar arquivos",
            "open_file" to "abrir arquivos",
            "read_file" to "ler arquivos",
            "create_folder" to "criar pastas",
            "move_or_rename" to "mover ou renomear arquivos",
            "copy_item" to "copiar arquivos",
            "create_text_file" to "criar arquivos de texto",
            "write_word_document" to "criar documentos do Word",
            "delete_to_trash" to "mandar arquivos para a Lixeira"
        )
    }
}