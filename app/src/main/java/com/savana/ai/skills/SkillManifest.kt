package com.savana.ai.skills

/**
 * Declarative Skill metadata. A manifest describes capabilities; it never contains
 * executable code or grants permissions by itself.
 */
data class SkillManifest(
    val id: String,
    val name: String,
    val version: String,
    val description: String,
    val minAppVersion: String,
    val maxAppVersion: String? = null,
    val requestedPermissions: Set<String> = emptySet(),
    val actionIds: Set<String> = emptySet()
)

enum class SkillStatus { AVAILABLE, INSTALLED, ACTIVE, INCOMPATIBLE, BLOCKED, ERROR }

data class SkillRecord(
    val manifest: SkillManifest,
    val status: SkillStatus,
    val validationMessage: String? = null
)

data class SkillValidation(
    val valid: Boolean,
    val compatible: Boolean,
    val errors: List<String> = emptyList()
)

/** Strict validation for a known, declarative Skill contract. */
object SkillManifestValidator {
    private val idPattern = Regex("^[a-z][a-z0-9]*(?:[.-][a-z0-9]+)*$")
    private val versionPattern = Regex("^\\d+\\.\\d+\\.\\d+$")

    // Identificadores internos; não equivalem a permissões Android nem concedem acesso.
    val knownPermissions = setOf(
        "files.read", "files.write", "files.delete",
        "apps.read", "apps.launch", "network.access",
        "email.prepare", "microphone.capture", "notifications.post", "remote.execute"
    )

    fun validate(manifest: SkillManifest, appVersion: String, registeredActionIds: Set<String>): SkillValidation {
        val errors = mutableListOf<String>()
        if (!idPattern.matches(manifest.id)) errors += "Identificador da Skill inválido."
        if (manifest.name.isBlank() || manifest.name.length > 80) errors += "Nome inválido."
        if (manifest.description.length > 500) errors += "Descrição muito longa."
        if (!versionPattern.matches(manifest.version)) errors += "Versão da Skill inválida."
        if (!versionPattern.matches(manifest.minAppVersion)) errors += "Versão mínima do Savana inválida."
        if (manifest.maxAppVersion != null && !versionPattern.matches(manifest.maxAppVersion)) errors += "Versão máxima do Savana inválida."
        if (manifest.requestedPermissions.any { it !in knownPermissions }) errors += "A Skill solicita uma permissão desconhecida."
        if (manifest.actionIds.isEmpty()) errors += "A Skill precisa declarar ao menos uma ação."
        if (manifest.actionIds.any { it !in registeredActionIds }) errors += "A Skill referencia uma ação não registrada pelo Savana."
        if (manifest.actionIds.any { !SkillActionPermissions.isKnownAction(it) }) errors += "A Skill referencia uma ação sem política de permissão definida."
        if (manifest.actionIds.any { action ->
                SkillActionPermissions.requiredPermission(action)?.let { it !in manifest.requestedPermissions } == true
            }) errors += "A Skill não declarou todas as permissões exigidas pelas ações solicitadas."

        val app = SemanticVersion.parse(appVersion)
        val min = SemanticVersion.parse(manifest.minAppVersion)
        val max = manifest.maxAppVersion?.let(SemanticVersion::parse)
        val compatible = app != null && min != null && app >= min &&
            (manifest.maxAppVersion == null || (max != null && app <= max))
        if (!compatible) errors += "A Skill não é compatível com esta versão do Savana AI."
        return SkillValidation(errors.isEmpty(), compatible, errors)
    }
}

internal data class SemanticVersion(val major: Int, val minor: Int, val patch: Int) : Comparable<SemanticVersion> {
    override fun compareTo(other: SemanticVersion): Int =
        compareValuesBy(this, other, SemanticVersion::major, SemanticVersion::minor, SemanticVersion::patch)

    companion object {
        fun parse(value: String): SemanticVersion? {
            if (!Regex("^\\d+\\.\\d+\\.\\d+$").matches(value)) return null
            val parts = value.split('.').map { it.toIntOrNull() ?: return null }
            return SemanticVersion(parts[0], parts[1], parts[2])
        }
    }
}
