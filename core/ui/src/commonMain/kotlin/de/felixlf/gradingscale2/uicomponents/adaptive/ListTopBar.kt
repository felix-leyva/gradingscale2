package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.LocalSettingsMark
import de.felixlf.gradingscale2.uicomponents.SettingsButton
import de.felixlf.gradingscale2.uicomponents.account.AccountIndicator
import de.felixlf.gradingscale2.uicomponents.account.AccountWarningMark
import de.felixlf.gradingscale2.uicomponents.account.SignInExpiredNotice

/**
 * The header of a list that is the first screen of its part: there is nothing above it, so it has no arrow. One for the
 * three lists of "Rubrics & Classes", so the title does not move when the part changes. The [action] wraps below the
 * title instead of being cut off. [LocalListTopBarExtras] come from the app around the screens.
 */
@Composable
fun ListTopBar(title: String, layout: AdaptiveLayout, modifier: Modifier = Modifier, action: @Composable () -> Unit = {}) {
    val startPadding = if (layout == AdaptiveLayout.Desktop) 24.dp else 16.dp
    val extras = LocalListTopBarExtras.current
    Column(modifier = modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        Row {
            FlowRow(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 64.dp)
                    .padding(start = startPadding, end = 16.dp, top = 8.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                TitleWithContext(title = title, context = null, layout = layout, modifier = Modifier.weight(1f))
                action()
            }
            extras.trailing?.let { trailing -> Box(modifier = Modifier.padding(top = 8.dp, end = 8.dp)) { trailing() } }
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
        if (currentWindowHeight() >= NoticeMinWindowHeight) {
            extras.notice?.invoke(Modifier.padding(16.dp).widthIn(max = NoticeMaxWidth))
        }
    }
}

/** The title does not scroll: in a lower window a notice would take the room of the list. */
private val NoticeMinWindowHeight = 480.dp
private val NoticeMaxWidth = 840.dp

@Preview(widthDp = 360)
@Composable
private fun ListTopBarPhonePreview() = AppTheme(darkTheme = false) { ListTopBar("Evaluations", AdaptiveLayout.Phone) }

@Preview(widthDp = 840)
@Composable
private fun ListTopBarDesktopDarkPreview() = AppTheme(darkTheme = true) {
    ListTopBar("Classes", AdaptiveLayout.Desktop) { Button(onClick = {}) { Text("New class") } }
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun ListTopBarHugeFontPreview() = AppTheme(darkTheme = false) { ListTopBar("Evaluations", AdaptiveLayout.Phone) }

@Preview(widthDp = 390)
@Composable
private fun ListTopBarExtrasPreview() = AppTheme(darkTheme = false) {
    val extras = ListTopBarExtras(
        trailing = { SettingsButton(onClick = {}) },
        notice = { SignInExpiredNotice(onSignInAgain = {}, modifier = it) },
    )
    CompositionLocalProvider(
        LocalListTopBarExtras provides extras,
        LocalSettingsMark provides { AccountWarningMark(AccountIndicator.Expired) },
    ) { ListTopBar("Evaluations", AdaptiveLayout.Phone) }
}
