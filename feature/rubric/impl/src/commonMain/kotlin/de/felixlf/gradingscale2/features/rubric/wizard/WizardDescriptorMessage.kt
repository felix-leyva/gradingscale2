package de.felixlf.gradingscale2.features.rubric.wizard

import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_scale_changed_gathered
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_descriptors_joined
import de.felixlf.gradingscale2.core.ui.resources.rubric_wizard_descriptors_restored
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricUIEvent
import de.felixlf.gradingscale2.entities.rubric.ScaleChangeOutcome
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString

/**
 * Resolved off composition, inside the snackbar's own coroutine. "Gathered" has the editor's text and is only possible
 * after a saved wizard was too long to keep its scale. The reducer never announces the rest (isAnnouncedInWizard).
 */
internal suspend fun wizardDescriptorMessage(event: CreateRubricUIEvent.DescriptorsMoved): String = when (val outcome = event.outcome) {
    is ScaleChangeOutcome.DescriptorsJoined ->
        getPluralString(Res.plurals.rubric_wizard_descriptors_joined, outcome.joinedCount, outcome.joinedCount)
    ScaleChangeOutcome.DescriptorsRestored -> getString(Res.string.rubric_wizard_descriptors_restored)
    is ScaleChangeOutcome.DescriptorsGathered -> getString(Res.string.rubric_editor_scale_changed_gathered, outcome.levelName)
    ScaleChangeOutcome.DescriptorsCopied,
    ScaleChangeOutcome.LevelsUnchanged,
    ScaleChangeOutcome.NoDescriptors,
    -> error("The wizard does not announce $outcome")
}
