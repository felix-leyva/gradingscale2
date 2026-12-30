package de.felixlf.gradingscale2.features.calculator.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.uicomponents.CalculatorTextField
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.DropboxSelector
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.calculator_calculation_parameters
import de.felixlf.gradingscale2.core.ui.resources.calculator_screen_grade_name_dropbox_default
import de.felixlf.gradingscale2.core.ui.resources.calculator_screen_grade_name_dropbox_label
import de.felixlf.gradingscale2.core.ui.resources.calculator_screen_percentage_input
import de.felixlf.gradingscale2.core.ui.resources.calculator_screen_points_input
import de.felixlf.gradingscale2.core.ui.resources.calculator_screen_total_points_input
import de.felixlf.gradingscale2.uicomponents.coachmark.CoachMarkTarget
import de.felixlf.gradingscale2.uicomponents.coachmark.coachMarkAnchor
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/** Half of a row must hold the longest label; multiplied by the font scale, which widens the label. */
private const val MIN_FIELD_WIDTH_DP = 120

/**
 * Card containing the interactive input fields for the calculator:
 * Total Points, Earned Points, Percentage, and Grade Name Selector.
 * Two fields share a row only while their labels fit on one line.
 */
@Composable
internal fun CalculatorParametersCard(
    totalPointsState: TextFieldState,
    pointState: TextFieldState,
    percentageState: TextFieldState,
    availableGradeNames: ImmutableList<String>,
    selectedGradeName: String,
    onSelectGradeName: (String) -> Unit,
    totalPointsFocusRequester: FocusRequester,
    pointsFocusRequester: FocusRequester,
    percentageFocusRequester: FocusRequester,
    modifier: Modifier = Modifier,
    totalPointsInteractionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    pointsInteractionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    percentageInteractionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    val minFieldWidth = (MIN_FIELD_WIDTH_DP * LocalDensity.current.fontScale).dp

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(Res.string.calculator_calculation_parameters),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
            )

            BoxWithConstraints {
                val sideBySide = (maxWidth - CalculatorFieldGap) / 2 >= minFieldWidth
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    // Total Points (always editable text input) & Earned Points
                    CalculatorFieldPair(
                        sideBySide = sideBySide,
                        first = { fieldModifier ->
                            CalculatorTextField(
                                modifier = fieldModifier
                                    .coachMarkAnchor(CoachMarkTarget.CalculatorTotalPoints)
                                    .focusRequester(totalPointsFocusRequester)
                                    .focusProperties { next = pointsFocusRequester },
                                state = totalPointsState,
                                label = stringResource(Res.string.calculator_screen_total_points_input),
                                interactionSource = totalPointsInteractionSource,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Decimal,
                                    imeAction = ImeAction.Next,
                                ),
                            )
                        },
                        second = { fieldModifier ->
                            CalculatorTextField(
                                modifier = fieldModifier
                                    .coachMarkAnchor(CoachMarkTarget.CalculatorInputs)
                                    .focusRequester(pointsFocusRequester)
                                    .focusProperties {
                                        next = percentageFocusRequester
                                        previous = totalPointsFocusRequester
                                    },
                                state = pointState,
                                label = stringResource(Res.string.calculator_screen_points_input),
                                interactionSource = pointsInteractionSource,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Decimal,
                                    imeAction = ImeAction.Next,
                                ),
                            )
                        },
                    )

                    // Percentage & Grade Name Dropdown
                    CalculatorFieldPair(
                        sideBySide = sideBySide,
                        first = { fieldModifier ->
                            CalculatorTextField(
                                modifier = fieldModifier
                                    .coachMarkAnchor(CoachMarkTarget.CalculatorInputs)
                                    .focusRequester(percentageFocusRequester)
                                    .focusProperties { previous = pointsFocusRequester },
                                state = percentageState,
                                label = stringResource(Res.string.calculator_screen_percentage_input),
                                interactionSource = percentageInteractionSource,
                                keyboardOptions = KeyboardOptions.Default.copy(
                                    imeAction = ImeAction.Done,
                                    keyboardType = KeyboardType.Decimal,
                                ),
                            )
                        },
                        second = { fieldModifier ->
                            DropboxSelector(
                                elements = availableGradeNames,
                                selectedElement = selectedGradeName.ifEmpty { null },
                                onSelectElement = onSelectGradeName,
                                defaultText = stringResource(Res.string.calculator_screen_grade_name_dropbox_default),
                                label = stringResource(Res.string.calculator_screen_grade_name_dropbox_label),
                                modifier = fieldModifier.coachMarkAnchor(CoachMarkTarget.CalculatorInputs),
                                textStyle = MaterialTheme.typography.titleMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                                keepStandardHeight = true,
                            )
                        },
                    )
                }
            }
        }
    }
}

@Preview
@Composable
private fun CalculatorParametersCardPreview() = AppTheme {
    val totalPointsState = rememberTextFieldState("100")
    val pointState = rememberTextFieldState("85")
    val percentageState = rememberTextFieldState("85")
    val totalFocus = remember { FocusRequester() }
    val pointFocus = remember { FocusRequester() }
    val percentFocus = remember { FocusRequester() }

    CalculatorParametersCard(
        totalPointsState = totalPointsState,
        pointState = pointState,
        percentageState = percentageState,
        availableGradeNames = persistentListOf("A", "B", "C", "D", "F"),
        selectedGradeName = "B",
        onSelectGradeName = {},
        totalPointsFocusRequester = totalFocus,
        pointsFocusRequester = pointFocus,
        percentageFocusRequester = percentFocus,
    )
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun CalculatorParametersCardLargeFontPreview() = CalculatorParametersCardPreview()
