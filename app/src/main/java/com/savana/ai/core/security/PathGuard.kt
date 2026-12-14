package com.savana.ai.core.security

import android.content.Context
import java.io.File
import java.text.Normalizer

/** Regras de segurança compartilhadas pelas ferramentas. */
class PathGuard(
    private val context: Context,
    private val outrosDrives: () -> Boolean = { false }
) {

    private val home: File = context.filesDir
    private val external: File? = context.getExternalFilesDir(null)
    private val protected: List<File> = buildList {
        add(File("/system")); add(File("/vendor")); add(File("/data"))
        add(File("/data/data/\${context.packageName}"))
        add(home); add(context.cacheDir)
        external?.let { add(it) }
    }

    fun resolve(text: String, base: File? = null): File {
        val raw = text.trim().trim('"').trim()
        if (isNetworkOrDevice(raw)) throw CaminhoRecusado(MSG_REDE)
        val norm = normalize(raw).replace('\\', '/')
        for ((alias, folder) in userFolders()) {
            if (norm == alias || norm.startsWith("$alias/")) {
                val rest = raw.substring(alias.length).trimStart('\\', '/')
                val path = if (rest.isEmpty()) folder else File(folder, rest)
                checkSyntax(path); return checkDisk(path)
            }
        }
        var path = File(raw)
        if (base != null && !path.isAbsolute) path = File(base, raw)
        checkSyntax(path); return checkDisk(path)
    }

    fun isProtected(file: File): Boolean {
        if (isNetworkOrDevice(file.path)) return true
        val resolved = safeResolve(file)
        if (resolved == File(resolved.root ?: "/")) return true
        return protected.any { base ->
            val b = safeResolve(base)
            resolved == b || resolved.path.startsWith(b.path + File.separator)
        }
    }

    fun userFolders(): Map<String, File> = mapOf(
        "documentos" to (context.getExternalFilesDir(null) ?: home),
        "downloads" to (context.getExternalFilesDir(null) ?: home),
        "imagens" to (context.getExternalFilesDir(null) ?: home),
        "musicas" to (context.getExternalFilesDir(null) ?: home),
        "videos" to (context.getExternalFilesDir(null) ?: home)
    )

    private fun checkDisk(file: File): File {
        if (!outrosDrives() && !isPersonal(file)) throw CaminhoRecusado(MSG_OUTROS_DRIVES)
        return file
    }

    private fun isPersonal(file: File): Boolean {
        val resolved = safeResolve(file)
        return listOfNotNull(home, external).any { resolved.path.startsWith(safeResolve(it).path) }
    }

    private fun safeResolve(file: File): File =
        try { file.canonicalFile } catch (_: Exception) { file.absoluteFile }

    private fun checkSyntax(file: File) {
        val parts = file.path.split(File.separatorChar)
        for (part in parts) {
            if (part in listOf(".", "..")) continue
            if (part != part.trimEnd(' ', '.')) throw CaminhoRecusado(MSG_NOME)
            if (part.any { it.code < 32 } || part.any { it in "<>\"|?*" }) throw CaminhoRecusado(MSG_NOME)
        }
    }

    private fun isNetworkOrDevice(text: String): Boolean {
        val t = text.trim()
        return t.startsWith("\\\\") || t.startsWith("//") || t.startsWith("\\/") || t.startsWith("/\\")
    }

    companion object {
        const val MSG_REDE = "Senhor, nao mexo em pastas de rede nem em caminhos especiais."
        const val MSG_NOME = "Senhor, esse nome de arquivo nao e seguro."
        const val MSG_OUTROS_DRIVES = "Acesso a outros discos está desligado nas permissões."

        fun normalize(text: String): String {
            val decomposed = Normalizer.normalize(text.lowercase().trim(), Normalizer.Form.NFD)
            return decomposed.filter { it.code !in 0x0300..0x036F }
        }
    }
}

class CaminhoRecusado(message: String) : Exception(message)