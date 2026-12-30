package de.felixlf.gradingscale2.features.account.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme

/** Below this width per font scale two cards would break words apart. */
private val SIDE_BY_SIDE_MIN_WIDTH = 260.dp

/** This device beside the account, or above it where there is no room. */
@Composable
internal fun CountCards(here: @Composable (Modifier) -> Unit, inAccount: @Composable (Modifier) -> Unit) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        if (maxWidth >= SIDE_BY_SIDE_MIN_WIDTH * fontScale) {
            Row(modifier = Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val half = Modifier.weight(1f).fillMaxHeight()
                here(half)
                inAccount(half)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                here(Modifier.fillMaxWidth())
                inAccount(Modifier.fillMaxWidth())
            }
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun CountCardsPreview() = AppTheme(darkTheme = false) {
    Surface {
        CountCards(
            here = { CountCard("On this device", "2 rubrics · 3 classes", modifier = it) },
            inAccount = { CountCard("In your account", "1 class", note = "From Windows, 2 days ago", modifier = it) },
        )
    }
}
