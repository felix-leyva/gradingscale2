package de.felixlf.gradingscale2.uicomponents.account

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme

/** The circle of the account button: person or initial, with a red mark when the teacher has to act. */
@Composable
internal fun AccountAvatar(indicator: AccountIndicator, initial: String?, modifier: Modifier = Modifier) {
    Box(modifier = modifier.size(40.dp), contentAlignment = Alignment.Center) {
        val needsTeacher = indicator == AccountIndicator.Expired || indicator == AccountIndicator.DeletionOpen
        val shownInitial = initial?.takeIf { indicator == AccountIndicator.SignedIn || needsTeacher }
        AvatarCircle(shownInitial)
        if (needsTeacher) ProblemMark(Modifier.align(Alignment.BottomEnd))
    }
}

@Composable
private fun AvatarCircle(initial: String?) {
    Surface(
        modifier = Modifier.size(36.dp),
        shape = CircleShape,
        color = if (initial == null) Color.Transparent else MaterialTheme.colorScheme.secondaryContainer,
        border = if (initial == null) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (initial == null) {
                Icon(Icons.Outlined.Person, contentDescription = null, modifier = Modifier.size(20.dp))
            } else {
                // The circle does not grow with the font setting, so the letter must not either.
                val fixedSize = with(LocalDensity.current) { 16.dp.toSp() }
                Text(
                    text = initial,
                    style = MaterialTheme.typography.titleMedium,
                    fontSize = fixedSize,
                    lineHeight = fixedSize,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
    }
}

@Composable
private fun ProblemMark(modifier: Modifier) {
    Surface(modifier = modifier.size(18.dp), shape = CircleShape, color = MaterialTheme.colorScheme.error) {
        Icon(Icons.Filled.PriorityHigh, contentDescription = null, modifier = Modifier.padding(2.dp))
    }
}

@Preview
@Composable
private fun AccountAvatarSignedOutPreview() = AppTheme(darkTheme = false) {
    Surface { AccountAvatar(AccountIndicator.SignedOut, initial = null) }
}

@Preview
@Composable
private fun AccountAvatarExpiredDarkPreview() = AppTheme(darkTheme = true) {
    Surface { AccountAvatar(AccountIndicator.Expired, initial = "F") }
}
