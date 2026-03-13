package com.claudehistory.core.profiles

import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.decodeFromString
import com.claudehistory.core.model.Profile
import com.claudehistory.core.model.ProfilesConfig

val DEFAULT_PROFILE = Profile(
    id = "default",
    label = "Default",
    emoji = "\uD83E\uDD16",
    configDir = System.getProperty("user.home") + "/.claude",
    enabled = true
)

object ProfileManager {

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    fun loadProfiles(storageDir: Path): ProfilesConfig {
        val profilesFile = storageDir.resolve("profiles.json")
        if (!profilesFile.exists()) {
            return ProfilesConfig(listOf(DEFAULT_PROFILE))
        }
        return try {
            val text = profilesFile.readText()
            val parsed = json.decodeFromString<ProfilesConfig>(text)
            if (parsed.profiles.isEmpty()) {
                ProfilesConfig(listOf(DEFAULT_PROFILE))
            } else {
                parsed
            }
        } catch (e: Exception) {
            ProfilesConfig(listOf(DEFAULT_PROFILE))
        }
    }

    fun ensureProfilesExist(storageDir: Path): ProfilesConfig {
        val profilesFile = storageDir.resolve("profiles.json")
        return if (profilesFile.exists()) {
            try {
                val text = profilesFile.readText()
                val parsed = json.decodeFromString<ProfilesConfig>(text)
                if (parsed.profiles.isNotEmpty()) {
                    parsed
                } else {
                    val defaults = ProfilesConfig(listOf(DEFAULT_PROFILE))
                    saveProfiles(storageDir, defaults)
                    defaults
                }
            } catch (e: Exception) {
                val defaults = ProfilesConfig(listOf(DEFAULT_PROFILE))
                saveProfiles(storageDir, defaults)
                defaults
            }
        } else {
            val defaults = ProfilesConfig(listOf(DEFAULT_PROFILE))
            saveProfiles(storageDir, defaults)
            defaults
        }
    }

    fun saveProfiles(storageDir: Path, config: ProfilesConfig) {
        storageDir.createDirectories()
        val profilesFile = storageDir.resolve("profiles.json")
        profilesFile.writeText(json.encodeToString(config))
    }

    fun getConfigDirs(config: ProfilesConfig): List<Pair<Path, String>> {
        val home = System.getProperty("user.home")
        return config.profiles
            .filter { it.enabled }
            .map { profile ->
                val expanded = if (profile.configDir.startsWith("~")) {
                    home + profile.configDir.substring(1)
                } else {
                    profile.configDir
                }
                Pair(Path.of(expanded, "projects"), profile.id)
            }
    }
}
