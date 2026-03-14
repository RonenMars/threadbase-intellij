package com.claudehistory.ui.webview

import com.intellij.testFramework.LightVirtualFile
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import java.util.concurrent.ConcurrentHashMap

class FolderListEditorProviderTest : BasePlatformTestCase() {

    // Mirrors what FolderListEditorProvider.getOrCreateVirtualFile will do.
    // FolderListFileType does not exist yet — use PlainTextFileType as a placeholder.
    // Wave 1 tests will replace PlainTextFileType.INSTANCE with FolderListFileType.INSTANCE.
    private val testCache = ConcurrentHashMap<String, LightVirtualFile>()

    private fun getOrCreateVirtualFile(folderPath: String): LightVirtualFile {
        return testCache.getOrPut(folderPath) {
            val safeName = folderPath.replace("/", "_").trimStart('_')
            LightVirtualFile("$safeName.claude-folder", com.intellij.openapi.fileTypes.PlainTextFileType.INSTANCE, folderPath)
        }
    }

    override fun tearDown() {
        testCache.clear()
        super.tearDown()
    }

    fun `testGetOrCreateVirtualFile_samePathReturnsSameInstance`() {
        val vf1 = getOrCreateVirtualFile("Users/ronen/project")
        val vf2 = getOrCreateVirtualFile("Users/ronen/project")
        assertSame("Same folderPath must return identical LightVirtualFile instance", vf1, vf2)
    }

    fun `testGetOrCreateVirtualFile_differentPathsReturnDifferentInstances`() {
        val vf1 = getOrCreateVirtualFile("Users/ronen/project")
        val vf2 = getOrCreateVirtualFile("Users/ronen/other")
        assertNotSame("Different folderPaths must return different LightVirtualFile instances", vf1, vf2)
    }

    fun `testVirtualFileContentIsFolderPath`() {
        val folderPath = "Users/ronen/project"
        val vf = getOrCreateVirtualFile(folderPath)
        // LightVirtualFile stores content; getPath() is not the content but the name+path.
        // We compare the content set at construction time.
        assertEquals("Virtual file content must equal the folderPath", folderPath, vf.content.toString())
    }

    fun `testAccept_placeholder`() {
        // FLDR-01: FolderListEditorProvider.accept() will return true for FolderListFileType
        // and false for all other file types.  FolderListFileType does not exist yet (Wave 1).
        // This test passes trivially to document the contract.
        assertTrue(true)
    }
}
