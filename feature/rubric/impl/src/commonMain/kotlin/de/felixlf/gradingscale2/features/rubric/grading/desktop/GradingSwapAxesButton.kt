package de.felixlf.gradingscale2.features.rubric.grading.desktop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_desktop_swap_axes
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/**
 * Header action "Swap axes" (board outlined pill). Its own FlowRow item, so it can stay on the first line while Export
 * wraps, as on board 08; the caller sends SetAxesSwapped, which the app remembers (OQ-2).
 */
@Composable
internal fun GradingSwapAxesButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
        contentPadding = PaddingValues(start = 12.dp, end = 16.dp),
    ) {
        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(
            text = stringResource(Res.string.rubric_grading_desktop_swap_axes),
            style = desktopTextStyle(14, 20, FontWeight.Medium),
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@Composable
private fun GradingSwapAxesButtonPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    GradingSwapAxesButton(onClick = {}, modifier = Modifier.background(MaterialTheme.colorScheme.background).padding(16.dp))
}

@Preview
@Composable
private fun GradingSwapAxesButtonLightPreview() = GradingSwapAxesButtonPreview(darkTheme = false)

@Preview
@Composable
private fun GradingSwapAxesButtonDarkPreview() = GradingSwapAxesButtonPreview(darkTheme = true)
