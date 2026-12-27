package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.shared_grades_header
import de.felixlf.gradingscale2.entities.features.shared.SharedGradeRow
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.utils.fractionToPercentText
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

/** The grades of a shared scale with the percentage from which each is given. */
@Composable
internal fun SharedGradeTable(grades: ImmutableList<SharedGradeRow>, modifier: Modifier = Modifier) {
    SharedTable(title = stringResource(Res.string.shared_grades_header), modifier = modifier) {
        grades.forEach { grade ->
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SharedTableRow(label = grade.name, value = "${grade.percentage.fractionToPercentText()}%", isMain = false)
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun SharedGradeTablePreview() = AppTheme(darkTheme = true) { SharedGradeTable(SharedPreviewData.scale.grades) }
