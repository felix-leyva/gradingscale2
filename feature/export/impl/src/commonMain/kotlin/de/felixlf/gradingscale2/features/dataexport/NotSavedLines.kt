package de.felixlf.gradingscale2.features.dataexport

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.data_export_not_saved
import de.felixlf.gradingscale2.entities.features.dataexport.ExportKind
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/** Names every chosen file which is missing. */
@Composable
internal fun NotSavedLines(notSaved: ImmutableList<ExportKind>) {
    notSaved.forEach { kind ->
        Text(
            text = stringResource(Res.string.data_export_not_saved, stringResource(fileLabelOf(kind))),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun NotSavedLinesPreview() = AppTheme(darkTheme = false) {
    Surface { Column { NotSavedLines(persistentListOf(ExportKind.Everything, ExportKind.Grades)) } }
}
