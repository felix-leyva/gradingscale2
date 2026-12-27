package de.felixlf.gradingscale2.features.rubric.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.shared_find_body
import de.felixlf.gradingscale2.core.ui.resources.shared_find_title
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** The way from the teacher's own rubrics to those of others. */
@Composable
internal fun FindSharedCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = muted)
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.shared_find_title), style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(Res.string.shared_find_body), style = MaterialTheme.typography.bodySmall, color = muted)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = muted)
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun FindSharedCardPreview() = AppTheme(darkTheme = false) { FindSharedCard(onClick = {}) }

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun FindSharedCardLargeTextPreview() = AppTheme(darkTheme = true) { FindSharedCard(onClick = {}) }
