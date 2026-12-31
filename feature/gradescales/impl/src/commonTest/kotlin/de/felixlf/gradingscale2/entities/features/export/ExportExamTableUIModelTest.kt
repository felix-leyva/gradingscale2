package de.felixlf.gradingscale2.entities.features.export

import app.cash.turbine.test
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.export_download_started
import de.felixlf.gradingscale2.core.ui.resources.export_saved
import de.felixlf.gradingscale2.core.ui.resources.gradescale_export_error_copying
import de.felixlf.gradingscale2.core.ui.resources.gradescale_export_success_table_copied
import de.felixlf.gradingscale2.core.ui.resources.gradescale_export_success_text_copied
import de.felixlf.gradingscale2.entities.TestStateProducer
import de.felixlf.gradingscale2.entities.models.ExamTableRow
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.TableExportOptions
import de.felixlf.gradingscale2.entities.models.TableHeaders
import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.settings.ResultRounding
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.jetbrains.compose.resources.StringResource
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExportExamTableUIModelTest {

    private val testScale = GradeScale(
        id = "scale-1",
        gradeScaleName = "Physics Test",
        totalPoints = 30.0,
        grades = persistentListOf(
            Grade(namedGrade = "1", percentage = 0.90, idOfGradeScale = "scale-1", nameOfScale = "Physics Test", uuid = "g1"),
            Grade(namedGrade = "2", percentage = 0.75, idOfGradeScale = "scale-1", nameOfScale = "Physics Test", uuid = "g2"),
            Grade(namedGrade = "6", percentage = 0.00, idOfGradeScale = "scale-1", nameOfScale = "Physics Test", uuid = "g3"),
        ),
    )

    private var lastCopiedHtml: String? = null
    private var lastCopiedText: String? = null
    private var copyResult: Boolean = true
    private var lastTsvSeparator: Char? = null

    private val mockClipboardExporter = object : TableClipboardExporter {
        override suspend fun copyTableToClipboard(html: String, plainText: String): Boolean {
            lastCopiedHtml = html
            lastCopiedText = plainText
            return copyResult
        }
    }

    private var lastSnackbarMessage: StringResource? = null
    private var lastSnackbarDuration: ShowSnackbarUseCase.SnackbarDuration? = null

    private val mockShowSnackbarUseCase = ShowSnackbarUseCase { message, _, duration ->
        lastSnackbarMessage = message
        lastSnackbarDuration = duration
        ShowSnackbarUseCase.SnackbarResult.ActionPerformed
    }

    private val roundings = MutableStateFlow(CalculationStrategies.defaultRounding)
    private var builtRows = 0

    private val fakeDataBuilder = object : ExamTableDataBuilder {
        override fun buildRows(
            gradeScale: GradeScale,
            options: TableExportOptions,
            totalPoints: Double,
            rounding: ResultRounding,
        ): List<ExamTableRow> {
            builtRows++
            val sorted = if (options.sortDescending) {
                gradeScale.grades.sortedByDescending { it.percentage }
            } else {
                gradeScale.grades.sortedBy { it.percentage }
            }
            return sorted.map { g ->
                ExamTableRow(
                    gradeName = g.namedGrade,
                    minPointsText = rounding.neededPointsText(g.percentage * totalPoints, totalPoints, gradeScale),
                    maxPointsText = rounding.neededPointsText(totalPoints, totalPoints, gradeScale),
                    minPercentage = g.percentage * 100.0,
                    maxPercentage = 100.0,
                )
            }
        }
    }

    private val fakeHtmlFormatter = object : GradeScaleTableHtmlFormatter {
        override fun format(rows: List<ExamTableRow>, options: TableExportOptions, headers: TableHeaders, decimalSeparator: Char): String =
            "<table data-separator=\"$decimalSeparator\"><tr><th>${headers.gradeTitle}</th><th>${headers.pointsTitle}</th></tr></table>"
    }

    private val fakeTsvFormatter = object : GradeScaleTableTsvFormatter {
        override fun format(rows: List<ExamTableRow>, options: TableExportOptions, headers: TableHeaders, decimalSeparator: Char): String =
            buildString {
                lastTsvSeparator = decimalSeparator
                append(headers.gradeTitle).append('\t').append(headers.pointsTitle).append('\n')
                rows.forEach { row -> append(row.gradeName).append('\t').append(row.minPointsText).append('\n') }
            }.trimEnd('\n')
    }

    private val savedFiles = mutableListOf<ExportFile>()
    private var saveResult: ExportSaveResult = ExportSaveResult.Saved(SavedPlace.Chosen)

    /** Holds the dialog of the system open until it completes. */
    private var saveGate: CompletableDeferred<Unit>? = null

    private val fileSaver = object : ExportFileSaver {
        override suspend fun save(file: ExportFile): ExportSaveResult {
            savedFiles += file
            saveGate?.await()
            return saveResult
        }
    }

    private val savedTables = mutableListOf<SheetTable>()

    private val workbooks = object : WorkbookWriter {
        override fun write(table: SheetTable, name: String): ExportFile {
            savedTables += table
            return ExportFile("$name.xlsx", "application/x-test", ByteArray(0))
        }
    }

    private fun TestScope.createUIModel(
        clipboardExporter: TableClipboardExporter = mockClipboardExporter,
        showSnackbar: ShowSnackbarUseCase = mockShowSnackbarUseCase,
    ): ExportExamTableUIModel {
        return ExportExamTableUIModel(
            stateProducer = TestStateProducer(backgroundScope),
            examTableDataBuilder = fakeDataBuilder,
            htmlFormatter = fakeHtmlFormatter,
            tsvFormatter = fakeTsvFormatter,
            tableClipboardExporter = clipboardExporter,
            showSnackbarUseCase = showSnackbar,
            examTableSaver = ExamTableSaver(workbooks, fileSaver, showSnackbar),
            getResultRoundingUseCase = { roundings },
        )
    }

    @BeforeTest
    fun setup() {
        lastCopiedHtml = null
        lastCopiedText = null
        copyResult = true
        lastSnackbarMessage = null
    }

    @Test
    fun state_updatesWhenGradeScaleAndPointsSet() = runTest {
        val model = createUIModel()
        model.uiState.test {
            val initial = awaitItem()
            assertFalse(initial.hasScale)

            model.sendCommand(ExportExamTableUIEvent.SetGradeScale(testScale))
            model.sendCommand(ExportExamTableUIEvent.SetTotalPoints(50.0))

            val updated = awaitItem()
            assertTrue(updated.hasScale)
            assertEquals("Physics Test", updated.scaleName)
            assertEquals(50.0, updated.totalPoints)
            assertEquals(3, updated.rows.size)
        }
    }

    @Test
    fun state_togglesOptionsCorrectly() = runTest {
        val model = createUIModel()
        model.sendCommand(ExportExamTableUIEvent.SetGradeScale(testScale))

        model.uiState.test {
            awaitItem()

            model.sendCommand(ExportExamTableUIEvent.ToggleIncludePercentage)
            val noPercentage = awaitItem()
            assertFalse(noPercentage.includePercentage)

            model.sendCommand(ExportExamTableUIEvent.ToggleShowAsRange)
            val withRange = awaitItem()
            assertTrue(withRange.showAsRange)

            model.sendCommand(ExportExamTableUIEvent.ToggleSortDescending)
            val ascending = awaitItem()
            assertFalse(ascending.sortDescending)
            assertEquals("6", ascending.rows.first().gradeName)
        }
    }

    @Test
    fun copyWordTable_callsExporterAndShowsSuccessSnackbar() = runTest {
        val model = createUIModel()
        model.sendCommand(ExportExamTableUIEvent.SetGradeScale(testScale))
        model.sendCommand(ExportExamTableUIEvent.SetTotalPoints(30.0))
        model.sendCommand(ExportExamTableUIEvent.SetHeaders(TableHeaders("Nota", "Puntos", "%")))

        model.uiState.test {
            awaitItem()

            model.sendCommand(ExportExamTableUIEvent.CopyWordTable(','))
            testScheduler.advanceUntilIdle()

            val state = awaitItem()
            assertTrue(state.isDelivered)
            assertTrue(lastCopiedHtml?.contains("<table") == true)
            assertTrue(lastCopiedHtml?.contains("Nota") == true)
            assertTrue(lastCopiedHtml?.contains("data-separator=\",\"") == true)
            assertEquals(',', lastTsvSeparator)
            assertEquals(Res.string.gradescale_export_success_table_copied, lastSnackbarMessage)
        }
    }

    @Test
    fun copyWordTable_handlesFailureGracefully() = runTest {
        copyResult = false
        val model = createUIModel()
        model.sendCommand(ExportExamTableUIEvent.SetGradeScale(testScale))

        model.sendCommand(ExportExamTableUIEvent.CopyWordTable(','))
        testScheduler.advanceUntilIdle()
        kotlinx.coroutines.yield()
        testScheduler.advanceUntilIdle()

        assertEquals(Res.string.gradescale_export_error_copying, lastSnackbarMessage)
    }

    @Test
    fun copyTsvTable_callsExporterAndShowsSuccessSnackbar() = runTest {
        val model = createUIModel()
        model.sendCommand(ExportExamTableUIEvent.SetGradeScale(testScale))
        model.sendCommand(ExportExamTableUIEvent.SetTotalPoints(30.0))

        model.uiState.test {
            awaitItem()

            model.sendCommand(ExportExamTableUIEvent.CopyTsvTable(','))
            testScheduler.advanceUntilIdle()

            val state = awaitItem()
            assertTrue(state.isDelivered)
            assertEquals("", lastCopiedHtml)
            assertTrue(lastCopiedText?.contains("Grade\tPoints") == true)
            assertEquals(',', lastTsvSeparator)
            assertEquals(Res.string.gradescale_export_success_text_copied, lastSnackbarMessage)
        }
    }

    @Test
    fun dismissHandled_resetsCopiedDismissFlag() = runTest {
        val model = createUIModel()
        model.sendCommand(ExportExamTableUIEvent.SetGradeScale(testScale))

        model.uiState.test {
            awaitItem()

            model.sendCommand(ExportExamTableUIEvent.CopyWordTable(','))
            testScheduler.advanceUntilIdle()
            val stateAfterCopy = awaitItem()
            assertTrue(stateAfterCopy.isDelivered)

            model.sendCommand(ExportExamTableUIEvent.DismissHandled)
            val stateAfterReset = awaitItem()
            assertFalse(stateAfterReset.isDelivered)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun setTotalPoints_ignoresNonFiniteValues() = runTest {
        val model = createUIModel()
        model.sendCommand(ExportExamTableUIEvent.SetGradeScale(testScale))
        model.sendCommand(ExportExamTableUIEvent.SetTotalPoints(40.0))

        model.uiState.test {
            val loaded = awaitItem()
            assertEquals(40.0, loaded.totalPoints)

            model.sendCommand(ExportExamTableUIEvent.SetTotalPoints(Double.POSITIVE_INFINITY))
            model.sendCommand(ExportExamTableUIEvent.SetTotalPoints(Double.NEGATIVE_INFINITY))
            model.sendCommand(ExportExamTableUIEvent.SetTotalPoints(Double.NaN))
            testScheduler.runCurrent()
            expectNoEvents()
            assertEquals(40.0, model.uiState.value.totalPoints)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun copyWordTableAndTsv_dismissImmediatelyWhileSnackbarSuspends_andCopyTheRowsShown() = runTest {
        var snackbarDeferred = CompletableDeferred<ShowSnackbarUseCase.SnackbarResult>()
        val suspendingSnackbar = ShowSnackbarUseCase { message, _, _ ->
            lastSnackbarMessage = message
            snackbarDeferred.await()
        }
        val model = createUIModel(showSnackbar = suspendingSnackbar)

        model.uiState.test {
            awaitItem()
            model.sendCommand(ExportExamTableUIEvent.SetGradeScale(testScale))
            testScheduler.runCurrent()
            expectMostRecentItem()

            model.sendCommand(ExportExamTableUIEvent.ToggleSortDescending)
            testScheduler.runCurrent()
            model.sendCommand(ExportExamTableUIEvent.CopyTsvTable(','))
            testScheduler.runCurrent()

            val tsvState = expectMostRecentItem()
            assertTrue(tsvState.isDelivered)
            assertEquals(Res.string.gradescale_export_success_text_copied, lastSnackbarMessage)
            val dataLines = lastCopiedText?.lines()?.drop(1).orEmpty()
            assertEquals("6", dataLines.first().substringBefore('\t'))

            snackbarDeferred.complete(ShowSnackbarUseCase.SnackbarResult.Dismissed)
            testScheduler.runCurrent()
            model.sendCommand(ExportExamTableUIEvent.DismissHandled)
            testScheduler.runCurrent()
            expectMostRecentItem()

            snackbarDeferred = CompletableDeferred()
            model.sendCommand(ExportExamTableUIEvent.ToggleSortDescending)
            testScheduler.runCurrent()
            model.sendCommand(ExportExamTableUIEvent.CopyWordTable(','))
            testScheduler.runCurrent()

            val wordState = expectMostRecentItem()
            assertTrue(wordState.isDelivered)
            assertEquals(Res.string.gradescale_export_success_table_copied, lastSnackbarMessage)
            val wordLines = lastCopiedText?.lines()?.drop(1).orEmpty()
            assertEquals("1", wordLines.first().substringBefore('\t'))

            snackbarDeferred.complete(ShowSnackbarUseCase.SnackbarResult.Dismissed)
            testScheduler.runCurrent()
            cancelAndIgnoreRemainingEvents()
        }
    }

    private val save = ExportExamTableUIEvent.SaveFile("scale", decimalSeparator = ',')

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun TestScope.savingModel(showSnackbar: ShowSnackbarUseCase = mockShowSnackbarUseCase): ExportExamTableUIModel {
        val model = createUIModel(showSnackbar = showSnackbar)
        model.uiState.launchIn(backgroundScope)
        model.sendCommand(ExportExamTableUIEvent.SetGradeScale(testScale))
        model.sendCommand(ExportExamTableUIEvent.ToggleIncludePercentage)
        model.sendCommand(ExportExamTableUIEvent.ToggleSortDescending)
        runCurrent()
        model.sendCommand(save)
        runCurrent()
        return model
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun saveFile_savesWhatThePreviewShows_andClosesBeforeTheMessageIsGone() = runTest {
        val model = savingModel(
            showSnackbar = { message, _, _ ->
                lastSnackbarMessage = message
                awaitCancellation()
            },
        )

        assertEquals(listOf("scale.xlsx"), savedFiles.map { it.name })
        val table = savedTables.single()
        assertEquals(2, table.header.size)
        assertEquals(listOf("6", "2", "1").map(TableCell::Grade), table.rows.map { it.first() })
        assertTrue(model.uiState.value.isDelivered)
        assertEquals(Res.string.export_saved, lastSnackbarMessage)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun saveFile_writesARangeWithTheSeparatorOfTheDevice() = runTest {
        val model = savingModel()

        model.sendCommand(ExportExamTableUIEvent.ToggleShowAsRange)
        runCurrent()
        model.sendCommand(save)
        runCurrent()
        model.sendCommand(ExportExamTableUIEvent.SetTotalPoints(25.0))
        runCurrent()
        model.sendCommand(save)
        runCurrent()

        assertEquals(TableCell.Number("0", isMinimum = true), savedTables.first().rows.first()[1])
        assertEquals(TableCell.Text("18,75 – 25"), savedTables.last().rows[1][1])
    }

    @Test
    fun saveFile_claimsNoMoreThanThePlatformKnows() = runTest {
        saveResult = ExportSaveResult.Saved(SavedPlace.Downloads)
        savingModel()
        assertEquals(Res.string.export_download_started, lastSnackbarMessage)
        assertEquals(ShowSnackbarUseCase.SnackbarDuration.Long, lastSnackbarDuration, "The hint takes longer to read")

        saveResult = ExportSaveResult.Saved(SavedPlace.Chosen)
        savingModel()
        assertEquals(Res.string.export_saved, lastSnackbarMessage)
        assertEquals(null, lastSnackbarDuration)

        lastSnackbarMessage = null
        saveResult = ExportSaveResult.Saved(SavedPlace.Shared)
        assertTrue(savingModel().uiState.value.isDelivered)
        assertEquals(null, lastSnackbarMessage)
    }

    @Test
    fun saveFile_cancelled_staysOpenAndSaysNothing() = runTest {
        saveResult = ExportSaveResult.Stopped(ExportSaveStop.Cancelled)
        val state = savingModel().uiState.value

        assertFalse(state.isDelivered)
        assertEquals(null, state.saveFailure)
        assertTrue(state.canExport)
        assertEquals(null, lastSnackbarMessage)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun saveFile_failed_isToldInTheDialogUntilTheNextTry() = runTest {
        val stopped = ExportSaveResult.Stopped(ExportSaveStop.NoSpace)
        saveResult = stopped
        val model = savingModel()
        assertEquals(stopped, model.uiState.value.saveFailure)
        assertFalse(model.uiState.value.isDelivered)

        saveResult = ExportSaveResult.Saved(SavedPlace.Chosen)
        model.sendCommand(save)
        runCurrent()

        assertEquals(null, model.uiState.value.saveFailure)
        assertTrue(model.uiState.value.isDelivered)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun saveFile_twice_savesOnce() = runTest {
        val gate = CompletableDeferred<Unit>().also { saveGate = it }
        val model = savingModel()
        assertFalse(model.uiState.value.canExport)

        model.sendCommand(save)
        gate.complete(Unit)
        runCurrent()

        assertEquals(1, savedFiles.size)
        assertTrue(model.uiState.value.canExport)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun theSettingChangedInTheOpenDialog_savesAndCopiesTheRowsOfThePreview() = runTest {
        val model = createUIModel()
        model.sendCommand(ExportExamTableUIEvent.SetGradeScale(testScale))
        model.sendCommand(ExportExamTableUIEvent.SetTotalPoints(27.0))
        runCurrent()
        fun preview() = model.uiState.value.rows.map { it.minPointsText }
        assertEquals(listOf("24.3", "20.25", "0"), preview())

        roundings.value = CalculationStrategies.resultRounding(CalculationSettings(decimals = ShownDecimals.Whole))
        runCurrent()
        assertEquals(listOf("25", "21", "0"), preview())

        val builtForThePreview = builtRows
        model.sendCommand(save)
        model.sendCommand(ExportExamTableUIEvent.CopyTsvTable('.'))
        // Too late for what is on its way: the teacher saved and copied what was shown.
        roundings.value = CalculationStrategies.defaultRounding
        assertEquals(builtForThePreview, builtRows)
        runCurrent()

        assertEquals(listOf("25", "21", "0"), savedTables.single().rows.map { (it[1] as TableCell.Number).value })
        assertEquals(listOf("25", "21", "0"), lastCopiedText?.lines()?.drop(1)?.map { it.substringAfter('\t') })
        assertEquals(listOf("24.3", "20.25", "0"), preview())
    }

    @Test
    fun saveFile_withoutAScale_doesNothing() = runTest {
        val model = createUIModel()
        model.sendCommand(save)
        testScheduler.advanceUntilIdle()

        assertEquals(emptyList(), savedFiles)
    }
}
