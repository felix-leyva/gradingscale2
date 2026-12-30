package de.felixlf.gradingscale2.features.weightedgradecalculator.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.gradescale_list_empty_title
import de.felixlf.gradingscale2.core.ui.resources.weighted_calculator_no_grade_scales_desc
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.EmptyStateContent
import de.felixlf.gradingscale2.uicomponents.SettingsButton
import org.jetbrains.compose.resources.stringResource

/**
 * Without a scale the entries have no grade names, so they are not shown; the text says that they are not lost. The gear
 * stands above the text and not over it, because the text scrolls where it does not fit.
 */
@Composable
internal fun NoGradeScalesPlaceholder(onOpenSettings: (() -> Unit)?, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxSize()) {
        onOpenSettings?.let {
            SettingsButton(onClick = it, modifier = Modifier.align(Alignment.End).padding(top = 16.dp, end = 16.dp))
        }
        EmptyStateContent(
            icon = Icons.Default.Calculate,
            title = stringResource(Res.string.gradescale_list_empty_title),
            description = stringResource(Res.string.weighted_calculator_no_grade_scales_desc),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun NoGradeScalesPlaceholderPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) { NoGradeScalesPlaceholder(onOpenSettings = {}) }
}

@Preview(widthDp = 360, heightDp = 480)
@Composable
private fun NoGradeScalesPlaceholderLightPreview() = NoGradeScalesPlaceholderPreview(darkTheme = false)

@Preview(widthDp = 360, heightDp = 480)
@Composable
private fun NoGradeScalesPlaceholderDarkPreview() = NoGradeScalesPlaceholderPreview(darkTheme = true)
