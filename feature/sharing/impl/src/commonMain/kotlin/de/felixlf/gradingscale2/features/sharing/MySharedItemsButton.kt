package de.felixlf.gradingscale2.features.sharing

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.mine_menu
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** The way to "My shared items" from the share window, until the account sheet has one (#100). */
@Composable
internal fun MySharedItemsButton(onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(stringResource(Res.string.mine_menu))
    }
}

@Preview(widthDp = 390)
@Composable
private fun MySharedItemsButtonPreview() = AppTheme(darkTheme = false) {
    Surface { MySharedItemsButton {} }
}
