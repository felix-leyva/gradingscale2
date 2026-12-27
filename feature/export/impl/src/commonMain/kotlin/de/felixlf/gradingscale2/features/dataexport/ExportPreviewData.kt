package de.felixlf.gradingscale2.features.dataexport

import de.felixlf.gradingscale2.entities.features.dataexport.ExportFailure
import de.felixlf.gradingscale2.entities.features.dataexport.ExportKind
import de.felixlf.gradingscale2.entities.features.dataexport.ExportStep
import de.felixlf.gradingscale2.entities.features.dataexport.SavedFile
import de.felixlf.gradingscale2.entities.features.dataexport.SavedFiles
import de.felixlf.gradingscale2.entities.features.export.ExportSummary
import de.felixlf.gradingscale2.entities.features.export.SavedPlace
import kotlinx.collections.immutable.persistentListOf

/** States for previews and renders; the names are those of the boards. */
internal object ExportPreviewData {
    val summary = ExportSummary(rubrics = 3, classes = 3, students = 25, evaluations = 6)
    private val everything = SavedFile(ExportKind.Everything, "gradingscale-2026-12-26.json")
    private val grades = SavedFile(ExportKind.Grades, "gradingscale-grades-2026-12-26.csv")
    private val justEverything = SavedFiles(persistentListOf(everything), SavedPlace.Chosen)

    fun saved(place: SavedPlace) = ExportStep.Saved(SavedFiles(persistentListOf(everything, grades), place), notSaved = persistentListOf())

    val partlySaved = ExportStep.Saved(justEverything, notSaved = persistentListOf(ExportKind.Grades))

    fun failed(reason: ExportFailure) =
        ExportStep.Failed(reason, notSaved = persistentListOf(ExportKind.Everything, ExportKind.Grades), saved = SavedFiles())

    val failedAfterOne = ExportStep.Failed(
        reason = ExportFailure.NoPermission,
        notSaved = persistentListOf(ExportKind.Grades),
        saved = justEverything,
        isOlderFileIncomplete = true,
    )

    /** One file is there, by the words of [place], and the other could not be read. */
    fun failedAfterOne(place: SavedPlace) = ExportStep.Failed(
        reason = ExportFailure.ReadFailed,
        notSaved = persistentListOf(ExportKind.Grades),
        saved = justEverything.copy(place = place),
    )
}
