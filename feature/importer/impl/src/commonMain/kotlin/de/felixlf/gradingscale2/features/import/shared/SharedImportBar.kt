package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.shared.OwnCopy
import de.felixlf.gradingscale2.entities.features.shared.SharedCopyState
import de.felixlf.gradingscale2.entities.features.shared.SharedImportCommand
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.entities.usecases.sharing.ImportSharedError
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.country.Countries
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.shared_import_again
import de.felixlf.gradingscale2.core.ui.resources.shared_import_copy
import de.felixlf.gradingscale2.core.ui.resources.shared_import_not_saved
import de.felixlf.gradingscale2.core.ui.resources.shared_open_mine
import org.jetbrains.compose.resources.stringResource

/** The actions below a preview. [countryCode] is that of the share. */
@Composable
internal fun SharedImportBar(
    copy: SharedCopyState,
    countryCode: String,
    callbacks: SharedScreenCallbacks,
    modifier: Modifier = Modifier,
) {
    val countryName = Countries.byCode(countryCode)?.name ?: countryCode
    val onImport = { callbacks.onCommand(SharedImportCommand.Import(countryName)) }
    Column(modifier = modifier.fillMaxWidth()) {
        if (copy.isImporting) LinearProgressIndicator(Modifier.fillMaxWidth()) else HorizontalDivider()
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            copy.error?.let {
                Text(
                    text = it.message(),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            val own = copy.own
            if (own == null) {
                Button(onClick = onImport, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !copy.isImporting) {
                    Text(stringResource(Res.string.shared_import_copy))
                }
            } else {
                OwnActions(isImporting = copy.isImporting, onImportAgain = onImport, onOpen = { callbacks.onOpenMine(own.itemId) })
            }
        }
    }
}

/** Below each other where the two do not fit on a line. */
@Composable
private fun OwnActions(isImporting: Boolean, onImportAgain: () -> Unit, onOpen: () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val size = Modifier.weight(1f).widthIn(min = 140.dp).heightIn(min = 48.dp)
        OutlinedButton(onClick = onImportAgain, modifier = size, enabled = !isImporting) {
            Text(stringResource(Res.string.shared_import_again))
        }
        Button(onClick = onOpen, modifier = size, enabled = !isImporting) {
            Text(stringResource(Res.string.shared_open_mine))
        }
    }
}

@Composable
private fun ImportSharedError.message(): String = when (this) {
    is ImportSharedError.NotRead -> error.message()
    ImportSharedError.NotSaved -> stringResource(Res.string.shared_import_not_saved)
}

@Composable
private fun BarPreview(copy: SharedCopyState, darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface { SharedImportBar(copy, "DE", SharedScreenCallbacks()) }
}

@Preview(widthDp = 390)
@Composable
private fun SharedImportBarPreview() = BarPreview(SharedCopyState(), darkTheme = false)

@Preview(widthDp = 390)
@Composable
private fun SharedImportBarOwnPreview() = BarPreview(SharedCopyState(own = OwnCopy("r", null)), darkTheme = true)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun SharedImportBarErrorPreview() = BarPreview(
    SharedCopyState(own = OwnCopy("r", null), error = ImportSharedError.NotRead(SharingError.Unreachable)),
    darkTheme = false,
)
