package de.felixlf.gradingscale2.features.dataexport

import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.data_export_everything
import de.felixlf.gradingscale2.core.ui.resources.data_export_grades
import de.felixlf.gradingscale2.core.ui.resources.data_export_kind_everything
import de.felixlf.gradingscale2.core.ui.resources.data_export_kind_grades
import de.felixlf.gradingscale2.entities.features.dataexport.ExportKind
import org.jetbrains.compose.resources.StringResource

/** As the form offers the file. */
internal fun fileLabelOf(kind: ExportKind): StringResource = when (kind) {
    ExportKind.Everything -> Res.string.data_export_everything
    ExportKind.Grades -> Res.string.data_export_grades
}

/** One word, under the name of a saved file. */
internal fun kindLabelOf(kind: ExportKind): StringResource = when (kind) {
    ExportKind.Everything -> Res.string.data_export_kind_everything
    ExportKind.Grades -> Res.string.data_export_kind_grades
}
