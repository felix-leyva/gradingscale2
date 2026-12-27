package de.felixlf.gradingscale2.entities.features.dataexport

import de.felixlf.gradingscale2.entities.features.export.ExportFile
import de.felixlf.gradingscale2.entities.features.export.ExportFileSaver
import de.felixlf.gradingscale2.entities.features.export.ExportSaveResult
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import kotlinx.collections.immutable.toImmutableList

/** One press of "Export" or "Try again", from reading the data to the step which tells the outcome. */
internal class ExportAttempt(
    private val buildFiles: ExportFilesBuilder,
    private val saver: ExportFileSaver,
) {
    suspend operator fun invoke(chosen: Set<ExportKind>, earlier: SavedFiles, command: ExportCommand.Export): ExportStep {
        val open = ExportKind.entries.filter { it in chosen && it !in earlier.kinds }
        val files = buildFiles(open, command)
        if (files.isEmpty()) return ExportStep.Failed(ExportFailure.ReadFailed, open.toImmutableList(), earlier)
        val result = saver.save(files.values.toImmutableList())
        return stepOf(result, earlier.plus(files.savedIn(result), result.place), open, allWereRead = files.size == open.size)
    }

    private fun stepOf(result: ExportSaveResult, saved: SavedFiles, open: List<ExportKind>, allWereRead: Boolean): ExportStep {
        val notSaved = open.filterNot { it in saved.kinds }.toImmutableList()
        val failure = failureOf(result.stop, allWereRead)
        return when {
            failure != null -> ExportStep.Failed(failure, notSaved, saved, result.isOlderFileIncomplete)
            saved.files.isEmpty() -> ExportStep.Form
            else -> ExportStep.Saved(saved, notSaved)
        }
    }

    /**
     * A failed save goes before a failed read, because its reason (space, permission) is one the teacher can act on. A
     * failed read goes before a cancel, which alone is no error: it would otherwise be told nowhere.
     */
    private fun failureOf(stop: ExportSaveStop?, allWereRead: Boolean): ExportFailure? = when (stop) {
        ExportSaveStop.NoSpace -> ExportFailure.NoSpace
        ExportSaveStop.NoPermission -> ExportFailure.NoPermission
        ExportSaveStop.Failed -> ExportFailure.Other
        ExportSaveStop.Cancelled, null -> ExportFailure.ReadFailed.takeUnless { allWereRead }
    }

    private fun Map<ExportKind, ExportFile>.savedIn(result: ExportSaveResult): List<SavedFile> = entries.mapNotNull { (kind, file) ->
        result.saved.firstOrNull { it.mimeType == file.mimeType }?.let { SavedFile(kind, it.name) }
    }
}
