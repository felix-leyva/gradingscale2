package de.felixlf.gradingscale2

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme

/**
 * Says over every screen that this is not the released app (#374). It lies over controls: no `Surface`, which would take
 * their clicks, and nothing for a screen reader, which would stop at it on every screen.
 */
@Composable
internal fun DevelopmentMark(modifier: Modifier = Modifier) {
    Text(
        text = DEVELOPMENT_WORD,
        modifier = modifier
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .background(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                shape = RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp),
            )
            .padding(horizontal = 6.dp)
            .clearAndSetSemantics {},
        color = MaterialTheme.colorScheme.onTertiaryContainer,
        style = MaterialTheme.typography.labelSmall,
    )
}

@Preview
@Composable
private fun DevelopmentMarkPreview() = AppTheme { DevelopmentMark() }
