package com.savana.ai.skills

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class SkillPackageInstallerTest {
    private fun newRegistry() = SkillRegistry(
        appVersion = "1.0.0",
        registeredActionIds = { setOf("list_folder") }
    )

    private fun zip(path: String, body: String): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { output ->
            output.putNextEntry(ZipEntry(path))
            output.write(body.toByteArray(Charsets.UTF_8))
            output.closeEntry()
        }
        return out.toByteArray()
    }

    // Raw Kotlin strings do not interpret backslash escapes: keep JSON quotes unescaped.
    private val manifest = """{"id":"sample.notes","name":"Notes","version":"1.0.0","description":"Test skill","minAppVersion":"1.0.0","requestedPermissions":["files.read"],"actionIds":["list_folder"]}"""

    @Test
    fun validPackageInstallsInactive() {
        val registry = newRegistry()
        val result = SkillPackageInstaller(registry).install(
            ByteArrayInputStream(zip("manifest.json", manifest))
        )

        assertTrue("Install rejected: ${result.message}", result.installed)
        assertEquals(SkillStatus.INSTALLED, registry.get("sample.notes")?.status)
    }

    @Test
    fun rejectsTraversalAndUnexpectedEntries() {
        val installer = SkillPackageInstaller(newRegistry())
        assertFalse(installer.install(ByteArrayInputStream(zip("../manifest.json", manifest))).installed)
        assertFalse(installer.install(ByteArrayInputStream(zip("payload.sh", manifest))).installed)
    }

    @Test
    fun rejectsUnknownFieldsAndUnregisteredActions() {
        val installer = SkillPackageInstaller(newRegistry())
        val extra = manifest.dropLast(1) + ""","script":"run"}"""
        assertFalse(installer.install(ByteArrayInputStream(zip("manifest.json", extra))).installed)

        val action = manifest.replace("list_folder", "launch_shell")
        assertFalse(installer.install(ByteArrayInputStream(zip("manifest.json", action))).installed)
    }

    @Test
    fun rejectsDuplicateIdAndOversizedPackage() {
        val registry = newRegistry()
        val installer = SkillPackageInstaller(registry)
        val bytes = zip("manifest.json", manifest)

        val first = installer.install(ByteArrayInputStream(bytes))
        assertTrue("First install rejected: ${first.message}", first.installed)
        assertFalse(installer.install(ByteArrayInputStream(bytes)).installed)
        assertFalse(installer.install(ByteArrayInputStream(ByteArray(1_048_577))).installed)
    }

    @Test
    fun installIfAbsentDoesNotReplaceExistingSkill() {
        val registry = newRegistry()
        val original = SkillManifest(
            id = "sample.notes", name = "Original", version = "1.0.0",
            description = "Original manifest", minAppVersion = "1.0.0",
            requestedPermissions = setOf("files.read"), actionIds = setOf("list_folder")
        )
        val replacement = original.copy(name = "Replacement", description = "Must not overwrite")

        assertEquals(SkillStatus.INSTALLED, registry.installIfAbsent(original)?.status)
        assertNull(registry.installIfAbsent(replacement))
        assertEquals("Original", registry.get("sample.notes")?.manifest?.name)
    }
}
