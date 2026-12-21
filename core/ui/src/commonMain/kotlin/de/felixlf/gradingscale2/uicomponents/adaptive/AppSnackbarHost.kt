package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * The global snackbar host restyled for the boards (spec §8): inverse colours, full width on the phone, at most 560 dp
 * on the desktop, where the caller places it bottom-start. Compose exactly one per visible screen: two hosts on the
 * same [snackbarHostState] would show every snackbar twice.
 */
@Composable
fun AppSnackbarHost(
    layout: AdaptiveLayout,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    // From 150 % the action beside the message leaves it a few letters per line (words break mid-word): put it below.
    val actionOnNewLine = isLargeFontScale()
    SnackbarHost(
        hostState = snackbarHostState,
        modifier = modifier
            .padding(16.dp)
            .then(
                if (layout == AdaptiveLayout.Desktop) {
                    Modifier.widthIn(max = 560.dp)
                } else {
                    Modifier.fillMaxWidth()
                },
            ),
    ) { snackbarData ->
        Snackbar(
            snackbarData = snackbarData,
            containerColor = colorScheme.inverseSurface,
            contentColor = colorScheme.inverseOnSurface,
            actionColor = colorScheme.inversePrimary,
            actionOnNewLine = actionOnNewLine,
        )
    }
}
