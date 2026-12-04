package de.felixlf.gradingscale2.theme.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors

/**
 * Circular colour swatch with an outline border for comparing criterion and sub-criterion tints.
 */
@Composable
internal fun TintSwatch(
    color: Color,
    outline: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, outline, CircleShape),
    )
}

@Preview
@Composable
private fun TintSwatchLightPreview() = AppTheme(darkTheme = false) {
    TintSwatch(
        color = MaterialTheme.rubricColors.criterionColor(0),
        outline = MaterialTheme.colorScheme.outlineVariant,
    )
}

@Preview
@Composable
private fun TintSwatchDarkPreview() = AppTheme(darkTheme = true) {
    TintSwatch(
        color = MaterialTheme.rubricColors.criterionColor(0),
        outline = MaterialTheme.colorScheme.outlineVariant,
    )
}
