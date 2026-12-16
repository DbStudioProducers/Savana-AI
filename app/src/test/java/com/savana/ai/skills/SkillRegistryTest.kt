package com.savana.ai.skills

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SkillRegistryTest {
    private val actions = setOf("current_time", "web_search")

    private fun manifest(
        permissions: Set<String> = setOf("network.access"),
        actionIds: Set<String> = setOf("current_time")
    ) = SkillManifest(
        id = "example.weather",
        name = "Weather helper",
        version = "1.0.0",
        description = "Example declarative Skill",
        minAppVersion = "1.0.0",
        requestedPermissions = permissions,
        actionIds = actionIds
    )

    @Test fun validManifestCanBeInstalledAndToggled() {
        val registry = SkillRegistry("1.0.0") { actions }
        assertEquals(SkillStatus.INSTALLED, registry.install(manifest()).status)
        assertEquals(SkillStatus.ACTIVE, registry.activate("example.weather")?.status)
        assertEquals(SkillStatus.INSTALLED, registry.deactivate("example.weather")?.status)
        assertTrue(registry.uninstall("example.weather"))
        assertNull(registry.get("example.weather"))
    }

    @Test fun unknownActionIsRejected() {
        val result = SkillManifestValidator.validate(
            manifest(actionIds = setOf("execute_shell")),
            "1.0.0",
            actions
        )
        assertFalse(result.valid)
        assertTrue(result.errors.any { it.contains("ação não registrada") })
    }

    @Test fun unknownPermissionIsRejected() {
        val result = SkillManifestValidator.validate(
            manifest(permissions = setOf("root.access")),
            "1.0.0",
            actions
        )
        assertFalse(result.valid)
        assertTrue(result.errors.any { it.contains("permissão desconhecida") })
    }

    @Test fun incompatibleVersionCannotBeActivated() {
        val registry = SkillRegistry("1.0.0") { actions }
        val record = registry.install(manifest().copy(minAppVersion = "2.0.0"))
        assertEquals(SkillStatus.INCOMPATIBLE, record.status)
        assertEquals(SkillStatus.INCOMPATIBLE, registry.activate("example.weather")?.status)
    }

    @Test fun invalidSemanticVersionIsRejected() {
        val result = SkillManifestValidator.validate(
            manifest().copy(version = "latest"),
            "1.0.0",
            actions
        )
        assertFalse(result.valid)
        assertNotNull(result.errors.firstOrNull { it.contains("Versão da Skill") })
    }
}
