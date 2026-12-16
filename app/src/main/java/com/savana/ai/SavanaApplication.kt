package com.savana.ai

import android.app.Application
import com.savana.ai.core.permissions.PermissionsRepository
import com.savana.ai.skills.SharedPreferencesSkillCatalogStore
import com.savana.ai.skills.SkillPermissionStore
import com.savana.ai.skills.SkillRegistry

/**
 * Composition root for app-scoped services.
 *
 * Skill metadata is restored on process start, but activation is never restored.
 * This class does not request Android permissions or execute Skill actions.
 */
class SavanaApplication : Application() {

    lateinit var skillPermissionStore: SkillPermissionStore
        private set

    lateinit var skillRegistry: SkillRegistry
        private set

    override fun onCreate() {
        super.onCreate()

        skillPermissionStore = SkillPermissionStore(applicationContext)

        val appVersion = packageManager
            .getPackageInfo(packageName, 0)
            .versionName
            ?.takeIf { it.isNotBlank() }
            ?: FALLBACK_APP_VERSION

        skillRegistry = SkillRegistry(
            appVersion = appVersion,
            permissionGrants = skillPermissionStore,
            catalogStore = SharedPreferencesSkillCatalogStore(applicationContext),
            registeredActionIds = { PermissionsRepository.EXIGENCIAS.keys }
        )
    }

    private companion object {
        const val FALLBACK_APP_VERSION = "1.0.0"
    }
}
