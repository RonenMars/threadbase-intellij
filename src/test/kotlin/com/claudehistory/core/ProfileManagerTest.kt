package com.claudehistory.core

import com.claudehistory.core.model.Profile
import com.claudehistory.core.model.ProfilesConfig
import com.claudehistory.core.profiles.DEFAULT_PROFILE
import com.claudehistory.core.profiles.ProfileManager
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.io.path.writeText

class ProfileManagerTest {

    private val json = Json { prettyPrint = true }

    /**
     * Returns a non-existent path to use as the sharedProfilesFile override, ensuring
     * tests are isolated from any real ~/.config/threadbase/profiles.json on the machine.
     */
    private fun noSharedProfiles(tempDir: Path): Path = tempDir.resolve("no-shared-profiles.json")

    @Test
    fun `loadProfiles with nonexistent dir returns default profile`(@TempDir tempDir: Path) {
        val nonexistent = tempDir.resolve("doesnotexist")
        val result = ProfileManager.loadProfiles(nonexistent, sharedProfilesFile = noSharedProfiles(tempDir))
        assertEquals(1, result.profiles.size)
        assertEquals("default", result.profiles[0].id)
    }

    @Test
    fun `loadProfiles with valid profiles json returns parsed profiles`(@TempDir tempDir: Path) {
        val profile = Profile(
            id = "work",
            label = "Work",
            emoji = "\uD83D\uDCBC",
            configDir = "/Users/me/.claude-work",
            enabled = true
        )
        val config = ProfilesConfig(listOf(profile))
        tempDir.resolve("profiles.json").writeText(json.encodeToString(config))

        val result = ProfileManager.loadProfiles(tempDir, sharedProfilesFile = noSharedProfiles(tempDir))
        assertEquals(1, result.profiles.size)
        assertEquals("work", result.profiles[0].id)
        assertEquals("Work", result.profiles[0].label)
    }

    @Test
    fun `loadProfiles with malformed profiles json returns default profile`(@TempDir tempDir: Path) {
        tempDir.resolve("profiles.json").writeText("not valid json {{{")
        val result = ProfileManager.loadProfiles(tempDir, sharedProfilesFile = noSharedProfiles(tempDir))
        assertEquals(1, result.profiles.size)
        assertEquals("default", result.profiles[0].id)
    }

    @Test
    fun `loadProfiles with empty profiles list in JSON returns default profile`(@TempDir tempDir: Path) {
        val config = ProfilesConfig(emptyList())
        tempDir.resolve("profiles.json").writeText(json.encodeToString(config))
        val result = ProfileManager.loadProfiles(tempDir, sharedProfilesFile = noSharedProfiles(tempDir))
        assertEquals(1, result.profiles.size)
        assertEquals("default", result.profiles[0].id)
    }

    @Test
    fun `ensureProfilesExist creates profiles json when absent`(@TempDir tempDir: Path) {
        val storageDir = tempDir.resolve("storage")
        val result = ProfileManager.ensureProfilesExist(storageDir)

        assertEquals(1, result.profiles.size)
        assertEquals("default", result.profiles[0].id)

        val profilesFile = storageDir.resolve("profiles.json")
        assertTrue(profilesFile.toFile().exists(), "profiles.json should have been created")
    }

    @Test
    fun `getConfigDirs filters out disabled profiles`() {
        val profiles = listOf(
            Profile(id = "enabled", label = "Enabled", emoji = "", configDir = "/Users/me/.claude", enabled = true),
            Profile(id = "disabled", label = "Disabled", emoji = "", configDir = "/Users/me/.claude-off", enabled = false)
        )
        val config = ProfilesConfig(profiles)
        val dirs = ProfileManager.getConfigDirs(config)

        assertEquals(1, dirs.size)
        assertEquals("enabled", dirs[0].second)
    }

    @Test
    fun `getConfigDirs expands tilde in configDir`() {
        val home = System.getProperty("user.home")
        val profiles = listOf(
            Profile(id = "test", label = "Test", emoji = "", configDir = "~/.claude", enabled = true)
        )
        val config = ProfilesConfig(profiles)
        val dirs = ProfileManager.getConfigDirs(config)

        assertEquals(1, dirs.size)
        assertTrue(dirs[0].first.toString().startsWith(home), "Path should start with home dir")
        assertFalse(dirs[0].first.toString().contains("~"), "Path should not contain tilde")
    }
}
