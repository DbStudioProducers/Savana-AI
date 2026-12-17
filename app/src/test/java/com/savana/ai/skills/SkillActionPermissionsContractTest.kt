package com.savana.ai.skills

import com.savana.ai.core.permissions.PermissionsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Keeps the Skill permission contract aligned with the closed Android tool policy.
 * A mismatch here could either block a legitimate Skill or leave an action without
 * the per-Skill authorization layer.
 */
class SkillActionPermissionsContractTest {

    @Test
    fun everyAndroidToolHasAnExplicitSkillPermissionPolicy() {
        val androidTools = PermissionsRepository.EXIGENCIAS.keys
        val skillTools = androidTools.filter { SkillActionPermissions.isKnownAction(it) }.toSet()
        assertEquals(
            "Toda ferramenta disponível deve possuir política de autorização por Skill.",
            androidTools,
            skillTools
        )
    }

    @Test
    fun everyPermissionedSkillActionMatchesTheGlobalToolPermissionCategory() {
        val expected = mapOf(
            "list_open_apps" to PermissionsRepository.CHAVE_APPS,
            "open_app" to PermissionsRepository.CHAVE_APPS,
            "close_app" to PermissionsRepository.CHAVE_APPS,
            "open_website" to PermissionsRepository.CHAVE_INTERNET,
            "web_search" to PermissionsRepository.CHAVE_INTERNET,
            "draft_email" to PermissionsRepository.CHAVE_EMAIL,
            "list_folder" to PermissionsRepository.CHAVE_ARQUIVOS,
            "find_file" to PermissionsRepository.CHAVE_ARQUIVOS,
            "open_file" to PermissionsRepository.CHAVE_ARQUIVOS,
            "read_file" to PermissionsRepository.CHAVE_ARQUIVOS,
            "create_folder" to PermissionsRepository.CHAVE_ARQUIVOS,
            "move_or_rename" to PermissionsRepository.CHAVE_ARQUIVOS,
            "copy_item" to PermissionsRepository.CHAVE_ARQUIVOS,
            "create_text_file" to PermissionsRepository.CHAVE_ARQUIVOS,
            "write_word_document" to PermissionsRepository.CHAVE_ARQUIVOS,
            "delete_to_trash" to PermissionsRepository.CHAVE_ARQUIVOS
        )

        expected.forEach { (action, permissionCategory) ->
            assertNotNull("Ação sem permissão mínima: $action",
                SkillActionPermissions.requiredPermission(action))
            val globalRequirement = PermissionsRepository.EXIGENCIAS[action]
            assertNotNull("Ação sem política global: $action", globalRequirement)
            assertEquals("Políticas divergentes para $action",
                permissionCategory, globalRequirement!!.first)
        }
    }

    @Test
    fun onlyCurrentTimeIsPermissionless() {
        assertTrue(SkillActionPermissions.isKnownAction("current_time"))
        assertEquals(null, SkillActionPermissions.requiredPermission("current_time"))
        assertFalse(SkillActionPermissions.isKnownAction("execute_shell"))
        assertFalse(SkillActionPermissions.isKnownAction("unknown_action"))
    }

    @Test
    fun manifestCannotOmitActionPermission() {
        val result = SkillManifestValidator.validate(
            SkillManifest(
                id = "contract.test",
                name = "Contract test",
                version = "1.0.0",
                description = "Contract test",
                minAppVersion = "1.0.0",
                requestedPermissions = emptySet(),
                actionIds = setOf("web_search")
            ),
            appVersion = "1.0.0",
            registeredActionIds = PermissionsRepository.EXIGENCIAS.keys
        )
        assertFalse(result.valid)
        assertTrue(result.errors.any { it.contains("não declarou todas as permissões") })
    }
}
