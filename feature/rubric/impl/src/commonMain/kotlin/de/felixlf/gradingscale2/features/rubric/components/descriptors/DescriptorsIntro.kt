package de.felixlf.gradingscale2.features.rubric.components.descriptors

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_descriptors_title
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_descriptors_help_desktop_grade
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_descriptors_help_desktop_level
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_descriptors_help_phone_grade
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_descriptors_help_phone_level
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** "Level descriptors" and how to write them: in the cells of the table, or after a tap on a criterion of the list. */
@Composable
internal fun DescriptorsIntro(isTable: Boolean, isGradeMode: Boolean, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(Res.string.rubric_descriptors_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = stringResource(helpRes(isTable = isTable, isGradeMode = isGradeMode)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun helpRes(isTable: Boolean, isGradeMode: Boolean) = when {
    isTable && isGradeMode -> Res.string.rubric_wizard_descriptors_help_desktop_grade
    isTable -> Res.string.rubric_wizard_descriptors_help_desktop_level
    isGradeMode -> Res.string.rubric_wizard_descriptors_help_phone_grade
    else -> Res.string.rubric_wizard_descriptors_help_phone_level
}

@Preview(widthDp = 548)
@Composable
private fun DescriptorsIntroPreview() = AppTheme {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        DescriptorsIntro(isTable = true, isGradeMode = true)
        DescriptorsIntro(isTable = false, isGradeMode = false)
    }
}
