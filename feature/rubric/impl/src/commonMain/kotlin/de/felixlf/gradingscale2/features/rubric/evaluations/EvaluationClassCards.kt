package de.felixlf.gradingscale2.features.rubric.evaluations

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_new_class
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_class_label
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationClassOption
import de.felixlf.gradingscale2.features.rubric.components.dashedBorder
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

private val NewClassCorner = 12.dp

/** Phone "Class" (board 60): one radio card per class, then the dashed "New class" card. */
@Composable
internal fun EvaluationClassCards(
    options: ImmutableList<EvaluationClassOption>,
    selectedClassId: String?,
    onSelect: (classId: String) -> Unit,
    onNewClass: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = stringResource(Res.string.rubric_evaluation_class_label),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            modifier = Modifier.semantics { heading() },
        )
        if (options.isNotEmpty()) {
            Column(modifier = Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                options.forEach { option ->
                    EvaluationClassCard(option, isSelected = option.classId == selectedClassId, onSelect = { onSelect(option.classId) })
                }
            }
        }
        NewClassCard(onClick = onNewClass)
    }
}

@Composable
private fun NewClassCard(onClick: () -> Unit) {
    val color = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(NewClassCorner))
            .dashedBorder(MaterialTheme.colorScheme.outline, NewClassCorner)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = Icons.Rounded.Add, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        Text(text = stringResource(Res.string.classes_new_class), style = MaterialTheme.typography.labelLarge, color = color)
    }
}

@Composable
private fun EvaluationClassCardsPreview(
    darkTheme: Boolean,
    options: ImmutableList<EvaluationClassOption> = NewEvaluationPreviewData.boardClasses,
) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        EvaluationClassCards(options, selectedClassId = "9b", onSelect = {}, onNewClass = {}, modifier = Modifier.padding(16.dp))
    }
}

@Preview(widthDp = 390)
@Composable
private fun EvaluationClassCardsLightPreview() = EvaluationClassCardsPreview(darkTheme = false)

@Preview(widthDp = 390)
@Composable
private fun EvaluationClassCardsDarkPreview() = EvaluationClassCardsPreview(darkTheme = true)

@Preview(widthDp = 390)
@Composable
private fun EvaluationClassCardsNoClassesPreview() = EvaluationClassCardsPreview(darkTheme = false, options = persistentListOf())

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun EvaluationClassCardsHugeFontPreview() = EvaluationClassCardsPreview(darkTheme = false)
