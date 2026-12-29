package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingLevelGoneNote
import de.felixlf.gradingscale2.theme.AppTheme

/** The footnote of v2 18, under the cards on the phone and under the grid on a wide window. */
@Composable
internal fun GradingLevelGoneNoteText(note: GradingLevelGoneNote, modifier: Modifier = Modifier) {
    Text(
        text = levelGoneNoteText(note),
        style = MaterialTheme.typography.bodyMedium.merge(TextStyle(fontSize = 14.sp, lineHeight = 20.sp)),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

@Composable
private fun GradingLevelGoneNotesPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.width(358.dp).padding(8.dp)) {
            listOf(
                GradingLevelGoneNote("Good +", 1),
                GradingLevelGoneNote("Good +", 2),
                GradingLevelGoneNote(null, 1),
                GradingLevelGoneNote(null, 3),
            ).forEach { GradingLevelGoneNoteText(it, Modifier.padding(vertical = 6.dp)) }
        }
    }
}

@Preview
@Composable
private fun GradingLevelGoneNoteLightPreview() = GradingLevelGoneNotesPreview(darkTheme = false)

@Preview
@Composable
private fun GradingLevelGoneNoteDarkPreview() = GradingLevelGoneNotesPreview(darkTheme = true)
