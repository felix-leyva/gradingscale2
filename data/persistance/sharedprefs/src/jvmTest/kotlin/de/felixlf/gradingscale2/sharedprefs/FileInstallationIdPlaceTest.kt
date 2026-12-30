package de.felixlf.gradingscale2.sharedprefs

import arrow.core.None
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createDirectory
import kotlin.io.path.deleteRecursively
import kotlin.io.path.exists
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals

/** The file of the installation id on Android and desktop, with the real disk. */
@OptIn(ExperimentalPathApi::class)
class FileInstallationIdPlaceTest {
    private val root: Path = Files.createTempDirectory("installation")
    private val folder = root.resolve("not/there/yet")
    private val file = folder.resolve("installation-id")

    private fun sut(at: Path = folder) = StoredInstallationId(FileInstallationIdPlace { at })

    @AfterTest
    fun tearDown() = root.deleteRecursively()

    @Test
    fun the_id_is_made_with_its_folder_and_survives_a_second_instance() = runTest {
        val sut = sut()
        assertFalse(folder.exists(), "nothing before somebody asks")
        val id = sut.read().getOrNull()
        assertEquals(id, file.readText())
        assertEquals(id, sut().read().getOrNull())
        assertEquals(listOf("installation-id"), folder.listDirectoryEntries().map { it.name }, "no temporary file is left")
    }

    /** Each with its own instance, as in two processes. */
    @Test
    fun first_reads_at_once_end_with_one_id() = runTest {
        repeat(50) { round ->
            val at = root.resolve("round-$round")
            val ids = List(8) { async(Dispatchers.IO) { sut(at).read() } }.awaitAll()
            assertEquals(1, ids.toSet().size, "$ids")
            assertEquals(ids.first().getOrNull(), at.resolve("installation-id").readText())
            assertEquals(listOf("installation-id"), at.listDirectoryEntries().map { it.name })
        }
    }

    @Test
    fun what_another_process_has_stored_meanwhile_stays() = runTest {
        val place = FileInstallationIdPlace { folder }
        place.create("first")
        place.create("second")
        assertEquals("first", place.read())
    }

    @Test
    fun an_empty_file_is_replaced() = runTest {
        Files.createDirectories(folder)
        file.writeText("")
        val id = sut().read().getOrNull()
        assertNotEquals(null, id)
        assertEquals(id, file.readText())
    }

    /** A folder with the name of the file cannot be read, also by root. */
    @Test
    fun a_file_that_cannot_be_read_is_none_and_stays() = runTest {
        Files.createDirectories(folder)
        file.createDirectory()
        assertEquals(None, sut().read())
        assertEquals(listOf("installation-id"), folder.listDirectoryEntries().map { it.name })
    }

    @Test
    fun a_folder_that_cannot_be_made_is_none() = runTest {
        val noFolder = root.resolve("file").apply { writeText("x") }
        assertEquals(None, sut(at = noFolder.resolve("below")).read())
    }

    /** Who copies the data folder must not take the id along. */
    @Test
    fun on_a_desktop_the_id_is_not_beside_the_settings() {
        if ("windows" in System.getProperty("os.name").lowercase()) return
        assertFalse(jvmInstallationIdDir().startsWith(Path.of(resolveJvmPreferencesDir())))
    }
}
