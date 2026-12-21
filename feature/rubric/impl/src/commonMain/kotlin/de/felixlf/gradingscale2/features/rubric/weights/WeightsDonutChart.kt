package de.felixlf.gradingscale2.features.rubric.weights

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_name_missing
import de.felixlf.gradingscale2.entities.features.rubric.weights.DonutHandle
import de.felixlf.gradingscale2.entities.features.rubric.weights.DonutSlice
import de.felixlf.gradingscale2.entities.features.rubric.weights.WeightCriterionItem
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

private val HANDLE_HIT_SLOP = 28.dp

/**
 * Interactive criterion-coloured donut displaying unlocked-neighbour drag handles and
 * the currently focused criterion name + serif percentage in its center. [contentDescription] lists every share
 * ([weightsDonutAccessibleSummary]) because the Canvas has no child semantics.
 */
@Composable
internal fun WeightsDonutChart(
    slices: ImmutableList<DonutSlice>,
    handles: ImmutableList<DonutHandle>,
    sliceColors: ImmutableList<Color>,
    focusedItem: WeightCriterionItem?,
    contentDescription: String,
    layout: CriteriaTreeLayout = CriteriaTreeLayout.Phone,
    onFocusSlice: (Int) -> Unit = {},
    onDragBoundary: (leftIndex: Int, newLeftFraction: Double) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    val metrics = donutMetricsFor(layout)
    val colorScheme = MaterialTheme.colorScheme
    val rubricColors = MaterialTheme.rubricColors
    val nameMissingLabel = stringResource(Res.string.rubric_criteria_name_missing)

    val trackColor = colorScheme.surfaceContainerHighest
    val handleFillColor = rubricColors.raisedCard
    val handleStrokeColor = colorScheme.onSurface

    Box(
        modifier = modifier
            .size(metrics.donutSize)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .weightsDonutGestures(
                    slices = slices,
                    handles = handles,
                    focusedStrokeWidth = metrics.focusedStrokeWidth,
                    handleHitSlop = HANDLE_HIT_SLOP,
                    onFocusSlice = onFocusSlice,
                    onDragBoundary = onDragBoundary,
                ),
        ) {
            drawWeightsDonutRing(
                slices = slices,
                handles = handles,
                sliceColors = sliceColors,
                baseStrokeWidth = metrics.baseStrokeWidth,
                focusedStrokeWidth = metrics.focusedStrokeWidth,
                handleRadius = metrics.handleRadius,
                handleStrokeWidth = metrics.handleStrokeWidth,
                trackColor = trackColor,
                handleFillColor = handleFillColor,
                handleStrokeColor = handleStrokeColor,
            )
        }

        WeightsDonutCenterReadout(
            focusedItem = focusedItem,
            nameMissingLabel = nameMissingLabel,
            metrics = metrics,
        )
    }
}

@Composable
private fun WeightsDonutChartPreviewBackdrop(
    darkTheme: Boolean,
    layout: CriteriaTreeLayout,
) = AppTheme(darkTheme = darkTheme) {
    val rubricColors = MaterialTheme.rubricColors
    val slices = persistentListOf(
        DonutSlice(0, "vocab", 0f, 108f, 30, isFocused = false, isLocked = false),
        DonutSlice(1, "grammar", 108f, 144f, 40, isFocused = true, isLocked = false),
        DonutSlice(2, "exec", 252f, 108f, 30, isFocused = false, isLocked = true),
    )
    val handles = persistentListOf(
        DonutHandle(leftIndex = 0, rightIndex = 1, angleDegrees = 108f),
    )
    val colors = persistentListOf(
        rubricColors.criterionColor(0),
        rubricColors.criterionColor(1),
        rubricColors.criterionColor(2),
    )
    val focused = WeightCriterionItem(
        id = "grammar",
        name = "Grammar",
        weightPercent = 40,
        weightFraction = 0.40,
        fieldText = "40",
        isLocked = false,
        canChange = true,
        isSoleUnlocked = false,
        showSoleUnlockedNote = false,
        canToggleLock = true,
        maxAllowedPercent = 70,
        lockedOthersPercent = 30,
        isFocused = true,
        feedback = null,
    )
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        WeightsDonutChart(
            slices = slices,
            handles = handles,
            sliceColors = colors,
            focusedItem = focused,
            contentDescription = "Criteria weights: Vocabulary 30%; Grammar 40%; Execution 30%, locked",
            layout = layout,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview
@Composable
private fun WeightsDonutChartPhoneLightPreview() {
    WeightsDonutChartPreviewBackdrop(darkTheme = false, layout = CriteriaTreeLayout.Phone)
}

@Preview
@Composable
private fun WeightsDonutChartDesktopDarkPreview() {
    WeightsDonutChartPreviewBackdrop(darkTheme = true, layout = CriteriaTreeLayout.Desktop)
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun WeightsDonutChartPhoneHugeFontPreview() {
    WeightsDonutChartPreviewBackdrop(darkTheme = false, layout = CriteriaTreeLayout.Phone)
}
