package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.rubric.DescriptorEdit
import kotlinx.collections.immutable.PersistentList

/** User intents of the editor; ids instead of labels so the UIModel never searches its UIState. */
internal sealed interface EditRubricCommand {
    /** The route argument arrives as a command (overview pattern), so the Koin constructor stays default-free. */
    data class Load(val rubricId: String) : EditRubricCommand

    /** What another device must not replace while the teacher is at it. A choice with one tap is over at once, so it is none. */
    sealed interface Typing : EditRubricCommand

    data class SetName(val name: String) : Typing

    data class SelectGradeScale(val gradeScaleId: String) : EditRubricCommand

    /** Snackbar Undo: switches back without announcing again (board behaviour). */
    data class UndoScaleChange(val previousGradeScaleId: String) : EditRubricCommand

    /** Every tree change, including the tree's own Undo, which re-sends the previous criteria with the same ids. */
    data class UpdateCriteria(val criteria: PersistentList<Criterion>) : Typing

    data class EditDescriptor(val edit: DescriptorEdit) : Typing

    /** [copyName] is resolved in composition ("Oral exam (copy)") so the UIModel needs no string resource. */
    data class Duplicate(val copyName: String) : EditRubricCommand

    /**
     * Stores the deleted scale of this rubric again. [fallbackName] is resolved in composition and used where the name of
     * the scale was not kept.
     */
    data class RestoreScale(val fallbackName: String) : EditRubricCommand

    /**
     * Saves pending edits first, then opens the form for a new evaluation: that one is created from the stored rubric.
     * A draft is published by this, also if the form is then cancelled, because the other forms offer no drafts.
     */
    data object UseForEvaluation : EditRubricCommand

    /**
     * Saves pending edits first, then opens the share window: it reads the stored rubric. Unlike [UseForEvaluation] a
     * draft stays one, and the window says why it cannot be shared.
     */
    data object Share : EditRubricCommand

    /** Confirmed by the teacher. Edits that are not saved yet go with the rubric, or are saved as usual if it stays. */
    data object DeleteRubric : EditRubricCommand

    /** The screen was hidden: writes what is not saved yet without waiting for the pause in typing. */
    data object SaveNow : EditRubricCommand

    /** The screen is shown, for the first time or again: [SaveNow], and a look at what others stored meanwhile. */
    data object Shown : EditRubricCommand

    /** "OK" on the note about another device's changes. */
    data class ConfirmNote(val note: OtherDeviceNote) : EditRubricCommand

    /** Header arrow, Esc and system back once EditorBackResolver says so. */
    data object Back : EditRubricCommand
}
