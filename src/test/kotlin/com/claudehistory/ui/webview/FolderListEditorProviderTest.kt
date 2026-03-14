package com.claudehistory.ui.webview

import com.intellij.openapi.fileTypes.PlainTextFileType
import com.intellij.testFramework.LightVirtualFile
import com.intellij.testFramework.fixtures.BasePlatformTestCase

class FolderListEditorProviderTest : BasePlatformTestCase() {

    override fun tearDown() {
        FolderListEditorProvider.virtualFileCache.clear()
        super.tearDown()
    }

    fun `testGetOrCreateVirtualFile_samePathReturnsSameInstance`() {
        val vf1 = FolderListEditorProvider.getOrCreateVirtualFile("Users/ronen/project")
        val vf2 = FolderListEditorProvider.getOrCreateVirtualFile("Users/ronen/project")
        assertSame("Same folderPath must return identical LightVirtualFile instance", vf1, vf2)
    }

    fun `testGetOrCreateVirtualFile_differentPathsReturnDifferentInstances`() {
        val vf1 = FolderListEditorProvider.getOrCreateVirtualFile("Users/ronen/project")
        val vf2 = FolderListEditorProvider.getOrCreateVirtualFile("Users/ronen/other")
        assertNotSame("Different folderPaths must return different LightVirtualFile instances", vf1, vf2)
    }

    fun `testVirtualFileContentIsFolderPath`() {
        val folderPath = "Users/ronen/project"
        val vf = FolderListEditorProvider.getOrCreateVirtualFile(folderPath)
        assertEquals("Virtual file content must equal the folderPath", folderPath, vf.content.toString())
    }

    fun `testAccept_trueForFolderListFileType`() {
        val provider = FolderListEditorProvider()
        val vf = LightVirtualFile("test.claude-folder", FolderListFileType.INSTANCE, "")
        assertTrue("accept() must return true for FolderListFileType", provider.accept(project, vf))
    }

    fun `testAccept_falseForPlainTextFileType`() {
        val provider = FolderListEditorProvider()
        val vf = LightVirtualFile("test.txt", PlainTextFileType.INSTANCE, "")
        assertFalse("accept() must return false for PlainTextFileType", provider.accept(project, vf))
    }
}
