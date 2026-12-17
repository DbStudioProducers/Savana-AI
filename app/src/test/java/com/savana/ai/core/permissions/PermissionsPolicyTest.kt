package com.savana.ai.core.permissions

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionsPolicyTest {
    @Test fun registeredToolWithoutExtraRequirementIsAllowed() {
        assertTrue(
            PermissionsRepository.isToolPermitted(
                "current_time",
                PermissionsRepository.Model()
            )
        )
    }

    @Test fun unknownToolIsDeniedByDefault() {
        assertFalse(
            PermissionsRepository.isToolPermitted(
                "unregistered_tool",
                PermissionsRepository.Model(
                    arquivos = PermissionsRepository.FileLevel.LER_GRAVAR_EXCLUIR,
                    apps = true,
                    internet = true,
                    email = true,
                    outrosDrives = true
                )
            )
        )
    }

    @Test fun internetToolStillRequiresExplicitGlobalPermission() {
        assertFalse(
            PermissionsRepository.isToolPermitted(
                "web_search",
                PermissionsRepository.Model()
            )
        )
        assertTrue(
            PermissionsRepository.isToolPermitted(
                "web_search",
                PermissionsRepository.Model(internet = true)
            )
        )
    }

    @Test fun fileToolRespectsMinimumAccessLevel() {
        assertFalse(
            PermissionsRepository.isToolPermitted(
                "create_text_file",
                PermissionsRepository.Model(arquivos = PermissionsRepository.FileLevel.LER)
            )
        )
        assertTrue(
            PermissionsRepository.isToolPermitted(
                "create_text_file",
                PermissionsRepository.Model(arquivos = PermissionsRepository.FileLevel.LER_GRAVAR)
            )
        )
    }
}
