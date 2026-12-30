package de.felixlf.gradingscale2.features.account.signin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme

/**
 * An outlined button with a border and label strong enough not to read as disabled, which the Material defaults do.
 * [contentColor] is the accent for an action, or the text colour for one choice among equals. [iconTint] is
 * [Color.Unspecified] for a logo that must keep its colours.
 */
@Composable
internal fun SecondaryButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    contentColor: Color = MaterialTheme.colorScheme.primary,
    icon: Painter? = null,
    iconTint: Color? = null,
    isBusy: Boolean = false,
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    val colors = MaterialTheme.colorScheme
    OutlinedButton(
        onClick = onClick,
        enabled = enabled && !isBusy,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = contentColor),
        border = BorderStroke(1.dp, if (enabled && !isBusy) colors.outline else colors.onSurface.copy(alpha = DISABLED_BORDER_ALPHA)),
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        if (isBusy) {
            WorkingIndicator()
        } else {
            icon?.let {
                Icon(
                    painter = it,
                    contentDescription = null,
                    tint = iconTint ?: LocalContentColor.current,
                    modifier = Modifier.size(ButtonDefaults.IconSize),
                )
                Spacer(modifier = Modifier.width(ButtonDefaults.IconSpacing))
            }
            Text(text = text, textAlign = TextAlign.Center)
        }
    }
}

private const val DISABLED_BORDER_ALPHA = 0.12f

@Preview(widthDp = 390)
@Composable
private fun SecondaryButtonPreview() = AppTheme(darkTheme = false) {
    Surface { SecondaryButton(text = "Send it again", enabled = true, onClick = {}) }
}
