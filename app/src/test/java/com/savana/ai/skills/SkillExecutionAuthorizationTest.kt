package com.savana.ai.skills

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SkillExecutionAuthorizationTest {
    private class MemoryGrants : SkillPermissionGrants {
        private val values = mutableSetOf<Pair<String, String>>()
        override fun grant(skillId: String, permission: String, userConfirmed: Boolean): Boolean {
            if (!userConfirmed || permission !in SkillManifestValidator.knownPermissions) return false
            values += skillId to permission
            return true
        }
        override fun revoke(skillId: String, permission: String) { values -= skillId to permission }
        override fun revokeAll(skillId: String) { values.removeAll { it.first == skillId } }
        override fun hasGrant(skillId: String, permission: String) = skillId to permission in values
    }

    private fun setup(): Triple<SkillRegistry, MemoryGrants, SkillExecutionAuthorizer> {
        val grants = MemoryGrants()
        val registry = SkillRegistry("1.0.0", grants) { setOf("web_search", "current_time") }
        registry.install(SkillManifest(
            id = "example.search", name = "Search", version = "1.0.0",
            description = "Test", minAppVersion = "1.0.0",
            requestedPermissions = setOf("network.access"),
            actionIds = setOf("web_search", "current_time")
        ))
        return Triple(registry, grants, SkillExecutionAuthorizer(registry, grants))
    }

    @Test fun activationDoesNotGrantPermission() {
        val (registry, _, auth) = setup()
        registry.activate("example.search")
        assertFalse(auth.isAuthorized("example.search", "web_search"))
    }

    @Test fun explicitGrantAllowsOnlyDeclaredActionAndPermission() {
        val (registry, grants, auth) = setup()
        registry.activate("example.search")
        assertTrue(grants.grant("example.search", "network.access", true))
        assertTrue(auth.isAuthorized("example.search", "web_search"))
        assertFalse(auth.isAuthorized("example.search", "unknown_action"))
    }

    @Test fun missingUserConfirmationCannotGrant() {
        val (_, grants, _) = setup()
        assertFalse(grants.grant("example.search", "network.access", false))
        assertFalse(grants.hasGrant("example.search", "network.access"))
    }

    @Test fun revokeImmediatelyBlocksExecution() {
        val (registry, grants, auth) = setup()
        registry.activate("example.search")
        grants.grant("example.search", "network.access", true)
        assertTrue(auth.isAuthorized("example.search", "web_search"))
        grants.revoke("example.search", "network.access")
        assertFalse(auth.isAuthorized("example.search", "web_search"))
    }

    @Test fun deactivationAndUninstallBlockExecution() {
        val (registry, grants, auth) = setup()
        registry.activate("example.search")
        grants.grant("example.search", "network.access", true)
        assertTrue(auth.isAuthorized("example.search", "web_search"))
        registry.deactivate("example.search")
        assertFalse(auth.isAuthorized("example.search", "web_search"))
        registry.activate("example.search")
        registry.uninstall("example.search")
        assertFalse(auth.isAuthorized("example.search", "web_search"))
        assertFalse(grants.hasGrant("example.search", "network.access"))
    }

    @Test fun requestedPermissionMustCoverAction() {
        val grants = MemoryGrants()
        val registry = SkillRegistry("1.0.0") { setOf("web_search") }
        registry.install(SkillManifest(
            id = "example.bad", name = "Bad", version = "1.0.0",
            description = "Test", minAppVersion = "1.0.0",
            requestedPermissions = emptySet(), actionIds = setOf("web_search")
        ))
        registry.activate("example.bad")
        grants.grant("example.bad", "network.access", true)
        assertFalse(SkillExecutionAuthorizer(registry, grants).isAuthorized("example.bad", "web_search"))
    }
}
