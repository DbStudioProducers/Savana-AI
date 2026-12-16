package com.savana.ai.skills

import android.content.Context

/** Persistência privada das autorizações concedidas individualmente a cada Skill. */
interface SkillPermissionGrants {
    fun grant(skillId: String, permission: String, userConfirmed: Boolean): Boolean
    fun revoke(skillId: String, permission: String)
    fun revokeAll(skillId: String)
    fun hasGrant(skillId: String, permission: String): Boolean
}

class SkillPermissionStore(context: Context) : SkillPermissionGrants {
    private val prefs = context.getSharedPreferences("savana_skill_permissions", Context.MODE_PRIVATE)

    override fun grant(skillId: String, permission: String, userConfirmed: Boolean): Boolean {
        if (!userConfirmed || !validSkillId(skillId) || permission !in SkillManifestValidator.knownPermissions) return false
        val key = key(skillId)
        val grants = prefs.getStringSet(key, emptySet()).orEmpty().toMutableSet()
        grants.add(permission)
        return prefs.edit().putStringSet(key, grants).commit()
    }

    override fun revoke(skillId: String, permission: String) {
        val grants = prefs.getStringSet(key(skillId), emptySet()).orEmpty().toMutableSet()
        grants.remove(permission)
        prefs.edit().putStringSet(key(skillId), grants).commit()
    }

    override fun revokeAll(skillId: String) {
        prefs.edit().remove(key(skillId)).commit()
    }

    override fun hasGrant(skillId: String, permission: String): Boolean =
        permission in prefs.getStringSet(key(skillId), emptySet()).orEmpty()

    private fun key(skillId: String) = "skill:$skillId"
    private fun validSkillId(value: String) = Regex("^[a-z][a-z0-9]*(?:[.-][a-z0-9]+)*$").matches(value)
}

/** Liga cada ação registrada à permissão interna mínima exigida da Skill. */
object SkillActionPermissions {
    private val requirements = mapOf(
        "list_open_apps" to "apps.read",
        "open_app" to "apps.launch",
        "close_app" to "apps.launch",
        "open_website" to "network.access",
        "web_search" to "network.access",
        "draft_email" to "email.prepare",
        "list_folder" to "files.read",
        "find_file" to "files.read",
        "open_file" to "files.read",
        "read_file" to "files.read",
        "create_folder" to "files.write",
        "move_or_rename" to "files.write",
        "copy_item" to "files.write",
        "create_text_file" to "files.write",
        "write_word_document" to "files.write",
        "delete_to_trash" to "files.delete"
    )

    private val permissionlessActions = setOf("current_time")

    fun requiredPermission(actionId: String): String? = requirements[actionId]
    fun isKnownAction(actionId: String): Boolean =
        actionId in requirements || actionId in permissionlessActions
}

/** A autorização é reavaliada em toda execução; ACTIVE, por si só, não concede acesso. */
class SkillExecutionAuthorizer(
    private val registry: SkillRegistry,
    private val grants: SkillPermissionGrants
) {
    fun isAuthorized(skillId: String, actionId: String): Boolean {
        val record = registry.get(skillId) ?: return false
        if (record.status != SkillStatus.ACTIVE) return false
        if (actionId !in record.manifest.actionIds) return false
        if (!SkillActionPermissions.isKnownAction(actionId)) return false
        val required = SkillActionPermissions.requiredPermission(actionId) ?: return true
        if (required !in record.manifest.requestedPermissions) return false
        return grants.hasGrant(skillId, required)
    }
}
