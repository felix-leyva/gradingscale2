package de.felixlf.gradingscale2.oldapp

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RemoveDatabaseFilesTest {
    private fun withDirectory(vararg names: String, block: (File) -> Unit) {
        val directory = Files.createTempDirectory("remove-database").toFile()
        try {
            names.forEach { File(directory, it).writeText(it) }
            block(directory)
        } finally {
            directory.deleteRecursively()
        }
    }

    private fun File.names(): Set<String> = list().orEmpty().toSet()

    @Test
    fun the_database_goes_with_every_file_beside_it_and_no_other() = withDirectory(
        "gradingscale.db",
        "gradingscale.db-wal",
        "old2",
        "old-notes",
        "old",
        "old-wal",
        "old-shm",
        "old-journal",
    ) { directory ->
        assertTrue(removeDatabaseFiles(File(directory, "old")))

        assertEquals(setOf("gradingscale.db", "gradingscale.db-wal", "old2", "old-notes"), directory.names())
    }

    @Test
    fun a_log_that_an_earlier_try_left_is_removed_without_the_database() = withDirectory("old-wal") { directory ->
        assertTrue(removeDatabaseFiles(File(directory, "old")))
        assertEquals(emptySet(), directory.names())

        assertTrue(removeDatabaseFiles(File(directory, "old")), "nothing left to remove")
    }

    @Test
    fun a_file_that_cannot_be_removed_is_told_and_does_not_keep_the_others() = withDirectory("old-journal") { directory ->
        // A folder with something in it: File.delete refuses it for every user, also root.
        File(directory, "old").mkdir()
        File(directory, "old/inside").writeText("x")

        assertFalse(removeDatabaseFiles(File(directory, "old")))

        assertEquals(setOf("old"), directory.names())
    }
}
