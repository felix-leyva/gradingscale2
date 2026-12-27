package de.felixlf.gradingscale2.entities.features.dataexport

import arrow.core.left
import de.felixlf.gradingscale2.entities.features.dataexport.ExportKind.Everything
import de.felixlf.gradingscale2.entities.features.dataexport.ExportKind.Grades
import de.felixlf.gradingscale2.entities.features.dataexport.ExportTestRun.Companion.CSV
import de.felixlf.gradingscale2.entities.features.dataexport.ExportTestRun.Companion.JSON
import de.felixlf.gradingscale2.entities.features.export.CsvDialect
import de.felixlf.gradingscale2.entities.features.export.DataExportError
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import de.felixlf.gradingscale2.entities.features.export.ExportSummary
import de.felixlf.gradingscale2.entities.features.export.SavedPlace
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ExportUIModelTest {
    private val run = ExportTestRun()
    private val saver = run.saver
    private lateinit var sut: ExportUIModelImpl
    private val state get() = sut.uiState.value
    private val failed get() = assertIs<ExportStep.Failed>(state.step)
    private val saved get() = assertIs<ExportStep.Saved>(state.step)

    /** An open window: somebody looks at the state all the time. */
    private fun test(block: suspend TestScope.() -> Unit) = runTest(UnconfinedTestDispatcher()) {
        sut = run.uiModel(backgroundScope)
        sut.uiState.launchIn(backgroundScope)
        block()
    }

    private fun export() = sut.sendCommand(ExportTestRun.export)

    private fun toggle(kind: ExportKind) = sut.sendCommand(ExportCommand.Toggle(kind))

    private fun files(vararg files: Pair<ExportKind, String>, place: SavedPlace = SavedPlace.Chosen) =
        SavedFiles(persistentListOf(*files.map { SavedFile(it.first, it.second) }.toTypedArray()), place)

    @Test
    fun theFormStartsWithBothFilesAndTheCounts() = test {
        assertEquals(setOf(Everything, Grades), state.selected)
        assertEquals(ExportSummary(3, 2, 25, 6), state.summary)
        assertEquals(ExportStep.Form, state.step)
        assertTrue(state.canExport)
        assertEquals(listOf("summary"), run.reads)
    }

    @Test
    fun withoutCounts_theExportStillWorks() {
        run.summary = DataExportError.ReadFailed.left()
        test {
            assertNull(state.summary)

            export()

            assertEquals(files(Everything to JSON, Grades to CSV), saved.saved)
        }
    }

    @Test
    fun withNothingChosen_nothingIsExported() = test {
        toggle(Everything)
        toggle(Grades)
        assertFalse(state.canExport)

        export()

        assertEquals(ExportStep.Form, state.step)
        assertTrue(saver.calls.isEmpty())
    }

    @Test
    fun aSecondToggle_choosesTheFileAgain() = test {
        toggle(Grades)
        assertEquals(setOf(Everything), state.selected)
        toggle(Grades)
        assertEquals(setOf(Everything, Grades), state.selected)
    }

    @Test
    fun bothFiles_areSavedInOneCall_theBackupFirst() = test {
        // Chosen in the other order.
        toggle(Everything)
        toggle(Everything)

        export()

        assertEquals(listOf(listOf(JSON, CSV)), saver.calls)
        assertEquals(ExportStep.Saved(files(Everything to JSON, Grades to CSV), notSaved = persistentListOf()), state.step)
        assertFalse(state.isBusy)
    }

    @Test
    fun aFileWhichIsNotChosen_isNotEvenRead() = test {
        toggle(Everything)
        export()

        assertEquals(listOf("summary", "csv"), run.reads)
        assertEquals(listOf(listOf(CSV)), saver.calls)
        assertEquals(ExportStep.Saved(files(Grades to CSV), notSaved = persistentListOf()), state.step)
    }

    @Test
    fun theCsv_getsTheWordsOfTheScreenAndTheDialectOfTheDevice() = test {
        export()

        assertEquals(listOf(CsvDialect.Semicolon), run.dialects)
        assertEquals(listOf(ExportTestRun.csvTexts), run.texts)
    }

    @Test
    fun theFilesAreNamedAsTheTeacherSavedThem() = test {
        saver.rename = { "my-$it" }

        export()

        assertEquals(files(Everything to "my-$JSON", Grades to "my-$CSV"), saved.saved)
    }

    @Test
    fun whileAnExportRuns_noCommandChangesIt() = test {
        val dialog = CompletableDeferred<Unit>().also { saver.gate = it }

        export()
        export()
        toggle(Grades)

        assertTrue(state.isBusy)
        assertFalse(state.canExport)
        assertEquals(setOf(Everything, Grades), state.selected)
        dialog.complete(Unit)
        assertEquals(1, saver.calls.size)
        assertIs<ExportStep.Saved>(state.step)
    }

    @Test
    fun aCancelBeforeTheFirstFile_returnsToTheFormAsItWas() = test {
        toggle(Grades)
        saver.stop = ExportSaveStop.Cancelled

        export()

        assertEquals(ExportStep.Form, state.step)
        assertEquals(setOf(Everything), state.selected)
        assertTrue(state.canExport)
    }

    @Test
    fun aCancelAfterTheFirstFile_saysWhatIsThereAndWhatIsNot() = test {
        saver.stop = ExportSaveStop.Cancelled
        saver.savesBeforeStop = 1

        export()

        assertEquals(ExportStep.Saved(files(Everything to JSON), notSaved = persistentListOf(Grades)), state.step)
    }

    @Test
    fun everyReasonToStop_isTold_andNamesTheMissingFiles() = listOf(
        ExportSaveStop.NoSpace to ExportFailure.NoSpace,
        ExportSaveStop.NoPermission to ExportFailure.NoPermission,
        ExportSaveStop.Failed to ExportFailure.Other,
    ).forEach { (stop, reason) ->
        test {
            saver.stop = stop

            export()

            assertEquals(ExportStep.Failed(reason, persistentListOf(Everything, Grades), SavedFiles()), state.step)
            assertFalse(state.isBusy)
        }
    }

    @Test
    fun anOlderFileWhichMayBeDamaged_isTold() = test {
        saver.stop = ExportSaveStop.NoSpace
        saver.isOlderFileIncomplete = true

        export()

        assertTrue(failed.isOlderFileIncomplete)
    }

    @Test
    fun tryAgain_savesOnlyWhatIsMissing_andShowsBothAtTheEnd() = test {
        saver.stop = ExportSaveStop.NoSpace
        saver.savesBeforeStop = 1
        saver.place = SavedPlace.Folder("first")
        export()
        assertEquals(files(Everything to JSON, place = SavedPlace.Folder("first")), failed.saved)
        assertEquals(listOf(Grades), failed.notSaved)

        saver.stop = null
        saver.place = SavedPlace.Folder("second")
        export()

        assertEquals(listOf(listOf(JSON, CSV), listOf(CSV)), saver.calls)
        assertEquals(files(Everything to JSON, Grades to CSV, place = SavedPlace.Folder("second")), saved.saved)
        assertTrue(saved.notSaved.isEmpty())
    }

    @Test
    fun aCancelledSecondAttempt_keepsWhatTheFirstOneSaved() = test {
        saver.stop = ExportSaveStop.Failed
        saver.savesBeforeStop = 1
        saver.place = SavedPlace.Folder("first")
        export()

        saver.stop = ExportSaveStop.Cancelled
        saver.savesBeforeStop = 0
        export()

        assertEquals(
            ExportStep.Saved(files(Everything to JSON, place = SavedPlace.Folder("first")), notSaved = persistentListOf(Grades)),
            state.step,
        )
    }

    @Test
    fun aCancelledSecondAttempt_withNothingSaved_returnsToTheForm() = test {
        saver.stop = ExportSaveStop.NoPermission
        export()

        saver.stop = ExportSaveStop.Cancelled
        export()

        assertEquals(ExportStep.Form, state.step)
    }

    @Test
    fun withNothingToRead_noDialogOpens() = test {
        run.canReadEverything = false
        run.canReadGrades = false

        export()

        assertTrue(saver.calls.isEmpty())
        assertEquals(
            ExportStep.Failed(ExportFailure.ReadFailed, persistentListOf(Everything, Grades), SavedFiles()),
            state.step,
        )
    }

    @Test
    fun gradesWhichCannotBeRead_doNotCostTheBackup() = test {
        run.canReadGrades = false

        export()

        assertEquals(listOf(listOf(JSON)), saver.calls)
        assertEquals(ExportStep.Failed(ExportFailure.ReadFailed, persistentListOf(Grades), files(Everything to JSON)), state.step)
    }

    @Test
    fun aBackupWhichCannotBeRead_doesNotCostTheGrades_andComesFirstAfterASecondAttempt() = test {
        run.canReadEverything = false
        export()
        assertEquals(ExportStep.Failed(ExportFailure.ReadFailed, persistentListOf(Everything), files(Grades to CSV)), state.step)

        run.canReadEverything = true
        export()

        assertEquals(files(Everything to JSON, Grades to CSV), saved.saved)
    }

    @Test
    fun aFileWhichStillCannotBeRead_keepsWhatWasSavedBefore() = test {
        run.canReadGrades = false
        export()

        export()

        assertEquals(1, saver.calls.size)
        assertEquals(ExportStep.Failed(ExportFailure.ReadFailed, persistentListOf(Grades), files(Everything to JSON)), state.step)
    }

    /** The rule of [ExportAttempt]: the read failure would otherwise be told nowhere. */
    @Test
    fun gradesUnread_andTheBackupCancelled_tellsTheReadFailure() = test {
        run.canReadGrades = false
        saver.stop = ExportSaveStop.Cancelled

        export()

        assertEquals(
            ExportStep.Failed(ExportFailure.ReadFailed, persistentListOf(Everything, Grades), SavedFiles()),
            state.step,
        )
    }

    /** The rule of [ExportAttempt]: the teacher can act on the reason of the save. */
    @Test
    fun gradesUnread_andTheBackupNotSaved_tellsTheReasonOfTheSave() = test {
        run.canReadGrades = false
        saver.stop = ExportSaveStop.NoSpace

        export()

        assertEquals(ExportStep.Failed(ExportFailure.NoSpace, persistentListOf(Everything, Grades), SavedFiles()), state.step)
    }

    @Test
    fun afterSaving_nothingStartsASecondExport() = test {
        export()

        export()
        toggle(Grades)

        assertEquals(1, saver.calls.size)
        assertEquals(setOf(Everything, Grades), state.selected)
    }

    @Test
    fun showInFolder_showsTheFolderOfTheFiles_andOnlyThen() = test {
        sut.sendCommand(ExportCommand.ShowInFolder)
        saver.place = SavedPlace.Folder("/exports/$JSON")

        export()
        sut.sendCommand(ExportCommand.ShowInFolder)

        assertEquals(listOf(SavedPlace.Folder("/exports/$JSON")), saver.shownFolders)
    }

    @Test
    fun showInFolder_doesNothingForAnotherPlace() = test {
        export()

        sut.sendCommand(ExportCommand.ShowInFolder)

        assertTrue(saver.shownFolders.isEmpty())
    }
}
