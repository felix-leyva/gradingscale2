package de.felixlf.gradingscale2.features.rubric.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_name_missing
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource
import kotlin.math.min

private const val TITLE_MAX_LINES = 2
private const val TITLE_MAX_LINES_LARGE_FONT = 3
private const val LARGE_FONT_SCALE = 1.3f

/** The serif title grows with the font scale up to this factor, so a word like "Evaluations" never breaks mid-word. */
private const val TITLE_MAX_FONT_SCALE = 1.5f

/**
 * Header of the evaluation list, evaluation and grading screens, in the editor header's look (boards 27 / 07): back
 * arrow, serif title (22/28 phone, 24/32 desktop) with an optional subtitle, trailing [actions], bottom divider.
 * A blank [title] reads "Name missing" in the error colour (OQ-12); null shows none (loading, or the item is gone).
 * Above [TITLE_MAX_FONT_SCALE] the title stops growing (the subtitle keeps scaling) and may take a third line.
 * Drawn on the background so the arrow keeps its contrast in dark mode.
 */
@Composable
internal fun EvaluationTopBar(
    title: String?,
    subtitle: String?,
    backContentDescription: String,
    onBack: () -> Unit,
    layout: CriteriaTreeLayout,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val isDesktop = layout == CriteriaTreeLayout.Desktop
    Column(modifier = modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (isDesktop) 72.dp else 64.dp)
                .padding(horizontal = if (isDesktop) 16.dp else 4.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = backContentDescription,
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            TitleBlock(title, subtitle, isDesktop, Modifier.weight(1f))
            actions()
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun TitleBlock(title: String?, subtitle: String?, isDesktop: Boolean, modifier: Modifier) {
    Column(modifier = modifier) {
        if (title != null) TitleText(title, isDesktop)
        subtitle?.let {
            Text(text = it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun TitleText(title: String, isDesktop: Boolean) {
    val fontScale = LocalDensity.current.fontScale
    // sp values are multiplied by fontScale: dividing caps the title's effective growth at TITLE_MAX_FONT_SCALE.
    val sizeFactor = min(fontScale, TITLE_MAX_FONT_SCALE) / fontScale
    Text(
        text = title.ifBlank { stringResource(Res.string.rubric_criteria_name_missing) },
        style = MaterialTheme.typography.titleLarge.merge(
            TextStyle(
                fontFamily = FontFamily.Serif,
                fontSize = (if (isDesktop) 24.sp else 22.sp) * sizeFactor,
                lineHeight = (if (isDesktop) 32.sp else 28.sp) * sizeFactor,
                hyphens = Hyphens.Auto,
                lineBreak = LineBreak.Heading,
            ),
        ),
        color = if (title.isBlank()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        maxLines = if (fontScale > LARGE_FONT_SCALE) TITLE_MAX_LINES_LARGE_FONT else TITLE_MAX_LINES,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun EvaluationTopBarPreview(darkTheme: Boolean, layout: CriteriaTreeLayout, title: String) = AppTheme(darkTheme = darkTheme) {
    EvaluationTopBar(
        title = title,
        subtitle = "Class 9b · 2 of 6 students done",
        backContentDescription = "Back to evaluations",
        onBack = {},
        layout = layout,
    )
}

@Preview(widthDp = 390)
@Composable
private fun EvaluationTopBarPhoneLightPreview() = EvaluationTopBarPreview(false, CriteriaTreeLayout.Phone, "Spanish oral exam")

@Preview(widthDp = 1152)
@Composable
private fun EvaluationTopBarDesktopDarkPreview() = EvaluationTopBarPreview(true, CriteriaTreeLayout.Desktop, "Spanish oral exam")

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun EvaluationTopBarNameMissingLargeFontPreview() = EvaluationTopBarPreview(false, CriteriaTreeLayout.Phone, "")
