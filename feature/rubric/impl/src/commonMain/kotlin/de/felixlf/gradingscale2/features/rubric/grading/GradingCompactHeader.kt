package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentCommand
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIState
import de.felixlf.gradingscale2.features.rubric.components.gradingBackDescription
import de.felixlf.gradingscale2.theme.AppTheme

/**
 * Header of the compact forms: only back and the student menu, so its height is one or two lines of the name whatever
 * the text size. A longer name is cut here, which [onNameCut] reports, so that [GradingContextItem] shows all of it; the
 * student menu and screen readers have all of it too.
 */
@Composable
internal fun GradingCompactHeader(
    uiState: GradeStudentUIState,
    onCommand: (GradeStudentCommand) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onNameCut: (Boolean) -> Unit = {},
) {
    Column(modifier = modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        Row(modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            GradingHeaderIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = gradingBackDescription(uiState.evaluationName),
                enabled = true,
                onClick = onBack,
            )
            GradingHeaderTitle(
                uiState = uiState,
                onClick = { onCommand(GradeStudentCommand.OpenStudentSheet) },
                isCompact = true,
                modifier = Modifier.weight(1f),
                onNameCut = onNameCut,
            )
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun GradingCompactHeaderPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Column {
        listOf("Lena Hoffmann", "Christopher Weissmann", "Maximilian Alexander von Hohenstein-Liebenfels", "").forEach { name ->
            GradingCompactHeader(uiState = GradingPreviewData.lena.copy(studentName = name), onCommand = {}, onBack = {})
        }
    }
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun GradingCompactHeaderLightPreview() = GradingCompactHeaderPreview(darkTheme = false)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun GradingCompactHeaderDarkPreview() = GradingCompactHeaderPreview(darkTheme = true)

@Preview(widthDp = 640)
@Composable
private fun GradingCompactHeaderLowWindowPreview() = GradingCompactHeaderPreview(darkTheme = false)
