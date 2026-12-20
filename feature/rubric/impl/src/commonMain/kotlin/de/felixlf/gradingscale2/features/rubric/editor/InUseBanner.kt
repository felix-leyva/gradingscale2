package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_in_use_body
import de.felixlf.gradingscale2.entities.usecases.rubric.RubricUsage
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

private val BANNER_SHAPE = RoundedCornerShape(12.dp)

/** "In use: 2 evaluations · 34 students graded" + what that means (screens 43 / 47); read as one node. */
@Composable
internal fun InUseBanner(usage: RubricUsage, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(BANNER_SHAPE)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = inUseTitle(usage),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(Res.string.rubric_editor_in_use_body),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun InUseBannerPreview(darkTheme: Boolean, usage: RubricUsage = EditRubricPreviewData.inUse) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        InUseBanner(usage = usage, modifier = Modifier.padding(16.dp).widthIn(max = 1000.dp))
    }
}

@Preview(widthDp = 390)
@Composable
private fun InUseBannerLightPreview() = InUseBannerPreview(darkTheme = false)

@Preview(widthDp = 390)
@Composable
private fun InUseBannerSingularDarkPreview() = InUseBannerPreview(
    darkTheme = true,
    usage = RubricUsage(gradedEvaluationCount = 1, gradedStudentCount = 1, totalEvaluationCount = 3),
)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun InUseBannerLargeFontPreview() = InUseBannerPreview(darkTheme = false)
