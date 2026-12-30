package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme

/**
 * The global snackbar host restyled for the boards (spec §8): inverse colours, full width on the phone, at most 560 dp
 * on the desktop, where the caller places it bottom-start. Compose exactly one per visible screen: two hosts on the
 * same [snackbarHostState] would show every snackbar twice. [IconSnackbarVisuals] get their icon.
 */
@Composable
fun AppSnackbarHost(
    layout: AdaptiveLayout,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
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
        AppSnackbar(snackbarData, actionOnNewLine)
    }
}

@Composable
private fun AppSnackbar(snackbarData: SnackbarData, actionOnNewLine: Boolean) {
    val colorScheme = MaterialTheme.colorScheme
    val visuals = snackbarData.visuals
    if (visuals is IconSnackbarVisuals) {
        // As Material draws it from the data (12 dp around, a text button), which has no place for an icon.
        Snackbar(
            modifier = Modifier.padding(12.dp),
            action = visuals.actionLabel?.let { label -> { SnackbarAction(label, snackbarData::performAction) } },
            actionOnNewLine = actionOnNewLine,
            containerColor = colorScheme.inverseSurface,
            contentColor = colorScheme.inverseOnSurface,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(imageVector = visuals.icon, contentDescription = null, modifier = Modifier.size(20.dp))
                Text(visuals.message)
            }
        }
    } else {
        Snackbar(
            snackbarData = snackbarData,
            containerColor = colorScheme.inverseSurface,
            contentColor = colorScheme.inverseOnSurface,
            actionColor = colorScheme.inversePrimary,
            actionOnNewLine = actionOnNewLine,
        )
    }
}

@Composable
private fun SnackbarAction(label: String, onClick: () -> Unit) = TextButton(
    onClick = onClick,
    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.inversePrimary),
) {
    Text(label)
}

@Composable
private fun AppSnackbarPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    val message = IconSnackbarVisuals("Updated from Windows: criteria.", Icons.Rounded.Sync, actionLabel = "OK")
    AppSnackbar(PreviewSnackbarData(message), actionOnNewLine = false)
}

private class PreviewSnackbarData(override val visuals: SnackbarVisuals) : SnackbarData {
    override fun performAction() = Unit

    override fun dismiss() = Unit
}

@Preview(widthDp = 358)
@Composable
private fun AppSnackbarIconLightPreview() = AppSnackbarPreview(darkTheme = false)

@Preview(widthDp = 358)
@Composable
private fun AppSnackbarIconDarkPreview() = AppSnackbarPreview(darkTheme = true)
