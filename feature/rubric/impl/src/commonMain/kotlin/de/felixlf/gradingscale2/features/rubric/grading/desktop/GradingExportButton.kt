package de.felixlf.gradingscale2.features.rubric.grading.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_export
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_export_unavailable
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** OQ-1: in the board's place but disabled, with a tooltip and description saying why, so no control pretends to work. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GradingExportButton(modifier: Modifier = Modifier) {
    val unavailable = stringResource(Res.string.rubric_grading_desktop_export_unavailable)
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
        tooltip = { PlainTooltip { Text(unavailable) } },
        state = rememberTooltipState(),
        modifier = modifier,
    ) {
        Button(
            onClick = {},
            enabled = false,
            contentPadding = PaddingValues(start = 14.dp, end = 20.dp),
            modifier = Modifier.semantics { contentDescription = unavailable },
        ) {
            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(
                text = stringResource(Res.string.rubric_grading_desktop_export),
                style = desktopTextStyle(14, 20, FontWeight.Medium),
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

@Composable
private fun GradingExportButtonPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Box(modifier = Modifier.background(MaterialTheme.colorScheme.background).padding(16.dp)) {
        GradingExportButton()
    }
}

@Preview
@Composable
private fun GradingExportButtonLightPreview() = GradingExportButtonPreview(darkTheme = false)

@Preview
@Composable
private fun GradingExportButtonDarkPreview() = GradingExportButtonPreview(darkTheme = true)
