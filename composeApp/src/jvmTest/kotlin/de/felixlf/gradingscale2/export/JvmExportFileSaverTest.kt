package de.felixlf.gradingscale2.export

import arrow.core.right
import de.felixlf.gradingscale2.entities.features.export.ExportFile
import de.felixlf.gradingscale2.entities.features.export.ExportSaveResult
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import de.felixlf.gradingscale2.entities.features.export.SavedExportFile
import de.felixlf.gradingscale2.entities.features.export.SavedPlace
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.collections.immutable.persistentListOf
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
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class JvmExportFileSaverTest {
    private val folder: File = Files.createTempDirectory("export").toFile()
    private val json = ExportFile("a.json", "application/json", "{\"name\":\"Jörg\"}")
    private val csv = ExportFile("b.csv", "text/csv", "\uFEFFSchüler;Grade\r\nZoë;1,3\r\n")

    /** The teacher's answers, one per dialog. */
    private val answers = ArrayDeque<File?>()

    /** What each dialog suggested, and where it started. */
    private val dialogs = mutableListOf<Pair<String, File?>>()

    private class FakeFileManager(override val canShowFolders: Boolean) : FileManager {
        val shown = mutableListOf<File>()

        override suspend fun showFolderOf(file: File) {
            shown += file
        }
    }

    private object Unconfined : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Unconfined
        override val immediate: CoroutineDispatcher = Dispatchers.Unconfined
        override val io: CoroutineDispatcher = Dispatchers.Unconfined
    }

    private var fileManager = FakeFileManager(canShowFolders = true)

    private fun sut() = JvmExportFileSaver(
        askForFile = { name, startFolder ->
            dialogs += name to startFolder
            answers.removeFirst()
        },
        fileManager = fileManager,
        dispatcherProvider = Unconfined,
    )

    @AfterTest
    fun tearDown() {
        folder.setWritable(true)
        folder.deleteRecursively()
    }

    private fun fileNames() = folder.list().orEmpty().toSet()

    @Test
    fun bothFiles_areWrittenByteForByte() = runTest {
        answers += listOf(File(folder, json.name), File(folder, csv.name))

        val result = sut().save(persistentListOf(json, csv))

        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        assertContentEquals(json.content.toByteArray(Charsets.UTF_8), File(folder, "a.json").readBytes())
        assertContentEquals(bom + "Schüler;Grade\r\nZoë;1,3\r\n".toByteArray(Charsets.UTF_8), File(folder, "b.csv").readBytes())
        assertEquals(setOf("a.json", "b.csv"), fileNames())
        assertEquals(
            ExportSaveResult(
                saved = persistentListOf(SavedExportFile("a.json", "application/json"), SavedExportFile("b.csv", "text/csv")),
                place = SavedPlace.Folder(File(folder, "a.json").path),
                stop = null,
            ),
            result,
        )
    }

    @Test
    fun theSecondDialog_startsInTheFolderOfTheFirst_andARenamedFileKeepsItsName() = runTest {
        answers += listOf(File(folder, "mine.json"), File(folder, "mine.csv"))

        val result = sut().save(persistentListOf(json, csv))

        assertEquals(listOf("a.json" to null, "b.csv" to folder), dialogs)
        assertEquals(listOf("mine.json", "mine.csv"), result.saved.map { it.name })
    }

    @Test
    fun withoutAFileManager_noFolderIsOffered() = runTest {
        fileManager = FakeFileManager(canShowFolders = false)
        answers += File(folder, json.name)

        assertEquals(SavedPlace.Chosen, sut().save(persistentListOf(json)).place)
    }

    @Test
    fun showInFolder_passesTheFile() = runTest {
        sut().showInFolder(SavedPlace.Folder(File(folder, "a.json").path))

        assertEquals(listOf(File(folder, "a.json")), fileManager.shown)
    }

    @Test
    fun aCancelledDialog_writesNothing() = runTest {
        answers += null

        assertEquals(ExportSaveStop.Cancelled, sut().save(persistentListOf(json, csv)).stop)
        assertEquals(emptySet(), fileNames())
        assertEquals(1, dialogs.size)
    }

    @Test
    fun anOlderFile_isReplacedAsAWhole() = runTest {
        File(folder, "a.json").writeText("much longer than what comes now".repeat(10))
        answers += File(folder, "a.json")

        sut().save(persistentListOf(json))

        assertEquals(json.content, File(folder, "a.json").readText())
    }

    @Test
    fun theSamePlaceTwice_keepsTheFirstFile_alsoWhenItIsSpelledDifferently() = runTest {
        answers += listOf(File(folder, "a.json"), File(folder, "../${folder.name}/a.json"))

        val result = sut().save(persistentListOf(json, csv))

        assertEquals(ExportSaveStop.Failed, result.stop)
        assertEquals(json.content, File(folder, "a.json").readText())
    }

    @Test
    fun theSamePlaceTwice_isSeenThroughALink() = runTest {
        val link = File(folder, "b.csv")
        Files.createSymbolicLink(link.toPath(), File(folder, "a.json").toPath())
        answers += listOf(File(folder, "a.json"), link)

        assertEquals(ExportSaveStop.Failed, sut().save(persistentListOf(json, csv)).stop)
        assertEquals(json.content, File(folder, "a.json").readText())
    }

    @Test
    fun tryingAgain_doesNotReplaceTheFileOfTheFirstAttempt_howeverOften() = runTest {
        val saver = sut()
        answers += listOf(File(folder, "mine"), null)
        saver.save(persistentListOf(json, csv))

        repeat(2) {
            answers += File(folder, "mine")
            assertEquals(ExportSaveStop.Failed, saver.save(persistentListOf(csv)).stop)
        }

        assertEquals(json.content, File(folder, "mine").readText())
    }

    @Test
    fun aNewExport_mayReplaceTheFilesOfTheOneBefore() = runTest {
        val saver = sut()
        val targets = listOf(File(folder, "a.json"), File(folder, "b.csv"))
        answers += targets + targets

        saver.save(persistentListOf(json, csv))

        assertEquals(null, saver.save(persistentListOf(json, csv)).stop)
    }

    @Test
    fun tryingAgain_mayUseThePlaceOfAFileWhichWasRemoved() = runTest {
        val saver = sut()
        answers += listOf(File(folder, "mine"), null)
        saver.save(persistentListOf(json, csv))
        File(folder, "mine").delete()
        answers += File(folder, "mine")

        assertEquals(null, saver.save(persistentListOf(csv)).stop)
    }

    private fun permissionsOf(file: File) = Files.getPosixFilePermissions(file.toPath())

    private fun assumePosix() = Assume.assumeTrue("posix" in folder.toPath().fileSystem.supportedFileAttributeViews())

    @Test
    fun aReplacedFile_keepsWhoMayReadIt() = runTest {
        assumePosix()
        listOf("rw-------", "rw-rw-r--", "r--r-----").forEachIndexed { index, mode ->
            val target = File(folder, "$index.json").apply { writeText("old") }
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

        writeReplacing(File(folder, "a.json"), "new".encodeToByteArray())

        assertEquals(permissionsOf(usual), permissionsOf(File(folder, "a.json")))
    }

    @Test
    fun aLinkStaysALink_andTheFileItNamesIsReplaced() = runTest {
        val named = File(folder, "elsewhere/real.json").apply {
            parentFile.mkdir()
            writeText("old")
        }
        val link = File(folder, "a.json")
        Files.createSymbolicLink(link.toPath(), named.toPath())

        assertEquals(Unit.right(), writeReplacing(link, "new".encodeToByteArray()))

        assertTrue(Files.isSymbolicLink(link.toPath()))
        assertEquals("new", named.readText())
        assertEquals(setOf("real.json"), named.parentFile.list().orEmpty().toSet())
        assertEquals(setOf("a.json", "elsewhere"), fileNames())
    }

    /** A folder with something in it cannot be replaced by a file, so the last step of the write fails. */
    @Test
    fun aWriteWhichFailsAtItsEnd_leavesTheOldContentAndNoOtherFile() = runTest {
        val target = File(folder, "a.json").apply { mkdir() }
        File(target, "old").writeText("old")
        answers += target

        val result = sut().save(persistentListOf(json))

        assertEquals(ExportSaveStop.Failed, result.stop)
        assertFalse(result.isOlderFileIncomplete)
        assertEquals("old", File(target, "old").readText())
        assertEquals(setOf("a.json"), fileNames())
    }

    @Test
    fun aFolderWhichIsGone_isAFailure() = runTest {
        answers += File(folder, "gone/a.json")

        assertEquals(ExportSaveStop.Failed, sut().save(persistentListOf(json)).stop)
    }

    /** Root may write everywhere, so there the test says nothing. */
    @Test
    fun aReadOnlyFolder_isAMissingPermission() = runTest {
        folder.setWritable(false)
        Assume.assumeFalse(Files.isWritable(folder.toPath()))
        answers += File(folder, "a.json")

        assertEquals(ExportSaveStop.NoPermission, sut().save(persistentListOf(json)).stop)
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
