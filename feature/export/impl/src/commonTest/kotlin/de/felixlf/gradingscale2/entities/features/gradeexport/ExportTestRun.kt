package de.felixlf.gradingscale2.entities.features.gradeexport

import arrow.core.Either
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.export.DataExportError
import de.felixlf.gradingscale2.entities.features.export.EvaluationGrades
import de.felixlf.gradingscale2.entities.features.export.ExportFile
import de.felixlf.gradingscale2.entities.features.export.ExportFileSaver
import de.felixlf.gradingscale2.entities.features.export.ExportSaveResult
import de.felixlf.gradingscale2.entities.features.export.SavedPlace
import de.felixlf.gradingscale2.entities.features.export.SheetTable
import de.felixlf.gradingscale2.entities.features.export.SheetTableFormatter
import de.felixlf.gradingscale2.entities.features.export.TableClipboardExporter
import de.felixlf.gradingscale2.entities.features.export.WorkbookWriter
import de.felixlf.gradingscale2.entities.features.gradeexport.GradesFixtures.lines
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.uimodel.UiText
import de.felixlf.gradingscale2.entities.usecases.GetEvaluationGradesUseCase
import de.felixlf.gradingscale2.entities.usecases.ShowTextSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.ClassDetails
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow

/** The stored data, the dialogs and the clipboard of one window. */
internal class ExportTestRun {
    var stored: Either<DataExportError, List<EvaluationGrades>> = emptyList<EvaluationGrades>().right()

    /** The ids of each read. */
    val reads = mutableListOf<List<String>>()
    var readGate: CompletableDeferred<Unit>? = null
    val classDetails = MutableSharedFlow<ClassDetails?>(replay = 1)

    val roundings = MutableStateFlow(CalculationStrategies.defaultRounding)

    val savedFiles = mutableListOf<ExportFile>()
    var saveResult: ExportSaveResult = ExportSaveResult.Saved(SavedPlace.Chosen)

    /** Holds the dialog open until it completes. */
    var saveGate: CompletableDeferred<Unit>? = null

    /** HTML and plain text of each copy. */
    val copies = mutableListOf<List<String>>()
    var canCopy = true
    val messages = mutableListOf<String>()

    /** Those of [messages] which stay longer. */
    val longMessages = mutableListOf<String>()

    private val showSnackbar = object : ShowTextSnackbarUseCase {
        override fun invoke(message: UiText, onUndo: (suspend () -> Unit)?) {
            messages += (message as UiText.Dynamic).value
        }

        override fun showLong(message: UiText) {
            invoke(message, onUndo = null)
            longMessages += (message as UiText.Dynamic).value
        }
    }

    private val formatter = object : SheetTableFormatter {
        override fun html(table: SheetTable, decimalSeparator: Char) = "html $decimalSeparator ${table.lines()}"

        override fun tsv(table: SheetTable, decimalSeparator: Char) = "tsv $decimalSeparator ${table.lines()}"
    }

    /** Writes the cells as text, so that a test reads what went into a file. */
    private val workbooks = object : WorkbookWriter {
        override fun write(table: SheetTable, name: String) =
            ExportFile("$name.xlsx", "application/x-test", "book ${table.lines()}".encodeToByteArray())
    }

    private val saver = object : ExportFileSaver {
        override suspend fun save(file: ExportFile): ExportSaveResult {
            savedFiles += file
            saveGate?.await()
            return saveResult
        }
    }

    private val clipboard = object : TableClipboardExporter {
        override suspend fun copyTableToClipboard(html: String, plainText: String): Boolean {
            copies += listOf(html, plainText)
            return canCopy
        }
    }

    private val exportTexts = object : TableExportTexts {
        override val fileSaved = UiText.Dynamic("saved")
        override val downloadStarted = UiText.Dynamic("downloading")
        override val tableCopied = UiText.Dynamic("copied")
    }

    private val getEvaluationGrades = GetEvaluationGradesUseCase { ids ->
        reads += ids
        readGate?.await()
        stored.map { evaluations -> evaluations.filter { it.evaluationId in ids }.toImmutableList() }
    }

    val delivery = TableDelivery(
        workbooks = workbooks,
        formatter = formatter,
        saver = saver,
        clipboard = clipboard,
        showSnackbar = showSnackbar,
        texts = exportTexts,
    )

    fun evaluationUIModel(scope: CoroutineScope) = EvaluationExportUIModelImpl(scope, getEvaluationGrades, { roundings }, delivery)

    fun classUIModel(scope: CoroutineScope) = ClassExportUIModelImpl(scope, { classDetails }, getEvaluationGrades, { roundings }, delivery)
}
