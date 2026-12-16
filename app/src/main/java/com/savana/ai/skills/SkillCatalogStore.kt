package com.savana.ai.skills

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Store boundary keeps the registry testable without Android storage. */
interface SkillCatalogStore {
    fun loadAll(): List<SkillManifest>
    fun save(manifest: SkillManifest): Boolean
    fun remove(skillId: String): Boolean
}

/**
 * Private app storage for declarative manifests.
 * Runtime state is intentionally not persisted: after process restart every Skill
 * returns as INSTALLED and must be explicitly activated again.
 */
class SharedPreferencesSkillCatalogStore(context: Context) : SkillCatalogStore {
    private val prefs = context.getSharedPreferences("savana_skill_catalog", Context.MODE_PRIVATE)

    override fun loadAll(): List<SkillManifest> {
        val raw = prefs.getString(KEY_MANIFESTS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val manifest = item.toManifestOrNull() ?: continue
                    add(manifest)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    override fun save(manifest: SkillManifest): Boolean {
        val current = loadAll().filterNot { it.id == manifest.id }.toMutableList()
        current += manifest
        return writeAll(current)
    }

    override fun remove(skillId: String): Boolean =
        writeAll(loadAll().filterNot { it.id == skillId })

    private fun writeAll(manifests: List<SkillManifest>): Boolean {
        val array = JSONArray()
        manifests.forEach { manifest ->
            array.put(JSONObject().apply {
                put("id", manifest.id)
                put("name", manifest.name)
                put("version", manifest.version)
                put("description", manifest.description)
                put("minAppVersion", manifest.minAppVersion)
                put("maxAppVersion", manifest.maxAppVersion ?: JSONObject.NULL)
                put("requestedPermissions", JSONArray(manifest.requestedPermissions.sorted()))
                put("actionIds", JSONArray(manifest.actionIds.sorted()))
            })
        }
        return prefs.edit().putString(KEY_MANIFESTS, array.toString()).commit()
    }

    private fun JSONObject.toManifestOrNull(): SkillManifest? = try {
        SkillManifest(
            id = getString("id"),
            name = getString("name"),
            version = getString("version"),
            description = getString("description"),
            minAppVersion = getString("minAppVersion"),
            maxAppVersion = if (isNull("maxAppVersion")) null else getString("maxAppVersion"),
            requestedPermissions = getStringSet("requestedPermissions"),
            actionIds = getStringSet("actionIds")
        )
    } catch (_: Exception) {
        null
    }

    private fun JSONObject.getStringSet(name: String): Set<String> {
        val array = optJSONArray(name) ?: return emptySet()
        return buildSet {
            for (index in 0 until array.length()) {
                val value = array.optString(index, "")
                if (value.isNotBlank()) add(value)
            }
        }
    }

    private companion object {
        const val KEY_MANIFESTS = "manifests_json"
    }
}
