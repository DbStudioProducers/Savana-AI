package com.savana.ai.skills

/**
 * In-memory lifecycle catalog for declarative Skills.
 * Installation and activation are metadata operations only; neither grants permissions.
 */
class SkillRegistry(
    private val appVersion: String,
    private val permissionGrants: SkillPermissionGrants? = null,
    private val registeredActionIds: () -> Set<String>
) {
    private val records = linkedMapOf<String, SkillRecord>()

    @Synchronized
    fun install(manifest: SkillManifest): SkillRecord {
        val validation = SkillManifestValidator.validate(manifest, appVersion, registeredActionIds())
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
        return current.copy(status = SkillStatus.ACTIVE, validationMessage = null).also { records[id] = it }
    }

    @Synchronized
    fun deactivate(id: String): SkillRecord? {
        val current = records[id] ?: return null
        if (current.status != SkillStatus.ACTIVE) return current
        return current.copy(status = SkillStatus.INSTALLED).also { records[id] = it }
    }

    @Synchronized
    fun uninstall(id: String): Boolean {
        val removed = records.remove(id) != null
        if (removed) permissionGrants?.revokeAll(id)
        return removed
    }

    @Synchronized fun get(id: String): SkillRecord? = records[id]
    @Synchronized fun list(): List<SkillRecord> = records.values.toList()
}
