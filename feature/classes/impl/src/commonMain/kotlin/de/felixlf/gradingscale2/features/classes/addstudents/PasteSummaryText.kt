package de.felixlf.gradingscale2.features.classes.addstudents

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.entities.features.classes.addstudents.PastePreview
import de.felixlf.gradingscale2.theme.AppTheme

/** The counts above the preview rows; a polite live region, so screen readers hear the result of a paste. */
@Composable
internal fun PasteSummaryText(preview: PastePreview, isDesktop: Boolean, modifier: Modifier = Modifier) {
    Text(
        text = pasteSummaryText(preview, isDesktop),
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(start = 4.dp, end = 4.dp, bottom = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun PasteSummaryTextPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(modifier = Modifier.padding(16.dp)) {
            PasteSummaryText(AddStudentsPreviewData.board54.paste, isDesktop = false)
            PasteSummaryText(AddStudentsPreviewData.board54.paste, isDesktop = true)
            PasteSummaryText(AddStudentsPreviewData.emptyPaste.paste, isDesktop = true)
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun PasteSummaryTextLightPreview() = PasteSummaryTextPreview(darkTheme = false)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun PasteSummaryTextHugeDarkPreview() = PasteSummaryTextPreview(darkTheme = true)
