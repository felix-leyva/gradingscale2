package de.felixlf.gradingscale2.features.import.dialogs

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import arrow.core.Either
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.import_dialog_checked
import de.felixlf.gradingscale2.core.ui.resources.import_dialog_source
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** Where the values of a catalogue scale come from, so that a teacher can check them before importing. */
@Composable
internal fun CatalogueSourceLine(source: CatalogueSource, modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    Column(modifier = modifier) {
        TextButton(
            // A device with nothing to open a link with throws; the tap then does nothing instead of crashing.
            onClick = { Either.catch { uriHandler.openUri(source.url) } },
            contentPadding = PaddingValues(vertical = 8.dp),
            // The pill shape of a button cuts the first letter of each line when large text wraps.
            shape = RectangleShape,
        ) {
            Text(stringResource(Res.string.import_dialog_source, source.host))
        }
        source.checkedOn?.let { date ->
            Text(
                text = stringResource(Res.string.import_dialog_checked, date.day, date.month, date.year),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Preview
@Composable
private fun CatalogueSourceLinePreview() = AppTheme {
    Surface {
        CatalogueSourceLine(CatalogueSource("https://www.ihk.de/", "ihk.de", CheckDate("2026", "12", "30")))
    }
}

@Preview(fontScale = 2f, widthDp = 280)
@Composable
private fun CatalogueSourceLineWithoutDatePreview() = AppTheme {
    Surface {
        CatalogueSourceLine(CatalogueSource("https://www.landesrecht-hamburg.de/", "landesrecht-hamburg.de", checkedOn = null))
    }
}
