package de.felixlf.gradingscale2.export.ownbutton

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.data_export_title
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** In the title of a list. Without words, which would crowd the title of a small phone. */
@Composable
internal fun ExportTitleButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier.size(48.dp)) {
        Icon(Icons.Outlined.TableChart, contentDescription = stringResource(Res.string.data_export_title))
    }
}

@Preview
@Composable
private fun ExportTitleButtonPreview() = AppTheme(darkTheme = false) {
    Surface { ExportTitleButton(onClick = {}) }
}
