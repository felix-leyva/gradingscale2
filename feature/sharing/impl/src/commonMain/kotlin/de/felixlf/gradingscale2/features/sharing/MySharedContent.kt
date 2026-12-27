package de.felixlf.gradingscale2.features.sharing

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.entities.features.sharing.MySharedCommand
import de.felixlf.gradingscale2.entities.features.sharing.MySharedUIState
import de.felixlf.gradingscale2.theme.AppTheme

/** The list, or the question before one of its items is stopped. */
@Composable
internal fun MySharedContent(
    uiState: MySharedUIState,
    onCommand: (MySharedCommand) -> Unit = {},
    onClose: () -> Unit = {},
) {
    val loaded = uiState as? MySharedUIState.Loaded
    val confirming = loaded?.confirming
    if (confirming == null) {
        MySharedListContent(uiState = uiState, onCommand = onCommand, onClose = onClose)
    } else {
        StopSharingContent(
            share = confirming,
            isStopping = loaded.isStopping,
            error = loaded.stopError,
            onCommand = onCommand,
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun MySharedContentPreview() = AppTheme(darkTheme = false) {
    Surface { MySharedContent(MySharedPreviewData.loaded) }
}
