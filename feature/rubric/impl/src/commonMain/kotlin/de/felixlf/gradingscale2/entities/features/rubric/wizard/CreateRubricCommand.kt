package de.felixlf.gradingscale2.entities.features.rubric.wizard

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.rubric.DescriptorEdit
import de.felixlf.gradingscale2.entities.rubric.LevelsDraft
import kotlinx.collections.immutable.PersistentList

/** User intents of the create-rubric wizard; ids instead of labels so the UIModel never searches its UIState. */
internal sealed interface CreateRubricCommand {
    data class SetName(val name: String) : CreateRubricCommand

    data class SetSubject(val subject: String) : CreateRubricCommand

    data class SelectGradeScale(val gradeScaleId: String) : CreateRubricCommand

    data class UpdateCriteria(val criteria: PersistentList<Criterion>) : CreateRubricCommand

    data class UpdateLevels(val levels: LevelsDraft) : CreateRubricCommand

    data class EditDescriptor(val edit: DescriptorEdit) : CreateRubricCommand

    /** Footer Next; "Save rubric" on Review. */
    data object Next : CreateRubricCommand

    /** Footer Back, system / predictive back and Esc (OQ-7). */
    data object Back : CreateRubricCommand

    /** Desktop rail. */
    data class GoToStep(val step: WizardStep) : CreateRubricCommand

    data object FillIn : CreateRubricCommand

    /** The × in the header. */
    data object RequestClose : CreateRubricCommand

    data object KeepEditing : CreateRubricCommand

    data object Discard : CreateRubricCommand

    /** Header button and leave dialog (OQ-6). */
    data object SaveDraft : CreateRubricCommand
}
