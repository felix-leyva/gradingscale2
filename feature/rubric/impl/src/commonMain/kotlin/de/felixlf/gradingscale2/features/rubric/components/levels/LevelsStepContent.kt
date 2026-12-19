package de.felixlf.gradingscale2.features.rubric.components.levels

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_footnote
import de.felixlf.gradingscale2.core.ui.resources.rubric_levels_title
import de.felixlf.gradingscale2.entities.rubric.LevelModeChoice
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

private val SECTION_GAP = 16.dp
private val GROUP_GAP = 12.dp

/**
 * Stateless body of wizard step 3. LazyColumn with key + contentType on every item: title, mode selector, help,
 * hint, one item per grade row (up to 51 for IHK), bar, the custom-levels card as one bounded item, and the footnote.
 * Phone and desktop main column share it; only the width differs. Needs a bounded-height slot.
 */
@Composable
internal fun LevelsStepContent(
    model: LevelsStepModel,
    onCommand: (LevelsStepCommand) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier = modifier.fillMaxWidth(), state = rememberLazyListState()) {
        headerItems(model, onCommand)
        when (model.mode) {
            LevelModeChoice.OnePerGrade -> gradeModeItems(model, onCommand)
            LevelModeChoice.Custom -> customModeItems(model, onCommand)
        }
    }
}

private fun LazyListScope.headerItems(model: LevelsStepModel, onCommand: (LevelsStepCommand) -> Unit) {
    item(key = "title", contentType = "levels-title") {
        Text(
            text = stringResource(Res.string.rubric_levels_title),
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Normal),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
    item(key = "mode", contentType = "levels-mode") {
        LevelModeSelector(
            mode = model.mode,
            onSelect = { onCommand(LevelsStepCommand.SelectMode(it)) },
            modifier = Modifier.padding(top = SECTION_GAP),
        )
    }
    item(key = "help", contentType = "levels-help") {
        Text(
            text = levelsHelpText(model),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = SECTION_GAP, bottom = SECTION_GAP),
        )
    }
}

private fun LazyListScope.gradeModeItems(model: LevelsStepModel, onCommand: (LevelsStepCommand) -> Unit) {
    if (model.showsManyGradesHint) {
        item(key = "hint", contentType = "levels-hint") {
            ManyGradesHint(
                gradeCount = model.gradeCount,
                onUseCustomLevels = { onCommand(LevelsStepCommand.SelectMode(LevelModeChoice.Custom)) },
                modifier = Modifier.padding(bottom = GROUP_GAP),
            )
        }
    }
    gradeLevelItems(model.gradeRows)
}

private fun LazyListScope.customModeItems(model: LevelsStepModel, onCommand: (LevelsStepCommand) -> Unit) {
    item(key = if (model.hasCustomLevels) "bar" else "empty", contentType = if (model.hasCustomLevels) "levels-bar" else "levels-empty") {
        if (model.hasCustomLevels) {
            LevelsBar(
                segments = model.barSegments,
                contentDescription = levelsBarContentDescription(model.customRows),
                modifier = Modifier.padding(bottom = GROUP_GAP),
            )
        } else {
            LevelsEmptyState(
                onApplyPreset = { onCommand(LevelsStepCommand.ApplyPreset(it)) },
                modifier = Modifier.padding(bottom = GROUP_GAP),
            )
        }
    }
    item(key = "custom-card", contentType = "levels-card") {
        CustomLevelsCard(model = model, onCommand = onCommand)
    }
    item(key = "footnote", contentType = "levels-footnote") {
        Text(
            text = stringResource(Res.string.rubric_levels_footnote),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = GROUP_GAP),
        )
    }
}

@Composable
private fun LevelsStepContentPreview(darkTheme: Boolean, model: LevelsStepModel, heightDp: Dp = 800.dp) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        LevelsStepContent(model = model, modifier = Modifier.padding(16.dp).height(heightDp))
    }
}

@Composable
private fun LevelsDesktopPreview(darkTheme: Boolean, model: LevelsStepModel) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(modifier = Modifier.padding(24.dp)) {
            LevelsStepContent(model = model, modifier = Modifier.width(632.dp).height(760.dp))
            LevelsGradePreviewContent(
                scaleName = model.scaleName,
                rows = model.gradePreview,
                modifier = Modifier.padding(start = 24.dp).width(490.dp),
            )
        }
    }
}

@Preview(widthDp = 390, heightDp = 832)
@Composable
private fun LevelsStepGrundschuleGradeLightPreview() = LevelsStepContentPreview(
    darkTheme = false,
    model = LevelsPreviewData.grundschuleGrade,
)

@Preview(widthDp = 390, heightDp = 832)
@Composable
private fun LevelsStepKmkHintDarkPreview() = LevelsStepContentPreview(darkTheme = true, model = LevelsPreviewData.kmkGradeWithHint)

@Preview(widthDp = 390, heightDp = 832)
@Composable
private fun LevelsStepKmkEmptyLightPreview() = LevelsStepContentPreview(darkTheme = false, model = LevelsPreviewData.kmkEmpty)

@Preview(widthDp = 390, heightDp = 832)
@Composable
private fun LevelsStepKmkPresetLightPreview() = LevelsStepContentPreview(darkTheme = false, model = LevelsPreviewData.kmkPreset)

@Preview(widthDp = 390, heightDp = 832)
@Composable
private fun LevelsStepKmkPresetDarkPreview() = LevelsStepContentPreview(darkTheme = true, model = LevelsPreviewData.kmkPreset)

@Preview(widthDp = 390, heightDp = 832)
@Composable
private fun LevelsStepGrundschuleSplitLightPreview() = LevelsStepContentPreview(
    darkTheme = false,
    model = LevelsPreviewData.grundschuleSplit,
)

@Preview(widthDp = 390, heightDp = 832)
@Composable
private fun LevelsStepGrundschuleInvalidDarkPreview() = LevelsStepContentPreview(
    darkTheme = true,
    model = LevelsPreviewData.grundschuleInvalid,
)

@Preview(widthDp = 390, heightDp = 832)
@Composable
private fun LevelsStepOneLevelLightPreview() = LevelsStepContentPreview(darkTheme = false, model = LevelsPreviewData.oneLevel)

@Preview(widthDp = 390, heightDp = 832)
@Composable
private fun LevelsStepSepGradeLightPreview() = LevelsStepContentPreview(darkTheme = false, model = LevelsPreviewData.sepGrade)

@Preview(widthDp = 390, heightDp = 832)
@Composable
private fun LevelsStepSepPresetDarkPreview() = LevelsStepContentPreview(darkTheme = true, model = LevelsPreviewData.sepPreset)

@Preview(widthDp = 390, heightDp = 832)
@Composable
private fun LevelsStepIhkGradeLightPreview() = LevelsStepContentPreview(darkTheme = false, model = LevelsPreviewData.ihkGrade)

@Preview(widthDp = 1200, heightDp = 820)
@Composable
private fun LevelsDesktopKmkLightPreview() = LevelsDesktopPreview(darkTheme = false, model = LevelsPreviewData.kmkPreset)

@Preview(widthDp = 1200, heightDp = 820)
@Composable
private fun LevelsDesktopGrundschuleSplitDarkPreview() = LevelsDesktopPreview(darkTheme = true, model = LevelsPreviewData.grundschuleSplit)

@Preview(widthDp = 1200, heightDp = 820)
@Composable
private fun LevelsDesktopGradeModeLightPreview() = LevelsDesktopPreview(darkTheme = false, model = LevelsPreviewData.grundschuleGrade)

@Preview(widthDp = 1200, heightDp = 820)
@Composable
private fun LevelsDesktopInvalidLightPreview() = LevelsDesktopPreview(darkTheme = false, model = LevelsPreviewData.grundschuleInvalid)

@Preview(widthDp = 1200, heightDp = 820)
@Composable
private fun LevelsDesktopSepDarkPreview() = LevelsDesktopPreview(darkTheme = true, model = LevelsPreviewData.sepPreset)
