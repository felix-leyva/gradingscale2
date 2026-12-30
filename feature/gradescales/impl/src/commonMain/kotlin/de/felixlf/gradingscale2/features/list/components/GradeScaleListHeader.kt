package de.felixlf.gradingscale2.features.list.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.models.GradeScaleNameAndId
import de.felixlf.gradingscale2.uicomponents.CalculatorTextField
import de.felixlf.gradingscale2.features.list.GradeScaleListDialogCommand
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.FormFactorPreviews
import de.felixlf.gradingscale2.uicomponents.GradeScaleSelectorDropdown
import de.felixlf.gradingscale2.uicomponents.SettingsButton
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.gradescale_list_total_points
import de.felixlf.gradingscale2.core.ui.resources.gradescale_list_view_mode_grid
import de.felixlf.gradingscale2.core.ui.resources.gradescale_list_view_mode_list
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.uicomponents.coachmark.CoachMarkHelpButton
import de.felixlf.gradingscale2.uicomponents.coachmark.CoachMarkTarget
import de.felixlf.gradingscale2.uicomponents.coachmark.coachMarkAnchor

/** 115 dp at the default text size, in multiples of the floating label's 12 sp font. */
private const val TOTAL_POINTS_WIDTH_IN_LABEL_FONTS = 115f / 12f

private val SCALE_NAME_MIN_WIDTH = 96.dp

/**
 * Header component for GradeScaleListScreen.
 *
 * Adaptive layout:
 * - Wide/Landscape/Desktop (isListPaneVisible == true):
 *   Scale title, Total Points input, view mode toggle, "?" and actions menu in one row; the buttons wrap below when they do
 *   not fit.
 * - Compact/Portrait (isListPaneVisible == false):
 *   Two tightly packed rows: Row 1 has the dropdown selector + toggle + actions menu; Row 2 has the Total Points input + "?".
 * - Without a chosen scale there is no menu, so the gear of the settings stands beside the "?", where [onOpenSettings] is given.
 */
@Composable
internal fun GradeScaleListHeader(
    isListPaneVisible: Boolean,
    gradeScaleItems: PersistentList<GradeScaleNameAndId>,
    selectedGradeScaleId: String?,
    selectedGradeScaleName: String,
    totalPointsState: TextFieldState,
    isGridView: Boolean,
    onToggleViewMode: () -> Unit,
    onSelectGradeScaleId: (String?) -> Unit,
    onOpenDialog: (GradeScaleListDialogCommand) -> Unit,
    modifier: Modifier = Modifier,
    canShare: Boolean = false,
    onOpenSettings: (() -> Unit)? = null,
    totalPointsInteractionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    // A floating label stands half above its field, and the card cuts what reaches over its edge.
    val labelStyle = MaterialTheme.typography.bodySmall
    val labelRoom = with(LocalDensity.current) { labelStyle.lineHeight.toDp() / 2 }
    // The width grows with the label's font: at a fixed width "Total Points" wraps with large text.
    val totalPointsWidth = with(LocalDensity.current) { labelStyle.fontSize.toDp() * TOTAL_POINTS_WIDTH_IN_LABEL_FONTS }
    val scaleMenu = @Composable {
        selectedGradeScaleId?.let { id ->
            DialogActionsMenu(
                gradeScaleId = id,
                isExtended = isListPaneVisible,
                canShare = canShare,
                onOpenSettings = onOpenSettings,
                onAction = onOpenDialog,
            )
        }
    }
    val helpAndGear = @Composable {
        CoachMarkHelpButton(CoachMarkScreen.GradeScaleList)
        // No scale is chosen on a new device, and this is its first screen. Not while the scales load: the menu would follow.
        if (onOpenSettings != null && selectedGradeScaleId == null && gradeScaleItems.isNotEmpty()) {
            SettingsButton(onClick = onOpenSettings)
        }
    }
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        if (isListPaneVisible) {
            // One row where it fits. Narrow tablets and large text move the buttons down, which would else be cut off.
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = labelRoom + 2.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.End,
                verticalArrangement = Arrangement.spacedBy(labelRoom),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = selectedGradeScaleName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).widthIn(min = SCALE_NAME_MIN_WIDTH).padding(end = 10.dp),
                )

                CalculatorTextField(
                    modifier = Modifier.coachMarkAnchor(CoachMarkTarget.GradeScaleTotalPoints).width(totalPointsWidth),
                    state = totalPointsState,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    label = stringResource(Res.string.gradescale_list_total_points),
                    interactionSource = totalPointsInteractionSource,
                    labelMaxLines = 1,
                )

                // The buttons wrap too: on the narrowest wide window sharing and settings together are wider than the card.
                FlowRow(horizontalArrangement = Arrangement.End, itemVerticalAlignment = Alignment.CenterVertically) {
                    Spacer(modifier = Modifier.width(4.dp))

                    IconButton(onClick = onToggleViewMode) {
                        Icon(
                            imageVector = if (isGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                            contentDescription = stringResource(
                                if (isGridView) Res.string.gradescale_list_view_mode_list else Res.string.gradescale_list_view_mode_grid,
                            ),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }

                    helpAndGear()

                    scaleMenu()
                }
            }
        } else {
            // Tightly packed 2-row layout for portrait / phone mode
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 10.dp, top = labelRoom + 2.dp, bottom = 6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GradeScaleSelectorDropdown(
                        items = gradeScaleItems,
                        selectedItemId = selectedGradeScaleId,
                        onSelectionChange = onSelectGradeScaleId,
                        modifier = Modifier
                            .weight(1f)
                            .coachMarkAnchor(CoachMarkTarget.GradeScaleSelector, isReady = gradeScaleItems.isNotEmpty()),
                    )

                    Spacer(modifier = Modifier.width(4.dp))

                    IconButton(onClick = onToggleViewMode) {
                        Icon(
                            imageVector = if (isGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                            contentDescription = stringResource(
                                if (isGridView) Res.string.gradescale_list_view_mode_list else Res.string.gradescale_list_view_mode_grid,
                            ),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }

                    scaleMenu()
                }

                Spacer(modifier = Modifier.height(labelRoom + 2.dp))

                // The "?" and the gear stand here: beside the dropdown they cut its label on small phones.
                // They wrap below the field where large text leaves its label no room.
                FlowRow(horizontalArrangement = Arrangement.End, itemVerticalAlignment = Alignment.CenterVertically) {
                    CalculatorTextField(
                        modifier = Modifier
                            .coachMarkAnchor(CoachMarkTarget.GradeScaleTotalPoints)
                            .weight(1f)
                            .widthIn(min = totalPointsWidth),
                        state = totalPointsState,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        label = stringResource(Res.string.gradescale_list_total_points),
                        interactionSource = totalPointsInteractionSource,
                        labelMaxLines = 1,
                    )

                    Row(modifier = Modifier.padding(start = 4.dp)) { helpAndGear() }
                }
            }
        }
    }
}

@FormFactorPreviews
@Preview
@Composable
private fun GradeScaleListHeaderPortraitPreview() = AppTheme {
    Column(modifier = Modifier.padding(16.dp)) {
        GradeScaleListHeader(
            isListPaneVisible = false,
            gradeScaleItems = persistentListOf(
                GradeScaleNameAndId(name = "Standard (A-F)", id = "1"),
                GradeScaleNameAndId(name = "Hamburg STS", id = "2"),
            ),
            selectedGradeScaleId = "1",
            selectedGradeScaleName = "Standard (A-F)",
            totalPointsState = TextFieldState("100"),
            isGridView = false,
            onToggleViewMode = {},
            onSelectGradeScaleId = {},
            onOpenDialog = {},
        )
    }
}

@FormFactorPreviews
@Preview
@Composable
private fun GradeScaleListHeaderLandscapePreview() = AppTheme {
    Column(modifier = Modifier.padding(16.dp)) {
        GradeScaleListHeader(
            isListPaneVisible = true,
            gradeScaleItems = persistentListOf(
                GradeScaleNameAndId(name = "Standard (A-F)", id = "1"),
                GradeScaleNameAndId(name = "Hamburg STS", id = "2"),
            ),
            selectedGradeScaleId = "1",
            selectedGradeScaleName = "Standard (A-F)",
            totalPointsState = TextFieldState("100"),
            isGridView = false,
            onToggleViewMode = {},
            onSelectGradeScaleId = {},
            onOpenDialog = {},
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun GradeScaleListHeaderNoneChosenPreview() = AppTheme {
    GradeScaleListHeader(
        isListPaneVisible = false,
        gradeScaleItems = persistentListOf(GradeScaleNameAndId(name = "Standard (A-F)", id = "1")),
        selectedGradeScaleId = null,
        selectedGradeScaleName = "",
        totalPointsState = TextFieldState("10"),
        isGridView = false,
        onToggleViewMode = {},
        onSelectGradeScaleId = {},
        onOpenDialog = {},
        onOpenSettings = {},
    )
}
