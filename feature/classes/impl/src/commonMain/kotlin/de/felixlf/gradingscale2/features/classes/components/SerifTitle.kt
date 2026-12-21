package de.felixlf.gradingscale2.features.classes.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.theme.AppTheme

/** Screen titles in the boards' serif (22/28 phone, 24/32 desktop); a missing name reads in italic error colour. */
@Composable
internal fun SerifTitle(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 22.sp,
    lineHeight: TextUnit = 28.sp,
    isMissing: Boolean = false,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge.merge(
            TextStyle(
                fontFamily = FontFamily.Serif,
                fontSize = fontSize,
                lineHeight = lineHeight,
                fontStyle = if (isMissing) FontStyle.Italic else FontStyle.Normal,
            ),
        ),
        color = if (isMissing) MaterialTheme.colorScheme.error else Color.Unspecified,
        modifier = modifier.semantics { heading() },
    )
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun SerifTitleHugeFontPreview() = AppTheme {
    Surface(color = MaterialTheme.colorScheme.background) {
        SerifTitle(text = "Spanish club, year 9 and 10")
    }
}

@Preview
@Composable
private fun SerifTitleMissingDarkPreview() = AppTheme(darkTheme = true) {
    Surface(color = MaterialTheme.colorScheme.background) {
        SerifTitle(text = "Name missing", isMissing = true)
    }
}
