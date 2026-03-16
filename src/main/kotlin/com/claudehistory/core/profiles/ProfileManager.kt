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

    /** Shared profiles file — single source of truth across all cc-history apps. */
    val SHARED_PROFILES_FILE: Path = Path.of(
        System.getProperty("user.home"), ".config", "threadbase", "profiles.json"
    )

    /**
     * Load profiles. Checks the shared ~/.config/threadbase/profiles.json first;
     * falls back to the app-specific storageDir/profiles.json.
     *
     * @param storageDir app-specific storage directory (fallback profiles.json location)
     * @param sharedProfilesFile override for the shared profiles path; defaults to SHARED_PROFILES_FILE.
     *   Pass a non-existent path in tests to isolate them from the developer's real profiles.
     */
    fun loadProfiles(storageDir: Path, sharedProfilesFile: Path = SHARED_PROFILES_FILE): ProfilesConfig {
        loadFromFile(sharedProfilesFile)?.let { return it }
        return loadFromFile(storageDir.resolve("profiles.json")) ?: ProfilesConfig(listOf(DEFAULT_PROFILE))
    }

    /**
     * Load profiles from the shared file only (no app-specific fallback).
     * Useful when no storageDir is available at the call site.
     */
    fun loadSharedProfiles(): ProfilesConfig {
        return loadFromFile(SHARED_PROFILES_FILE) ?: ProfilesConfig(listOf(DEFAULT_PROFILE))
    }

    private fun loadFromFile(file: Path): ProfilesConfig? {
        if (!file.exists()) return null
        return try {
            val parsed = json.decodeFromString<ProfilesConfig>(file.readText())
            if (parsed.profiles.isNotEmpty()) parsed else null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Resolve the expanded configDir path for the given profile account id.
     * Returns null if the profile isn't found or is disabled.
     */
    fun resolveConfigDir(config: ProfilesConfig, accountId: String): String? {
        val home = System.getProperty("user.home")
        val profile = config.profiles.find { it.id == accountId && it.enabled } ?: return null
        return if (profile.configDir.startsWith("~")) {
            home + profile.configDir.substring(1)
        } else {
            profile.configDir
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
