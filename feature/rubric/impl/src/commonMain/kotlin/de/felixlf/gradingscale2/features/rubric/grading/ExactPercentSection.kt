package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_exact_label
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_exact_set
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentCommand
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingLevelSheet
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/**
 * "Or enter an exact percentage" (board lines 123–133): the field, "%", the "Set" pill (disabled until the text
 * parses) and the hint: the explanation, the red "Enter a number from 0 to 100", or "= grade 3".
 */
@Composable
internal fun ExactPercentSection(
    levelSheet: GradingLevelSheet,
    onCommand: (GradeStudentCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().padding(top = 8.dp)) {
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        Column(
            modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(Res.string.rubric_grading_exact_label),
                style = MaterialTheme.typography.titleSmall.merge(
                    TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                key(levelSheet.leaf.criterionId) {
                    ExactPercentField(
                        value = levelSheet.percentText,
                        isError = levelSheet.isInvalid,
                        onValueChange = { onCommand(GradeStudentCommand.SetExactPercentText(it)) },
                        onDone = { onCommand(GradeStudentCommand.ApplyExactPercent) },
                    )
                }
                Text(text = "%", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.weight(1f))
                SetButton(enabled = levelSheet.canApply, onClick = { onCommand(GradeStudentCommand.ApplyExactPercent) })
            }
            Text(
                text = exactHintText(levelSheet),
                style = MaterialTheme.typography.bodySmall.merge(TextStyle(fontSize = 12.sp, lineHeight = 16.sp)),
                color = if (levelSheet.isInvalid) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun SetButton(enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.heightIn(min = 48.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        colors = ButtonDefaults.buttonColors(
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    ) {
        Text(text = stringResource(Res.string.rubric_grading_exact_set))
    }
}

@Composable
private fun ExactPercentSectionPreview(darkTheme: Boolean, percentText: String) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        GradingPreviewData.levelSheet("conj", percentText).levelSheet?.let { ExactPercentSection(levelSheet = it, onCommand = {}) }
    }
}

@Preview(widthDp = 390)
@Composable
private fun ExactPercentSectionEmptyPreview() = ExactPercentSectionPreview(darkTheme = false, percentText = "")

@Preview(widthDp = 390)
@Composable
private fun ExactPercentSectionPreviewValuePreview() = ExactPercentSectionPreview(darkTheme = true, percentText = "72,5")

@Preview(widthDp = 390)
@Composable
private fun ExactPercentSectionInvalidPreview() = ExactPercentSectionPreview(darkTheme = false, percentText = "101")
