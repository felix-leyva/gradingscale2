package de.felixlf.gradingscale2.features.rubric.components.weights

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_close
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_subtitle_desktop
import de.felixlf.gradingscale2.core.ui.resources.rubric_weights_subtitle_phone
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

private val PHONE_CLOSE_SIZE = 44.dp
private val DESKTOP_CLOSE_SIZE = 48.dp

/**
 * Header row for the weights editor displaying the contextual scope title, compact or expanded
 * invariant explanation, and close button.
 */
@Composable
internal fun WeightsEditorHeader(
    scope: WeightsEditorScope,
    isCompact: Boolean,
    modifier: Modifier = Modifier,
    onClose: () -> Unit = {},
) {
    val closeSize = if (isCompact) PHONE_CLOSE_SIZE else DESKTOP_CLOSE_SIZE
    val subtitleRes = if (isCompact) {
        Res.string.rubric_weights_subtitle_phone
    } else {
        Res.string.rubric_weights_subtitle_desktop
    }
    val titleStyle = if (isCompact) {
        MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal)
    } else {
        MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal)
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(if (isCompact) 2.dp else 4.dp),
        ) {
            Text(
                text = weightsEditorTitle(scope),
                style = titleStyle,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(subtitleRes),
                style = if (isCompact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onClose, modifier = Modifier.size(closeSize)) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(Res.string.rubric_weights_close),
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Preview(name = "Header Phone Light")
@Composable
private fun WeightsEditorHeaderPhoneLightPreview() = AppTheme(darkTheme = false) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        WeightsEditorHeader(scope = WeightsEditorScope.MainCriteria, isCompact = true)
    }
}

@Preview(name = "Header Desktop Dark")
@Composable
private fun WeightsEditorHeaderDesktopDarkPreview() = AppTheme(darkTheme = true) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        WeightsEditorHeader(scope = WeightsEditorScope.SubCriteria("Grammar"), isCompact = false)
    }
}
