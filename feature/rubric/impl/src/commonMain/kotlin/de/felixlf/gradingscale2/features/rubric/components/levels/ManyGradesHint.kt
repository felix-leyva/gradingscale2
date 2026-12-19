package de.felixlf.gradingscale2.features.rubric.components.levels

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_many_grades
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_use_custom
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import org.jetbrains.compose.resources.stringResource

/** Amber nudge shown with one-per-grade on scales above Levels.AUTO_CUSTOM_GRADE_THRESHOLD grades (screen 22). */
@Composable
internal fun ManyGradesHint(
    gradeCount: Int,
    onUseCustomLevels: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val rubricColors = MaterialTheme.rubricColors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(rubricColors.warningContainer)
            .padding(start = 16.dp, top = 12.dp, end = 8.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(Res.string.rubric_levels_many_grades, gradeCount),
            style = MaterialTheme.typography.bodyMedium,
            color = rubricColors.onWarningContainer,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onUseCustomLevels, modifier = Modifier.heightIn(min = 40.dp)) {
            Text(
                text = stringResource(Res.string.rubric_levels_use_custom),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                textDecoration = TextDecoration.Underline,
                color = rubricColors.onWarningContainer,
            )
        }
    }
}

@Composable
private fun ManyGradesHintPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        ManyGradesHint(gradeCount = 16, modifier = Modifier.padding(16.dp))
    }
}

@Preview(widthDp = 390)
@Composable
private fun ManyGradesHintLightPreview() = ManyGradesHintPreview(darkTheme = false)

@Preview(widthDp = 390)
@Composable
private fun ManyGradesHintDarkPreview() = ManyGradesHintPreview(darkTheme = true)
