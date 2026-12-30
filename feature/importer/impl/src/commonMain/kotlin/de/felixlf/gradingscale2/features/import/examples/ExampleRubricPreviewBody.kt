package de.felixlf.gradingscale2.features.import.examples

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.example_rubric_level_start
import de.felixlf.gradingscale2.core.ui.resources.example_rubric_no_scale
import de.felixlf.gradingscale2.core.ui.resources.example_rubric_scale
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_title
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_percent_value
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_criteria_title
import de.felixlf.gradingscale2.entities.examples.ExampleRubric
import de.felixlf.gradingscale2.entities.features.examples.ExampleScaleState
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.rubric.ExampleRubricNotice
import org.jetbrains.compose.resources.stringResource

/** The scale stands before the long texts, because it is what differs from teacher to teacher. */
@Composable
internal fun ExampleRubricPreviewBody(example: ExampleRubric, scale: ExampleScaleState, modifier: Modifier = Modifier) {
    val typography = MaterialTheme.typography
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Heading(example.name, typography.titleLarge)
        ExampleRubricNotice()
        ScaleLine(scale)
        Heading(stringResource(Res.string.rubric_levels_title), typography.titleMedium)
        Column {
            example.levels.forEach { level ->
                NameAndValue(level.name, stringResource(Res.string.example_rubric_level_start, level.start), typography.bodyMedium)
            }
        }
        Heading(stringResource(Res.string.rubric_wizard_criteria_title), typography.titleMedium)
        example.criteria.forEach { criterion ->
            HorizontalDivider()
            CriterionTexts(criterion, example.levels)
        }
    }
}

@Composable
private fun Heading(text: String, style: TextStyle) = Text(text = text, modifier = Modifier.semantics { heading() }, style = style)

@Composable
private fun ScaleLine(scale: ExampleScaleState) {
    val text = when (scale) {
        ExampleScaleState.Loading -> return
        ExampleScaleState.Missing -> stringResource(Res.string.example_rubric_no_scale)
        is ExampleScaleState.Chosen -> stringResource(Res.string.example_rubric_scale, scale.name)
    }
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (scale == ExampleScaleState.Missing) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun NameAndValue(name: String, value: String, style: TextStyle) {
    Row(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(text = name, modifier = Modifier.weight(1f), style = style)
        Text(text = value, style = style)
    }
}

@Composable
private fun CriterionTexts(criterion: ExampleRubric.Criterion, levels: List<ExampleRubric.Level>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        NameAndValue(
            name = criterion.name,
            value = stringResource(Res.string.rubric_weights_percent_value, criterion.weight),
            style = MaterialTheme.typography.titleSmall,
        )
        levels.zip(criterion.texts).forEach { (level, text) -> LevelText(level.name, text) }
    }
}

@Composable
private fun LevelText(level: String, text: String) {
    Column(Modifier.semantics(mergeDescendants = true) {}) {
        Text(text = level, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Preview(widthDp = 390)
@Composable
private fun ExampleRubricPreviewBodyPreview() = AppTheme(darkTheme = false) {
    Surface { ExampleRubricPreviewBody(ExamplePreviewData.oralPresentation, ExampleScaleState.Missing) }
}
