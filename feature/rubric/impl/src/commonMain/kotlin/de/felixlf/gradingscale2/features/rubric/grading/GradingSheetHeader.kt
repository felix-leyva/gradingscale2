package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_close_cd
import de.felixlf.gradingscale2.features.rubric.components.cappedFontScaleFactor
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** Beyond this a one-word criterion title ("Conjugation") breaks mid-word next to the close button at 320 dp. */
private const val TITLE_MAX_FONT_SCALE = 1.3f

/**
 * Shared head of the three grading sheets: title 22/28 Regular, meta 12/16 and a 48 dp close button. The title's
 * growth is capped at [TITLE_MAX_FONT_SCALE]; it still wraps at words, and the meta line keeps the full scale.
 */
@Composable
internal fun GradingSheetHeader(
    title: String,
    meta: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val titleSizeFactor = cappedFontScaleFactor(TITLE_MAX_FONT_SCALE)
    Row(
        modifier = modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.merge(
                    TextStyle(fontSize = 22.sp * titleSizeFactor, lineHeight = 28.sp * titleSizeFactor, fontWeight = FontWeight.Normal),
                ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall.merge(TextStyle(fontSize = 12.sp, lineHeight = 16.sp)),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(Res.string.rubric_grading_close_cd),
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun GradingSheetHeaderPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        GradingSheetHeader(title = "Conjugation", meta = "20% of final grade", onClose = {})
    }
}

@Preview(widthDp = 390)
@Composable
private fun GradingSheetHeaderLightPreview() = GradingSheetHeaderPreview(darkTheme = false)

@Preview(widthDp = 390)
@Composable
private fun GradingSheetHeaderDarkPreview() = GradingSheetHeaderPreview(darkTheme = true)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun GradingSheetHeaderHugeFontPreview() = GradingSheetHeaderPreview(darkTheme = false)
