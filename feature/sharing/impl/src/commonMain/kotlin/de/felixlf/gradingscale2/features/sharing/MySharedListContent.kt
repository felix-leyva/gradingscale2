package de.felixlf.gradingscale2.features.sharing

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.mine_empty
import de.felixlf.gradingscale2.core.ui.resources.mine_loading
import de.felixlf.gradingscale2.core.ui.resources.mine_note
import de.felixlf.gradingscale2.core.ui.resources.mine_snackbar_stopped
import de.felixlf.gradingscale2.core.ui.resources.mine_title
import de.felixlf.gradingscale2.core.ui.resources.share_done
import de.felixlf.gradingscale2.core.ui.resources.shared_retry
import de.felixlf.gradingscale2.entities.features.sharing.MySharedCommand
import de.felixlf.gradingscale2.entities.features.sharing.MySharedUIState
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.sharing.SharingContactLine
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun MySharedListContent(
    uiState: MySharedUIState,
    onCommand: (MySharedCommand) -> Unit = {},
    onClose: () -> Unit = {},
) {
    ShareColumn(title = stringResource(Res.string.mine_title)) {
        Text(text = stringResource(Res.string.mine_note), style = MaterialTheme.typography.bodyMedium)
        SharingContactLine()
        (uiState as? MySharedUIState.Loaded)?.stoppedName?.let {
            Text(
                text = stringResource(Res.string.mine_snackbar_stopped, it),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        when (uiState) {
            MySharedUIState.Loading -> LoadingRow()
            is MySharedUIState.Failed -> {
                Text(
                    text = listErrorOf(uiState.error),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                TextButton(onClick = { onCommand(MySharedCommand.Retry) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(Res.string.shared_retry))
                }
            }
            is MySharedUIState.Loaded -> {
                if (uiState.items.isEmpty()) {
                    Text(text = stringResource(Res.string.mine_empty), style = MaterialTheme.typography.bodyMedium)
                }
                uiState.items.forEach { share ->
                    OwnShareRow(share = share, onStop = { onCommand(MySharedCommand.AskStop(share.id)) })
                }
            }
        }
        OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(Res.string.share_done))
        }
    }
}

@Composable
private fun LoadingRow() {
    val loading = stringResource(Res.string.mine_loading)
    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.semantics { contentDescription = loading })
    }
}

@Preview(widthDp = 390)
@Composable
private fun MySharedListPreview() = AppTheme(darkTheme = false) {
    Surface { MySharedListContent(MySharedPreviewData.loaded) }
}

@Preview(widthDp = 390)
@Composable
private fun MySharedListDarkPreview() = AppTheme(darkTheme = true) {
    Surface { MySharedListContent(MySharedPreviewData.loaded) }
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun MySharedListLargeTextPreview() = AppTheme(darkTheme = false) {
    Surface { MySharedListContent(MySharedPreviewData.loaded) }
}

@Preview(widthDp = 390)
@Composable
private fun MySharedListFailedPreview() = AppTheme(darkTheme = false) {
    Surface { MySharedListContent(MySharedUIState.Failed(SharingError.Unreachable)) }
}

@Preview(widthDp = 390)
@Composable
private fun MySharedListEmptyPreview() = AppTheme(darkTheme = true) {
    Surface { MySharedListContent(MySharedPreviewData.empty) }
}
