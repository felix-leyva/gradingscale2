package de.felixlf.gradingscale2.features.list.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.gradescale_list_dialog_delete_cannot_tell
import de.felixlf.gradingscale2.core.ui.resources.gradescale_list_dialog_delete_checking
import de.felixlf.gradingscale2.core.ui.resources.gradescale_list_dialog_delete_message
import de.felixlf.gradingscale2.core.ui.resources.gradescale_list_dialog_delete_other_scale_needed
import de.felixlf.gradingscale2.core.ui.resources.gradescale_list_dialog_delete_question
import de.felixlf.gradingscale2.core.ui.resources.gradescale_list_dialog_delete_restore_needed
import de.felixlf.gradingscale2.entities.features.list.deletegradescaledialog.DeleteGradeScaleUIState
import de.felixlf.gradingscale2.entities.usecases.rubric.RubricsUsingScale
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * What the deletion hides, by name. "Cannot be undone" only where no graded rubric is on the scale: one with a
 * level per grade keeps what is needed to restore the scale. One with own levels keeps nothing, so it is only told what
 * always works: another scale.
 */
@Composable
internal fun DeleteGradeScaleMessage(uiState: DeleteGradeScaleUIState, modifier: Modifier = Modifier) = Column(
    modifier = modifier.verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(12.dp),
) {
    if (uiState is DeleteGradeScaleUIState.Known && !uiState.hidesResults) {
        MessageText(stringResource(Res.string.gradescale_list_dialog_delete_message))
        return@Column
    }
    MessageText(stringResource(Res.string.gradescale_list_dialog_delete_question))
    when (uiState) {
        DeleteGradeScaleUIState.Loading -> MessageText(stringResource(Res.string.gradescale_list_dialog_delete_checking))
        DeleteGradeScaleUIState.CannotTell -> MessageText(stringResource(Res.string.gradescale_list_dialog_delete_cannot_tell))
        is DeleteGradeScaleUIState.Known -> {
            RubricNames(Res.plurals.gradescale_list_dialog_delete_restore_needed, uiState.rubrics.withLevelsOfScale)
            RubricNames(Res.plurals.gradescale_list_dialog_delete_other_scale_needed, uiState.rubrics.withOwnLevels)
        }
    }
}

@Composable
private fun MessageText(text: String) = Text(text = text, style = MaterialTheme.typography.bodyMedium)

@Composable
private fun RubricNames(introduction: PluralStringResource, names: ImmutableList<String>) {
    if (names.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        MessageText(pluralStringResource(introduction, names.size))
        names.forEach { name ->
            Text(text = nameOrMissing(name.trim()), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun DeleteGradeScaleMessagePreview(darkTheme: Boolean, uiState: DeleteGradeScaleUIState) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        DeleteGradeScaleMessage(uiState = uiState, modifier = Modifier.padding(24.dp))
    }
}

private val rubricsOfBothKinds = DeleteGradeScaleUIState.Known(
    RubricsUsingScale(
        withLevelsOfScale = persistentListOf("Oral exam, year 9", "Group presentation with a long name, year 10"),
        withOwnLevels = persistentListOf("Essay"),
    ),
)

@Preview(widthDp = 312)
@Composable
private fun DeleteGradeScaleMessageNamesLightPreview() = DeleteGradeScaleMessagePreview(darkTheme = false, uiState = rubricsOfBothKinds)

@Preview(widthDp = 312, fontScale = 1.3f)
@Composable
private fun DeleteGradeScaleMessageNamesDarkPreview() = DeleteGradeScaleMessagePreview(darkTheme = true, uiState = rubricsOfBothKinds)

@Preview(widthDp = 312)
@Composable
private fun DeleteGradeScaleMessageCannotTellPreview() =
    DeleteGradeScaleMessagePreview(darkTheme = false, uiState = DeleteGradeScaleUIState.CannotTell)
