package de.felixlf.gradingscale2.features.classes.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.theme.AppTheme

/** Two letters in a circle (36 dp phone, 32 dp desktop table). Grows with the font scale so "MK" never clips. */
@Composable
internal fun InitialsAvatar(initials: String, modifier: Modifier = Modifier, size: Dp = 36.dp) {
    Box(
        modifier = modifier
            .size(cappedFontScaledSize(size))
            .background(MaterialTheme.colorScheme.surfaceContainer, CircleShape)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = if (size < 36.dp) 12.sp else 13.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun InitialsAvatarPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InitialsAvatar(initials = "AB")
            InitialsAvatar(initials = "MK")
            InitialsAvatar(initials = "?")
            InitialsAvatar(initials = "PS", size = 32.dp)
        }
    }
}

@Preview
@Composable
private fun InitialsAvatarLightPreview() = InitialsAvatarPreview(darkTheme = false)

@Preview
@Composable
private fun InitialsAvatarDarkPreview() = InitialsAvatarPreview(darkTheme = true)

@Preview(fontScale = 2f)
@Composable
private fun InitialsAvatarHugeFontPreview() = InitialsAvatarPreview(darkTheme = false)
