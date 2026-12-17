package com.savana.ai.skills

/**
 * Catalog lifecycle for declarative Skills. Installation and activation are metadata
 * operations only; neither grants permissions nor executes code.
 */
class SkillRegistry(
    private val appVersion: String,
    private val permissionGrants: SkillPermissionGrants? = null,
    private val catalogStore: SkillCatalogStore? = null,
    private val registeredActionIds: () -> Set<String>
) {
    private val records = linkedMapOf<String, SkillRecord>()

    init {
        // Fail closed on restart: persisted Skills are restored as INSTALLED, never ACTIVE.
        catalogStore?.loadAll()?.forEach { manifest ->
            val validation = SkillManifestValidator.validate(manifest, appVersion, registeredActionIds())
            if (validation.valid) records[manifest.id] = SkillRecord(manifest, SkillStatus.INSTALLED)
        }
    }

    @Synchronized
    fun install(manifest: SkillManifest): SkillRecord {
        val validation = SkillManifestValidator.validate(manifest, appVersion, registeredActionIds())
        val record = when {
            !validation.valid && !validation.compatible ->
                SkillRecord(manifest, SkillStatus.INCOMPATIBLE, validation.errors.joinToString(" "))
            !validation.valid ->
                SkillRecord(manifest, SkillStatus.ERROR, validation.errors.joinToString(" "))
            else -> {
                val saved = catalogStore?.save(manifest) ?: true
                if (saved) SkillRecord(manifest, SkillStatus.INSTALLED)
                else SkillRecord(manifest, SkillStatus.ERROR, "Não foi possível salvar a Skill no armazenamento local.")
            }
        }
        records[manifest.id] = record
        return record
    }

    /**
     * Atomic duplicate-safe installation for package import.
     * The existence check and write share the registry monitor, preventing two
     * concurrent imports from replacing one another after a check-then-install race.
     * Returns null when the identifier is already present.
     */
    @Synchronized
    fun installIfAbsent(manifest: SkillManifest): SkillRecord? {
        if (records.containsKey(manifest.id)) return null
        return install(manifest)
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
        if (removed) {
            catalogStore?.remove(id)
            permissionGrants?.revokeAll(id)
        }
        return removed
    }

    @Synchronized fun get(id: String): SkillRecord? = records[id]
    @Synchronized fun list(): List<SkillRecord> = records.values.toList()
}
