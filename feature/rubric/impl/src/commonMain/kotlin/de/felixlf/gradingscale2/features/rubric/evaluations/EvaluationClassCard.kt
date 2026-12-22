package de.felixlf.gradingscale2.features.rubric.evaluations

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationClassOption
import de.felixlf.gradingscale2.features.rubric.grading.nameOrMissing
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import de.felixlf.gradingscale2.uicomponents.adaptive.isLargeFontScale

private val CardShape = RoundedCornerShape(12.dp)

/**
 * One class of the phone form (board 60) as a radio card. The students stay on one line, so a list of classes stays
 * scannable; from 150 % text only their number is shown, because one line then holds no complete name.
 */
@Composable
internal fun EvaluationClassCard(option: EvaluationClassOption, isSelected: Boolean, onSelect: () -> Unit, modifier: Modifier = Modifier) {
    val colorScheme = MaterialTheme.colorScheme
    val contentColor = if (isSelected) colorScheme.onPrimaryContainer else colorScheme.onSurface
    val bringIntoView = remember { BringIntoViewRequester() }
    if (isSelected) ShowSelectedCard(bringIntoView)
    Row(
        modifier = modifier
            .bringIntoViewRequester(bringIntoView)
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clip(CardShape)
            .background(if (isSelected) colorScheme.primaryContainer else MaterialTheme.rubricColors.raisedCard)
            .border(2.dp, if (isSelected) colorScheme.primary else Color.Transparent, CardShape)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = nameOrMissing(option.name),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal),
                color = if (option.isNameMissing) colorScheme.error else contentColor,
            )
            Text(
                text = if (isLargeFontScale()) classStudentCountText(option) else classStudentsText(option),
                style = MaterialTheme.typography.bodySmall,
                color = contentColor,
                maxLines = if (isLargeFontScale()) Int.MAX_VALUE else 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isSelected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * A class that was just created is chosen when the form comes back and may sit below the fold of a long list. The
 * effect starts before the first layout, when the card has no size and the request does nothing, so wait one frame.
 */
@Composable
private fun ShowSelectedCard(bringIntoView: BringIntoViewRequester) {
    LaunchedEffect(bringIntoView) {
        withFrameNanos { }
        bringIntoView.bringIntoView()
    }
}

@Composable
private fun EvaluationClassCardPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            EvaluationClassCard(NewEvaluationPreviewData.boardClasses[0], isSelected = false, onSelect = {})
            EvaluationClassCard(NewEvaluationPreviewData.boardClasses[1], isSelected = true, onSelect = {})
            NewEvaluationPreviewData.markedClasses.forEach { EvaluationClassCard(it, isSelected = false, onSelect = {}) }
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun EvaluationClassCardLightPreview() = EvaluationClassCardPreview(darkTheme = false)

@Preview(widthDp = 390)
@Composable
private fun EvaluationClassCardDarkPreview() = EvaluationClassCardPreview(darkTheme = true)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun EvaluationClassCardHugeFontPreview() = EvaluationClassCardPreview(darkTheme = false)
