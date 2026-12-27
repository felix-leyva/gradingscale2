package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.share_button_cd
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

private const val DISABLED_ALPHA = 0.6f

/** The share icon of the editor's title, on phone and desktop. Nothing without [onShare]. */
@Composable
internal fun ShareRubricButton(onShare: (() -> Unit)?, enabled: Boolean, modifier: Modifier = Modifier) {
    if (onShare == null) return
    val content = LocalContentColor.current
    IconButton(
        onClick = onShare,
        enabled = enabled,
        colors = IconButtonDefaults.iconButtonColors(disabledContentColor = content.copy(alpha = DISABLED_ALPHA)),
        modifier = modifier.size(48.dp),
    ) {
        Icon(Icons.Outlined.IosShare, contentDescription = stringResource(Res.string.share_button_cd))
    }
}

@Preview
@Composable
private fun ShareRubricButtonPreview() = AppTheme(darkTheme = false) {
    Surface { ShareRubricButton(onShare = {}, enabled = true) }
}
