package de.felixlf.gradingscale2.features.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.settings_chosen_grade_description
import de.felixlf.gradingscale2.core.ui.resources.settings_chosen_grade_example
import de.felixlf.gradingscale2.core.ui.resources.settings_chosen_grade_highest
import de.felixlf.gradingscale2.core.ui.resources.settings_chosen_grade_lowest
import de.felixlf.gradingscale2.core.ui.resources.settings_chosen_grade_middle
import de.felixlf.gradingscale2.core.ui.resources.settings_chosen_grade_title
import de.felixlf.gradingscale2.entities.features.settings.ChosenGradeOption
import de.felixlf.gradingscale2.entities.features.settings.SettingsCommand
import de.felixlf.gradingscale2.entities.features.settings.SettingsUIState
import de.felixlf.gradingscale2.entities.settings.ChosenGradePercentage
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.utils.localizedDecimals
import org.jetbrains.compose.resources.stringResource

/** Which percentage the calculators fill in for a grade that is chosen by name, each option with what it does to one example. */
@Composable
internal fun ChosenGradeSection(uiState: SettingsUIState, modifier: Modifier = Modifier, onCommand: (SettingsCommand) -> Unit = {}) {
    Column(modifier = modifier) {
        Text(
            text = stringResource(Res.string.settings_chosen_grade_title),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.padding(bottom = 4.dp).semantics { heading() },
        )
        Text(
            text = stringResource(
                Res.string.settings_chosen_grade_description,
                uiState.exampleStart.localizedDecimals(),
                uiState.exampleNext.localizedDecimals(),
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(Modifier.selectableGroup()) {
            uiState.options.forEach { option ->
                ChosenGradeRow(option, onSelect = { onCommand(SettingsCommand.ChooseGradePercentage(option.option)) })
            }
        }
    }
}

/** The whole row is the radio button. With large text its example goes below the label. */
@Composable
private fun ChosenGradeRow(option: ChosenGradeOption, onSelect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = option.isSelected, role = Role.RadioButton, onClick = onSelect)
            .heightIn(min = 52.dp)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = option.isSelected, onClick = null)
        FlowRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = labelOf(option.option), style = MaterialTheme.typography.bodyLarge.copy(hyphens = Hyphens.Auto))
            Text(
                text = stringResource(Res.string.settings_chosen_grade_example, option.exampleText.localizedDecimals()),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun labelOf(option: ChosenGradePercentage): String = stringResource(
    when (option) {
        ChosenGradePercentage.Lowest -> Res.string.settings_chosen_grade_lowest
        ChosenGradePercentage.Middle -> Res.string.settings_chosen_grade_middle
        ChosenGradePercentage.Highest -> Res.string.settings_chosen_grade_highest
    },
)

@Composable
private fun ChosenGradeSectionPreview(darkTheme: Boolean, chosenGrade: ChosenGradePercentage) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        ChosenGradeSection(settingsPreviewState(chosenGrade), modifier = Modifier.padding(24.dp))
    }
}

@Preview(widthDp = 390)
@Composable
private fun ChosenGradeSectionLightPreview() = ChosenGradeSectionPreview(darkTheme = false, ChosenGradePercentage.Lowest)

@Preview(widthDp = 390)
@Composable
private fun ChosenGradeSectionDarkPreview() = ChosenGradeSectionPreview(darkTheme = true, ChosenGradePercentage.Middle)

@Preview(widthDp = 320, fontScale = 2f, locale = "de")
@Composable
private fun ChosenGradeSectionHugeFontPreview() = ChosenGradeSectionPreview(darkTheme = false, ChosenGradePercentage.Highest)
