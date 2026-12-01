package com.shonkware.droidmodloader.ui.workflow

import com.shonkware.droidmodloader.engine.storage.DirectFolderBrowser
import com.shonkware.droidmodloader.engine.storage.DirectPathValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class StagingFolderSelectionTest {

    @Test
    fun `staging folder is a writable folder selection that publishes the chosen path`() {
        val root = Files.createTempDirectory("dml-staging-folder").toFile()
        try {
            val selected = mutableListOf<Pair<FolderPickMode, String>>()
            val validator = DirectPathValidator()
            val coordinator = DirectFolderSelectionCoordinator(
                accessGrantedProvider = { true },
                browser = DirectFolderBrowser(listOf(root), validator),
                pathValidator = validator,
                currentPathProvider = { root.absolutePath },
                requestAllFilesAccess = {},
                handlePickedFolder = { mode, path -> selected += mode to path }
            )

            coordinator.open(FolderPickMode.StagingFolder)

            assertTrue(coordinator.showBrowser)
            assertEquals("Choose Mod Storage Folder", coordinator.browserTitle)
            assertTrue(coordinator.browserRequiresWritable)

            coordinator.selectCurrent()

            assertFalse(coordinator.showBrowser)
            assertEquals(listOf(FolderPickMode.StagingFolder to root.canonicalPath), selected)
        } finally {
            root.deleteRecursively()
        }
    }
}