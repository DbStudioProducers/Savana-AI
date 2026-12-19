package com.savana.ai

import android.app.Application
import com.savana.ai.core.permissions.PermissionsRepository
import com.savana.ai.core.security.PathGuard
import com.savana.ai.core.storage.LocalConversationStore
import com.savana.ai.core.storage.ConversationStore
import com.savana.ai.core.tools.ToolExecutionGateway
import com.savana.ai.core.tools.ToolRegistry
import com.savana.ai.core.tools.android.AppTools
import com.savana.ai.core.tools.android.FileTools
import com.savana.ai.core.tools.android.OfficeTools
import com.savana.ai.core.tools.android.SystemTools
import com.savana.ai.core.tools.android.WebTools
import com.savana.ai.skills.SharedPreferencesSkillCatalogStore
import com.savana.ai.skills.SkillExecutionAuthorizer
import com.savana.ai.skills.SkillPermissionStore
import com.savana.ai.skills.SkillRegistry

/**
 * Composition root dos serviços compartilhados do aplicativo.
 *
 * Skills persistidas são restauradas como INSTALLED, nunca ACTIVE.
 * Nenhuma permissão Android é solicitada automaticamente na inicialização.
 */
class SavanaApplication : Application() {

    lateinit var skillPermissionStore: SkillPermissionStore
        private set

    lateinit var skillRegistry: SkillRegistry
        private set

    lateinit var permissionsRepository: PermissionsRepository
        private set

    lateinit var toolRegistry: ToolRegistry
        private set

    lateinit var toolExecutionGateway: ToolExecutionGateway
        private set

    lateinit var conversationStore: ConversationStore
        private set

    override fun onCreate() {
        super.onCreate()

        skillPermissionStore = SkillPermissionStore(applicationContext)
        permissionsRepository = PermissionsRepository(applicationContext)
        conversationStore = LocalConversationStore(applicationContext)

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

        val guard = PathGuard(applicationContext) {
            permissionsRepository.load().outrosDrives
        }
        val authorizer = SkillExecutionAuthorizer(skillRegistry, skillPermissionStore)
        toolRegistry = ToolRegistry(
            permissions = permissionsRepository,
            guard = guard,
            tools = listOf(
                AppTools(applicationContext),
                FileTools(applicationContext, guard),
                OfficeTools(applicationContext),
                SystemTools(),
                WebTools(applicationContext)
            ),
            skillAuthorizer = authorizer
        )
        toolExecutionGateway = ToolExecutionGateway(toolRegistry)
    }

    private companion object {
        const val FALLBACK_APP_VERSION = "1.0.0"
    }
}
