package de.felixlf.gradingscale2.features.rubric.a11y

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardStep
import de.felixlf.gradingscale2.entities.rubric.LevelModeChoice
import de.felixlf.gradingscale2.entities.rubric.LevelsDraft
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsPreviewData
import de.felixlf.gradingscale2.features.rubric.wizard.CreateRubricContent
import de.felixlf.gradingscale2.features.rubric.wizard.GradeScaleSheetContent
import de.felixlf.gradingscale2.features.rubric.wizard.LeaveWizardContent
import de.felixlf.gradingscale2.features.rubric.wizard.WizardPreviewData

private val customLevels = LevelsPreviewData.customDraft(70, 50, 23, 0)
private val sixteenLevels = LevelsDraft(modeChoice = LevelModeChoice.OnePerGrade)

/** Wizard steps 1–5 (incl. custom levels and the 16-level KMK scale), the scale sheet and the leave sheet / dialog. */
internal fun rubricA11yWizardScreens(): List<RubricA11yScreen> = wizardSteps(CriteriaTreeLayout.Phone) +
    wizardSteps(CriteriaTreeLayout.Desktop) +
    listOf(
        RubricA11yScreen.phone("wizard-scale-sheet", RubricA11yFrame.PhoneSheet) {
            GradeScaleSheetContent(
                gradeScales = WizardPreviewData.scales,
                selectedId = WizardPreviewData.scales.first().id,
                subtitle = null,
                onSelect = {},
                onClose = {},
            )
        },
        RubricA11yScreen.phone("wizard-leave-sheet", RubricA11yFrame.PhoneSheet) {
            LeaveWizardContent(
                WizardPreviewData.NAME,
                canSaveDraft = true,
                isDesktop = false,
                onSaveDraft = {},
                onKeepEditing = {},
                onDiscard = {},
            )
        },
        RubricA11yScreen.desktop("wizard-leave-dialog", RubricA11yFrame.DesktopDialog(maxWidthDp = 440)) {
            LeaveWizardContent(
                WizardPreviewData.NAME,
                canSaveDraft = true,
                isDesktop = true,
                onSaveDraft = {},
                onKeepEditing = {},
                onDiscard = {},
            )
        },
    )

private fun wizardSteps(layout: CriteriaTreeLayout): List<RubricA11yScreen> {
    val prefix = if (layout == CriteriaTreeLayout.Desktop) "wizard-desktop" else "wizard-phone"
    fun factory(name: String, content: @Composable () -> Unit): RubricA11yScreen = when (layout) {
        CriteriaTreeLayout.Desktop -> RubricA11yScreen.desktop(name, content = content)
        CriteriaTreeLayout.Phone -> RubricA11yScreen.phone(name, content = content)
    }
    return listOf(
        factory("$prefix-1-basics") { WizardScreen(WizardStep.Basics, layout) },
        factory("$prefix-2-criteria") { WizardScreen(WizardStep.Criteria, layout) },
        factory("$prefix-3-levels-custom") { WizardScreen(WizardStep.Levels, layout, levels = customLevels) },
        factory("$prefix-3-levels-16") { WizardScreen(WizardStep.Levels, layout, levels = sixteenLevels, kmk = true) },
        factory("$prefix-4-descriptors") { WizardScreen(WizardStep.Descriptors, layout) },
        factory("$prefix-5-review") { WizardScreen(WizardStep.Review, layout) },
    )
}

@Composable
private fun WizardScreen(step: WizardStep, layout: CriteriaTreeLayout, levels: LevelsDraft = LevelsDraft(), kmk: Boolean = false) {
    CreateRubricContent(
        uiState = WizardPreviewData.state(
            step = step,
            gradeScale = if (kmk) LevelsPreviewData.kmk else LevelsPreviewData.grundschule,
            levels = levels,
        ),
        layout = layout,
        overlay = null,
        onCommand = {},
        onOverlayChange = {},
    )
}
