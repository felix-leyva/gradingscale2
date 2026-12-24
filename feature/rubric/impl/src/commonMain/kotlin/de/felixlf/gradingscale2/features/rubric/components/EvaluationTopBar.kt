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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.TitleWithContext

/**
 * Header of the evaluation list, evaluation and grading screens, in the editor header's look (boards 27 / 07): back
 * arrow, serif title (22/28 phone, 24/32 desktop) with an optional subtitle, trailing [actions], bottom divider.
 * A blank [title] reads "Name missing" in the error colour (OQ-12); null shows none (loading, or the item is gone).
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
            TitleWithContext(title = title, context = subtitle, layout = layout, modifier = Modifier.weight(1f))
            actions()
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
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
