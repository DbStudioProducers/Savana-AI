package com.savana.ai.skills

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SkillCatalogPersistenceTest {
    private class MemoryCatalog : SkillCatalogStore {
        private val entries = linkedMapOf<String, SkillManifest>()
        override fun loadAll() = entries.values.toList()
        override fun save(manifest: SkillManifest): Boolean {
            entries[manifest.id] = manifest
            return true
        }
        override fun remove(skillId: String): Boolean {
            entries.remove(skillId)
            return true
        }
    }

    private val manifest = SkillManifest(
        id = "example.notes",
        name = "Notes",
        version = "1.2.0",
        description = "Local notes helper",
        minAppVersion = "1.0.0",
        requestedPermissions = setOf("files.read"),
        actionIds = setOf("list_folder")
    )

    @Test fun installedManifestSurvivesRegistryRecreationButNotActiveState() {
        val store = MemoryCatalog()
        val actions = { setOf("list_folder") }
        val first = SkillRegistry("1.0.0", catalogStore = store, registeredActionIds = actions)
        assertEquals(SkillStatus.INSTALLED, first.install(manifest).status)
        assertEquals(SkillStatus.ACTIVE, first.activate(manifest.id)?.status)

        val recreated = SkillRegistry("1.0.0", catalogStore = store, registeredActionIds = actions)
        assertEquals(SkillStatus.INSTALLED, recreated.get(manifest.id)?.status)
        assertFalse(recreated.get(manifest.id)?.status == SkillStatus.ACTIVE)
    }

    @Test fun uninstallRemovesPersistedManifest() {
        val store = MemoryCatalog()
        val registry = SkillRegistry("1.0.0", catalogStore = store) { setOf("list_folder") }
        registry.install(manifest)
        assertTrue(registry.uninstall(manifest.id))
        val recreated = SkillRegistry("1.0.0", catalogStore = store) { setOf("list_folder") }
        assertEquals(null, recreated.get(manifest.id))
    }

    @Test fun incompatibleOrInvalidPersistedManifestIsNotRestored() {
        val store = MemoryCatalog()
        store.save(manifest.copy(minAppVersion = "9.0.0"))
        val registry = SkillRegistry("1.0.0", catalogStore = store) { setOf("list_folder") }
        assertEquals(null, registry.get(manifest.id))
    }
}
