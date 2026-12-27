package de.felixlf.gradingscale2.oldapp

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

class CopyDatabaseFilesTest {
    private fun withDirectory(block: (File) -> Unit) {
        val directory = Files.createTempDirectory("copy-database").toFile()
        try {
            block(directory)
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun the_database_goes_with_its_log_and_journal() = withDirectory { directory ->
        listOf("old", "old-wal", "old-journal", "old-shm", "other").forEach { File(directory, it).writeText(it) }

        copyDatabaseFiles(File(directory, "old"), File(directory, "copy"))

        val copies = directory.listFiles().orEmpty().filter { it.name.startsWith("copy") }.associate { it.name to it.readText() }
        assertEquals(mapOf("copy" to "old", "copy-wal" to "old-wal", "copy-journal" to "old-journal"), copies)
    }

    @Test
    fun a_database_without_a_log_is_copied_alone() = withDirectory { directory ->
        File(directory, "old").writeText("old")

        copyDatabaseFiles(File(directory, "old"), File(directory, "copy"))

        assertEquals(setOf("old", "copy"), directory.list().orEmpty().toSet())
    }
}
