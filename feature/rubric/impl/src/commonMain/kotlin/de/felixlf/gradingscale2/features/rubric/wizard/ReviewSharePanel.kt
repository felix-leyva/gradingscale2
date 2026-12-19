package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_review_share_title
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.features.rubric.components.share.GradeSharePanel
import de.felixlf.gradingscale2.features.rubric.wizard.WizardPreviewData.oralExamCriteria
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

/** Inline "SHARE OF THE FINAL GRADE" card for Review where no aside shows the pie (phone, desktop < 1196 dp). */
@Composable
internal fun ReviewSharePanel(
    criteria: ImmutableList<Criterion>,
    modifier: Modifier = Modifier,
) {
    val cardColor = MaterialTheme.rubricColors.raisedCard
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = cardColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(Res.string.rubric_wizard_review_share_title),
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, letterSpacing = 0.5.sp, fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            GradeSharePanel(criteria = criteria, gapColor = cardColor, chartSize = 248.dp, caption = { WizardShareCaption() })
        }
    }
}

@Composable
private fun ReviewSharePanelPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.background) {
        ReviewSharePanel(criteria = oralExamCriteria, modifier = Modifier.padding(16.dp))
    }
}

@Preview(widthDp = 390, heightDp = 900)
@Composable
private fun ReviewSharePanelLightPreview() = ReviewSharePanelPreview(darkTheme = false)

@Preview(widthDp = 390, heightDp = 900)
@Composable
private fun ReviewSharePanelDarkPreview() = ReviewSharePanelPreview(darkTheme = true)
