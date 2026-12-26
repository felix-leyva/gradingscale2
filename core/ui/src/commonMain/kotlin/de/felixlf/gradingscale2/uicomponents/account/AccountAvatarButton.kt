package de.felixlf.gradingscale2.uicomponents.account

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme

/** The account button of a title bar. */
@Composable
fun AccountAvatarButton(
    indicator: AccountIndicator,
    initial: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val description = accountDescription(indicator)
    // Not an IconButton: that clips to its circle and would cut the red mark.
    Box(
        modifier = modifier
            .size(48.dp)
            .clickable(
                interactionSource = null,
                indication = ripple(bounded = false, radius = 24.dp),
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        AccountAvatar(indicator, initial)
    }
}

@Preview
@Composable
private fun AccountAvatarButtonPreview() = AppTheme(darkTheme = false) {
    Surface { AccountAvatarButton(AccountIndicator.SignedIn, initial = "F", onClick = {}) }
}
