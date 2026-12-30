package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_weight_percent
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_final
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_no_value
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_provisional
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_see_calculation
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingResultSummary
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingSaveStatus
import de.felixlf.gradingscale2.entities.usecases.sync.SyncWord
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.utils.localizedDecimals
import org.jetbrains.compose.resources.stringResource

/**
 * Bottom result bar (board lines 87–98) on primaryContainer: "PROVISIONAL" / "FINAL RESULT", "3 of 6 graded · saved",
 * "See calculation", then the percent ("91%", "–"), the grade in big serif and a chevron. The whole bar opens the
 * calculation sheet. No inset padding: the entry's scaffold padding already ends above the navigation bar. A FlowRow
 * (spec §11): at 320 dp the values wrap right-aligned under the labels instead of squeezing them; a polite live
 * region so a screen reader hears the new result after each grade. The sync word is shown, never spoken.
 */
@Composable
internal fun GradingResultBar(
    result: GradingResultSummary,
    saveStatus: GradingSaveStatus,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    syncWord: SyncWord = SyncWord.Unsaid,
) {
    val sizes = gradingResultSizes(result)
    Surface(
        onClick = onOpen,
        modifier = modifier.fillMaxWidth().semantics {
            role = Role.Button
            liveRegion = LiveRegionMode.Polite
        },
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        FlowRow(
            modifier = Modifier.padding(start = 20.dp, top = 12.dp, end = 16.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).widthIn(min = sizes.labelMinWidth)) {
                Text(text = resultLabel(result.isFinal), style = resultLabelStyle())
                ProgressLine(result, saveStatus, syncWord)
                Text(
                    text = stringResource(Res.string.rubric_grading_see_calculation),
                    style = smallStyle().merge(TextStyle(fontWeight = FontWeight.Medium, textDecoration = TextDecoration.Underline)),
                )
            }
            ResultValues(result, sizes)
        }
    }
}

/** A crossed cloud follows "saved on this device". The spoken line keeps "saved" (see [gradingProgressText]). */
@Composable
private fun ProgressLine(result: GradingResultSummary, saveStatus: GradingSaveStatus, syncWord: SyncWord) {
    val spoken = gradingProgressText(result.gradedCount, result.totalCount, saveStatus)
    Row(
        modifier = Modifier.clearAndSetSemantics { text = AnnotatedString(spoken) },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = gradingProgressText(result.gradedCount, result.totalCount, saveStatus, syncWord),
            style = smallStyle(),
            modifier = Modifier.weight(1f, fill = false),
        )
        if (saveStatus == GradingSaveStatus.Saved && syncWord is SyncWord.OnlyHere) {
            Icon(imageVector = Icons.Rounded.CloudOff, contentDescription = null, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
private fun ResultValues(result: GradingResultSummary, sizes: GradingResultSizes) {
    Row(horizontalArrangement = Arrangement.spacedBy(sizes.valueSpacing), verticalAlignment = Alignment.CenterVertically) {
        Text(text = resultPercentText(result.percentText), style = sizes.percentStyle)
        Text(
            text = result.gradeBadgeText ?: stringResource(Res.string.rubric_grading_no_value),
            style = sizes.gradeStyle,
            textAlign = TextAlign.End,
            maxLines = sizes.gradeMaxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(min = 36.dp, max = sizes.gradeMaxWidth),
        )
        Icon(imageVector = Icons.Rounded.KeyboardArrowUp, contentDescription = null, modifier = Modifier.size(20.dp))
    }
}

@Composable
internal fun resultLabel(isFinal: Boolean): String =
    stringResource(if (isFinal) Res.string.rubric_grading_final else Res.string.rubric_grading_provisional)

@Composable
internal fun resultPercentText(percentText: String?): String =
    percentText?.let { stringResource(Res.string.rubric_criteria_weight_percent, it.localizedDecimals()) }
        ?: stringResource(Res.string.rubric_grading_no_value)

/** 12/16 Medium with 0.5 sp letter spacing: "PROVISIONAL", "FINAL RESULT", the calculation column labels. */
@Composable
internal fun resultLabelStyle(): TextStyle =
    MaterialTheme.typography.labelSmall.merge(
        TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp),
    )

/** 22/28 result percentage of the bar and the final box. */
@Composable
internal fun resultPercentStyle(): TextStyle =
    MaterialTheme.typography.titleLarge.merge(TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Normal))

/** The serif 45/52 grade of the bar and the calculation sheet's final box. */
@Composable
internal fun bigGradeStyle(): TextStyle =
    MaterialTheme.typography.displaySmall.merge(
        TextStyle(fontFamily = FontFamily.Serif, fontSize = 45.sp, lineHeight = 52.sp, fontWeight = FontWeight.Normal),
    )

@Composable
private fun smallStyle(): TextStyle = MaterialTheme.typography.bodySmall.merge(TextStyle(fontSize = 12.sp, lineHeight = 16.sp))

@Composable
private fun GradingResultBarsPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(GradingPreviewData.lena, GradingPreviewData.anna, GradingPreviewData.paul, GradingPreviewData.annaKmk).forEach { state ->
            state.result?.let { GradingResultBar(result = it, saveStatus = state.saveStatus, onOpen = {}) }
        }
        listOf("15", "G2+", "Very good", "Outstanding-with-distinction").forEach { grade ->
            GradingPreviewData.anna.result?.copy(percentText = "88.88", gradeBadgeText = grade)
                ?.let { GradingResultBar(result = it, saveStatus = GradingSaveStatus.Saved, onOpen = {}) }
        }
        GradingPreviewData.lena.result?.let { GradingResultBar(result = it, saveStatus = GradingSaveStatus.Saving, onOpen = {}) }
        GradingPreviewData.lena.result?.let { GradingResultBar(result = it, saveStatus = GradingSaveStatus.Failed, onOpen = {}) }
        listOf(SyncWord.Synced, SyncWord.OnlyHere(waitingChanges = 3)).forEach { word ->
            GradingPreviewData.lena.result?.let {
                GradingResultBar(result = it, saveStatus = GradingSaveStatus.Saved, onOpen = {}, syncWord = word)
            }
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun GradingResultBarLightPreview() = GradingResultBarsPreview(darkTheme = false)

@Preview(widthDp = 390)
@Composable
private fun GradingResultBarDarkPreview() = GradingResultBarsPreview(darkTheme = true)

@Preview(widthDp = 320, fontScale = 1.15f)
@Composable
private fun GradingResultBarLargeFontPreview() = GradingResultBarsPreview(darkTheme = false)
