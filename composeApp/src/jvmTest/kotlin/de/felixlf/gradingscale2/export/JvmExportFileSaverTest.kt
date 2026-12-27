package de.felixlf.gradingscale2.export

import arrow.core.right
import de.felixlf.gradingscale2.entities.features.export.ExportFile
import de.felixlf.gradingscale2.entities.features.export.ExportSaveResult
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import de.felixlf.gradingscale2.entities.features.export.SavedPlace
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assume
import java.io.File
import java.io.IOException
import java.nio.file.AccessDeniedException
import java.nio.file.Files
import java.nio.file.ReadOnlyFileSystemException
import java.nio.file.attribute.PosixFilePermissions
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class JvmExportFileSaverTest {
    private val folder: File = Files.createTempDirectory("export").toFile()
    private val csv = ExportFile("a.csv", "text/csv", "\uFEFFSchüler;Grade\r\nZoë;1,3\r\n")

    /** The teacher's answers, one per dialog. */
    private val answers = ArrayDeque<File?>()

    /** What each dialog suggested. */
    private val suggestions = mutableListOf<String>()

    private object Unconfined : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Unconfined
        override val immediate: CoroutineDispatcher = Dispatchers.Unconfined
        override val io: CoroutineDispatcher = Dispatchers.Unconfined
    }

    private fun sut() = JvmExportFileSaver(
        askForFile = { name ->
            suggestions += name
            answers.removeFirst()
        },
        dispatcherProvider = Unconfined,
    )

    @AfterTest
    fun tearDown() {
        folder.setWritable(true)
        folder.deleteRecursively()
    }

    private fun fileNames() = folder.list().orEmpty().toSet()

    @Test
    fun theFile_isWrittenByteForByte_whereTheTeacherChose() = runTest {
        answers += File(folder, "mine.csv")

        val result = sut().save(csv)

        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        assertContentEquals(bom + "Schüler;Grade\r\nZoë;1,3\r\n".toByteArray(Charsets.UTF_8), File(folder, "mine.csv").readBytes())
        assertEquals(listOf("a.csv"), suggestions)
        assertEquals(setOf("mine.csv"), fileNames())
        assertEquals(ExportSaveResult.Saved(SavedPlace.Chosen), result)
    }

    @Test
    fun aCancelledDialog_writesNothing() = runTest {
        answers += null

        assertEquals(ExportSaveResult.Stopped(ExportSaveStop.Cancelled), sut().save(csv))
        assertEquals(emptySet(), fileNames())
    }

    @Test
    fun anOlderFile_isReplacedAsAWhole() = runTest {
        File(folder, "a.csv").writeText("much longer than what comes now".repeat(10))
        answers += File(folder, "a.csv")

        sut().save(csv)

        assertEquals(csv.content, File(folder, "a.csv").readText())
    }

    private fun permissionsOf(file: File) = Files.getPosixFilePermissions(file.toPath())

    private fun assumePosix() = Assume.assumeTrue("posix" in folder.toPath().fileSystem.supportedFileAttributeViews())

    @Test
    fun aReplacedFile_keepsWhoMayReadIt() = runTest {
        assumePosix()
        listOf("rw-------", "rw-rw-r--", "r--r-----").forEachIndexed { index, mode ->
            val target = File(folder, "$index.csv").apply { writeText("old") }
            Files.setPosixFilePermissions(target.toPath(), PosixFilePermissions.fromString(mode))

            assertEquals(Unit.right(), writeReplacing(target, "new".encodeToByteArray()))

            assertEquals(PosixFilePermissions.fromString(mode), permissionsOf(target))
            assertEquals("new", target.readText())
        }
    }

    @Test
    fun aNewFile_hasTheUsualPermissions() = runTest {
        assumePosix()
        val usual = Files.createFile(File(folder, "usual").toPath()).toFile()

        writeReplacing(File(folder, "a.csv"), "new".encodeToByteArray())

        assertEquals(permissionsOf(usual), permissionsOf(File(folder, "a.csv")))
    }

    @Test
    fun aLinkStaysALink_andTheFileItNamesIsReplaced() = runTest {
        val named = File(folder, "elsewhere/real.csv").apply {
            parentFile.mkdir()
            writeText("old")
        }
        val link = File(folder, "a.csv")
        Files.createSymbolicLink(link.toPath(), named.toPath())

        assertEquals(Unit.right(), writeReplacing(link, "new".encodeToByteArray()))

        assertTrue(Files.isSymbolicLink(link.toPath()))
        assertEquals("new", named.readText())
        assertEquals(setOf("real.csv"), named.parentFile.list().orEmpty().toSet())
        assertEquals(setOf("a.csv", "elsewhere"), fileNames())
    }

    /** A folder with something in it cannot be replaced by a file, so the last step of the write fails. */
    @Test
    fun aWriteWhichFailsAtItsEnd_leavesTheOldContentAndNoOtherFile() = runTest {
        val target = File(folder, "a.csv").apply { mkdir() }
        File(target, "old").writeText("old")
        answers += target

        assertEquals(ExportSaveResult.Stopped(ExportSaveStop.Failed, isOlderFileIncomplete = false), sut().save(csv))
        assertEquals("old", File(target, "old").readText())
        assertEquals(setOf("a.csv"), fileNames())
    }

    @Test
    fun aFolderWhichIsGone_isAFailure() = runTest {
        answers += File(folder, "gone/a.csv")

        assertEquals(ExportSaveResult.Stopped(ExportSaveStop.Failed), sut().save(csv))
    }

    /** Root may write everywhere, so there the test says nothing. */
    @Test
    fun aReadOnlyFolder_isAMissingPermission() = runTest {
        folder.setWritable(false)
        Assume.assumeFalse(Files.isWritable(folder.toPath()))
        answers += File(folder, "a.csv")

        assertEquals(ExportSaveResult.Stopped(ExportSaveStop.NoPermission), sut().save(csv))
    }

    @Test
    fun theReasonOfAFailedWrite_comesFromItsTypeAndTheRoomLeft() {
        assertEquals(ExportSaveStop.NoPermission, saveStopOf(AccessDeniedException("a"), freeBytes = 0, neededBytes = 5))
        assertEquals(ExportSaveStop.NoPermission, saveStopOf(ReadOnlyFileSystemException(), freeBytes = 9, neededBytes = 5))
        assertEquals(ExportSaveStop.NoSpace, saveStopOf(IOException(), freeBytes = 4, neededBytes = 5))
        assertEquals(ExportSaveStop.Failed, saveStopOf(IOException(), freeBytes = 5, neededBytes = 5))
        assertEquals(ExportSaveStop.Failed, saveStopOf(IOException(), freeBytes = null, neededBytes = 5))
        assertEquals(ExportSaveStop.Failed, saveStopOf(IllegalStateException(), freeBytes = 0, neededBytes = 5))
    }
}
