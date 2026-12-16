package com.savana.ai.skills

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.ByteArrayInputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class SkillPackageInstallerTest {
    private fun registry() = SkillRegistry("1.0.0", registeredActionIds = { setOf("list_folder") })
    private fun zip(path: String, body: String): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry(path)); zip.write(body.toByteArray()); zip.closeEntry()
        }
        return out.toByteArray()
    }
    private val manifest = """{"id":"sample.notes","name":"Notes","version":"1.0.0","description":"Test skill","minAppVersion":"1.0.0","requestedPermissions":["files.read"],"actionIds":["list_folder"]}"""

    @Test fun validPackageInstallsInactive() {
        val registry = registry()
        val result = SkillPackageInstaller(registry).install(ByteArrayInputStream(zip("manifest.json", manifest)))
        println("SKILL_INSTALL_DIAGNOSTIC: ${result.message}; record=${result.record}; validation=${SkillManifestValidator.validate(SkillManifest(\"sample.notes\", \"Notes\", \"1.0.0\", \"Test skill\", \"1.0.0\", requestedPermissions=setOf(\"files.read\"), actionIds=setOf(\"list_folder\")), \"1.0.0\", setOf(\"list_folder\"))}")
        assertTrue("Install result: ${result.message}; record=${result.record}", result.installed)
        assertEquals(SkillStatus.INSTALLED, registry.get("sample.notes")?.status)
    }

    @Test fun rejectsTraversalAndUnexpectedEntries() {
        val installer = SkillPackageInstaller(registry())
        assertFalse(installer.install(ByteArrayInputStream(zip("../manifest.json", manifest))).installed)
        assertFalse(installer.install(ByteArrayInputStream(zip("payload.sh", manifest))).installed)
    }

    @Test fun rejectsUnknownFieldsAndUnregisteredActions() {
        val installer = SkillPackageInstaller(registry())
        val extra = manifest.dropLast(1) + ""","script":"run"}"""
        assertFalse(installer.install(ByteArrayInputStream(zip("manifest.json", extra))).installed)
        val action = manifest.replace("list_folder", "launch_shell")
        assertFalse(installer.install(ByteArrayInputStream(zip("manifest.json", action))).installed)
    }

    @Test fun rejectsDuplicateIdAndOversizedPackage() {
        val registry = registry()
        val installer = SkillPackageInstaller(registry)
        val bytes = zip("manifest.json", manifest)
        val first = installer.install(ByteArrayInputStream(bytes))
        println("SKILL_DUPLICATE_DIAGNOSTIC: ${first.message}; record=${first.record}")
        assertTrue("First install result: ${first.message}; record=${first.record}", first.installed)
        assertFalse(installer.install(ByteArrayInputStream(bytes)).installed)
        assertFalse(installer.install(ByteArrayInputStream(ByteArray(1_048_577))).installed)
    }
}
