package com.savana.ai.skills

import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

/**
 * Version 1 package: ZIP with exactly one root entry, manifest.json.
 * No extraction, executable payloads, or arbitrary assets are supported.
 */
class SkillPackageInstaller(private val registry: SkillRegistry) {
    data class Result(val installed: Boolean, val skillId: String? = null,
                      val record: SkillRecord? = null, val message: String)

    fun install(input: InputStream): Result {
        val packageBytes = try { readBounded(input, MAX_PACKAGE_BYTES) }
        catch (_: Exception) { return Result(false, message = "Pacote inválido ou maior que 1 MiB.") }

        val manifestBytes = try { readManifest(packageBytes) }
        catch (e: PackageRejected) { return Result(false, message = e.message ?: "Pacote rejeitado.") }
        catch (_: Exception) { return Result(false, message = "Não foi possível ler o pacote.") }

        val manifest = try { parseManifest(manifestBytes) }
        catch (e: Exception) { return Result(false, message = "manifest.json inválido ou fora do contrato: ${e.javaClass.simpleName}: ${e.message ?: "sem detalhes"}.") }

        if (registry.get(manifest.id) != null)
            return Result(false, manifest.id, message = "Já existe uma Skill instalada com esse identificador.")

        val record = registry.install(manifest)
        val ok = record.status == SkillStatus.INSTALLED
        return Result(ok, manifest.id, record,
            if (ok) "Manifesto instalado. A Skill permanece inativa até ativação explícita."
            else record.validationMessage ?: "A validação da Skill falhou.")
    }

    private fun readManifest(bytes: ByteArray): ByteArray {
        var manifest: ByteArray? = null
        var entries = 0
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entries++
                if (entries > 1) throw PackageRejected("O pacote contém entradas demais.")
                if (entry.isDirectory || entry.name != "manifest.json")
                    throw PackageRejected("Formato não permitido: somente manifest.json na raiz é aceito.")
                if (manifest != null) throw PackageRejected("Manifesto duplicado.")
                val data = readBounded(zip, MAX_MANIFEST_BYTES)
                if (entry.compressedSize > 0 && data.size.toLong() > entry.compressedSize * MAX_RATIO)
                    throw PackageRejected("Taxa de compressão excede o limite de segurança.")
                manifest = data
                zip.closeEntry()
            }
        }
        return manifest ?: throw PackageRejected("manifest.json não encontrado.")
    }

    private fun parseManifest(bytes: ByteArray): SkillManifest {
        val json = JSONObject(bytes.toString(Charsets.UTF_8))
        val allowed = setOf("id", "name", "version", "description", "minAppVersion",
            "maxAppVersion", "requestedPermissions", "actionIds")
        val keys = json.keys().asSequence().toSet()
        require(keys.all { it in allowed })
        require(setOf("id", "name", "version", "description", "minAppVersion").all(json::has))

        fun stringSet(key: String): Set<String> {
            val array = json.optJSONArray(key) ?: return emptySet()
            require(array.length() <= 64)
            return buildSet {
                for (i in 0 until array.length()) {
                    val value = array.get(i)
                    require(value is String && value.isNotBlank() && value.length <= 128)
                    require(add(value))
                }
            }
        }

        return SkillManifest(
            id = json.getString("id"), name = json.getString("name"),
            version = json.getString("version"), description = json.getString("description"),
            minAppVersion = json.getString("minAppVersion"),
            maxAppVersion = if (!json.has("maxAppVersion") || json.isNull("maxAppVersion")) null
                else json.getString("maxAppVersion"),
            requestedPermissions = stringSet("requestedPermissions"),
            actionIds = stringSet("actionIds")
        )
    }

    private fun readBounded(input: InputStream, limit: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(4096)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (out.size() + count > limit) throw PackageRejected("Limite de tamanho excedido.")
            out.write(buffer, 0, count)
        }
        return out.toByteArray()
    }

    private class PackageRejected(message: String) : Exception(message)
    private companion object {
        const val MAX_PACKAGE_BYTES = 1_048_576
        const val MAX_MANIFEST_BYTES = 32_768
        const val MAX_RATIO = 100
    }
}
