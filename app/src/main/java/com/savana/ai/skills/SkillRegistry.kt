package com.savana.ai.skills

/**
 * In-memory lifecycle catalog for declarative Skills.
 *
 * Installation and activation are metadata operations only. This class never executes
 * Skill code and does not grant requested permissions.
 */
class SkillRegistry(
    private val appVersion: String,
    private val registeredActionIds: () -> Set<String>
) {
    private val records = linkedMapOf<String, SkillRecord>()

    @Synchronized
    fun install(manifest: SkillManifest): SkillRecord {
        val validation = SkillManifestValidator.validate(
            manifest = manifest,
            appVersion = appVersion,
            registeredActionIds = registeredActionIds()
        )
        val record = when {
            !validation.valid && !validation.compatible ->
                SkillRecord(manifest, SkillStatus.INCOMPATIBLE, validation.errors.joinToString(" "))
            !validation.valid ->
                SkillRecord(manifest, SkillStatus.ERROR, validation.errors.joinToString(" "))
            else -> SkillRecord(manifest, SkillStatus.INSTALLED)
        }
        records[manifest.id] = record
        return record
    }

    @Synchronized
    fun activate(id: String): SkillRecord? {
        val current = records[id] ?: return null
        if (current.status != SkillStatus.INSTALLED) return current
        val updated = current.copy(status = SkillStatus.ACTIVE, validationMessage = null)
        records[id] = updated
        return updated
    }

    @Synchronized
    fun deactivate(id: String): SkillRecord? {
        val current = records[id] ?: return null
        if (current.status != SkillStatus.ACTIVE) return current
        val updated = current.copy(status = SkillStatus.INSTALLED)
        records[id] = updated
        return updated
    }

    @Synchronized
    fun uninstall(id: String): Boolean = records.remove(id) != null

    @Synchronized
    fun get(id: String): SkillRecord? = records[id]

    @Synchronized
    fun list(): List<SkillRecord> = records.values.toList()
}
