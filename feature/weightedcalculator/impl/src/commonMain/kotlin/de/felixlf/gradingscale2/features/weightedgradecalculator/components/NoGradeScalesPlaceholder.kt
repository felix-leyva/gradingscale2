package de.felixlf.gradingscale2.features.weightedgradecalculator.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.gradescale_list_empty_title
import de.felixlf.gradingscale2.core.ui.resources.weighted_calculator_no_grade_scales_desc
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.EmptyStateContent
import org.jetbrains.compose.resources.stringResource

/** Without a scale the entries have no grade names, so they are not shown; the text says that they are not lost. */
@Composable
internal fun NoGradeScalesPlaceholder(modifier: Modifier = Modifier) {
    EmptyStateContent(
        icon = Icons.Default.Calculate,
        title = stringResource(Res.string.gradescale_list_empty_title),
        description = stringResource(Res.string.weighted_calculator_no_grade_scales_desc),
        modifier = modifier,
    )
}

@Composable
private fun NoGradeScalesPlaceholderPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) { NoGradeScalesPlaceholder() }
}

@Preview(widthDp = 360, heightDp = 480)
@Composable
private fun NoGradeScalesPlaceholderLightPreview() = NoGradeScalesPlaceholderPreview(darkTheme = false)

@Preview(widthDp = 360, heightDp = 480)
@Composable
private fun NoGradeScalesPlaceholderDarkPreview() = NoGradeScalesPlaceholderPreview(darkTheme = true)
