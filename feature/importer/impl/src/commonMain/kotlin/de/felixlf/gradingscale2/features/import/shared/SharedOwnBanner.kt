package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.shared_full_months
import de.felixlf.gradingscale2.core.ui.resources.shared_own_body
import de.felixlf.gradingscale2.core.ui.resources.shared_own_body_dated
import de.felixlf.gradingscale2.core.ui.resources.shared_own_title
import de.felixlf.gradingscale2.entities.features.shared.OwnCopy
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

/** The previewed item is on the device already; importing again stays possible. */
@Composable
internal fun SharedOwnBanner(own: OwnCopy, modifier: Modifier = Modifier) {
    val months = stringArrayResource(Res.array.shared_full_months)
    // The months load a frame late on web.
    val date = own.importedAt?.takeIf { months.isNotEmpty() }?.let { dayMonthAndYear(it, months) }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.semantics(mergeDescendants = true) {}.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Rounded.Check, contentDescription = null)
            Column {
                Text(text = stringResource(Res.string.shared_own_title), style = MaterialTheme.typography.titleMedium)
                Text(
                    text = date?.let { stringResource(Res.string.shared_own_body_dated, it) }
                        ?: stringResource(Res.string.shared_own_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun SharedOwnBannerPreview() = AppTheme(darkTheme = false) { SharedOwnBanner(OwnCopy("r", 1_797_000_000_000)) }

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun SharedOwnBannerLargeTextPreview() = AppTheme(darkTheme = true) { SharedOwnBanner(OwnCopy("r", importedAt = null)) }
