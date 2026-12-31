package de.felixlf.gradingscale2.features.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.import_privacy_policy
import de.felixlf.gradingscale2.core.ui.resources.settings_close
import de.felixlf.gradingscale2.core.ui.resources.settings_title
import de.felixlf.gradingscale2.core.ui.resources.settings_version
import de.felixlf.gradingscale2.entities.features.settings.SettingsCommand
import de.felixlf.gradingscale2.entities.features.settings.SettingsUIState
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.WindowLinkRow
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.cappedFontScaleFactor
import de.felixlf.gradingscale2.uicomponents.screenreader.screenReaderTitle
import org.jetbrains.compose.resources.stringResource

/**
 * Only a dialog has [onClose] as a button: a sheet is closed by its handle, Back or a tap beside it. [accountRow] brings its
 * own line above it, as a `WindowLinkRow` does; null in a build without accounts.
 */
@Composable
internal fun SettingsContent(
    uiState: SettingsUIState,
    layout: AdaptiveLayout,
    version: String,
    onOpenPrivacyPolicy: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    accountRow: (@Composable () -> Unit)? = null,
    onCommand: (SettingsCommand) -> Unit = {},
) {
    Column(modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(settingsContentPadding(layout))) {
        SettingsTitle(layout, modifier = Modifier.padding(bottom = 16.dp))
        ChosenGradeSection(uiState, modifier = Modifier.padding(bottom = 16.dp), onCommand = onCommand)
        RoundingSection(uiState, modifier = Modifier.padding(bottom = 24.dp), onCommand = onCommand)
        accountRow?.invoke()
        WindowLinkRow(
            icon = Icons.Outlined.Shield,
            title = stringResource(Res.string.import_privacy_policy),
            onClick = onOpenPrivacyPolicy,
        )
        HorizontalDivider()
        Text(
            text = stringResource(Res.string.settings_version, version),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 16.dp),
        )
        if (layout == AdaptiveLayout.Desktop) {
            TextButton(onClick = onClose, modifier = Modifier.align(Alignment.End).padding(top = 16.dp)) {
                Text(stringResource(Res.string.settings_close))
            }
        }
    }
}

/** Looks like the title of a list, which holds the button that opened the window on a phone. */
@Composable
private fun SettingsTitle(layout: AdaptiveLayout, modifier: Modifier = Modifier) {
    val isDesktop = layout == AdaptiveLayout.Desktop
    val sizeFactor = cappedFontScaleFactor(TITLE_MAX_FONT_SCALE)
    Text(
        text = stringResource(Res.string.settings_title),
        style = MaterialTheme.typography.headlineSmall.copy(
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Normal,
            fontSize = (if (isDesktop) 24.sp else 22.sp) * sizeFactor,
            lineHeight = (if (isDesktop) 32.sp else 28.sp) * sizeFactor,
        ),
        modifier = modifier.screenReaderTitle(),
    )
}

/** "Einstellungen" would break in the middle of the word on a small phone. */
private const val TITLE_MAX_FONT_SCALE = 1.5f

@Composable
private fun SettingsContentPreview(
    layout: AdaptiveLayout,
    darkTheme: Boolean,
    accountRow: (@Composable () -> Unit)? = null,
) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        SettingsContent(
            uiState = settingsPreviewState(),
            layout = layout,
            version = "2.0",
            onOpenPrivacyPolicy = {},
            onClose = {},
            accountRow = accountRow,
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun SettingsPhoneLightPreview() = SettingsContentPreview(AdaptiveLayout.Phone, darkTheme = false)

@Preview(widthDp = 390)
@Composable
private fun SettingsPhoneDarkPreview() = SettingsContentPreview(AdaptiveLayout.Phone, darkTheme = true)

@Preview(widthDp = 440)
@Composable
private fun SettingsDialogLightPreview() = SettingsContentPreview(AdaptiveLayout.Desktop, darkTheme = false)

@Preview(widthDp = 440)
@Composable
private fun SettingsDialogDarkPreview() = SettingsContentPreview(AdaptiveLayout.Desktop, darkTheme = true)

@Preview(widthDp = 320, fontScale = 2f, locale = "de")
@Composable
private fun SettingsHugeFontPreview() = SettingsContentPreview(AdaptiveLayout.Phone, darkTheme = false)

@Preview(widthDp = 390)
@Composable
private fun SettingsWithAccountRowPreview() = SettingsContentPreview(AdaptiveLayout.Phone, darkTheme = false) {
    WindowLinkRow(Icons.Outlined.Person, "Account and sync", "Synced", onClick = {})
}
