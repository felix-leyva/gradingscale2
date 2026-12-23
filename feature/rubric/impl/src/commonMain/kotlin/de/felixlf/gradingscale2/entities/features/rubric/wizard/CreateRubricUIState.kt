package de.felixlf.gradingscale2.entities.features.rubric.wizard

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.leaves
import de.felixlf.gradingscale2.entities.rubric.DescriptorCell
import de.felixlf.gradingscale2.entities.rubric.LevelsDraft
import de.felixlf.gradingscale2.entities.rubric.RubricLevel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toImmutableList

/**
 * Continuous screen state. Derived values are stored vals so the builder tests cover them synchronously.
 * [gradeScale] null with [isLoading] false = the user has no grading scale, or [isGradeScaleDeleted]: the one of this
 * rubric is gone (only then Basics cannot proceed).
 */
internal data class CreateRubricUIState(
    val isLoading: Boolean,
    val step: WizardStep,
    val name: String,
    val subject: String,
    val gradeScales: ImmutableList<GradeScale>,
    val gradeScale: GradeScale?,
    val isGradeScaleDeleted: Boolean,
    val criteria: PersistentList<Criterion>,
    val levelsDraft: LevelsDraft,
    val levels: ImmutableList<RubricLevel>,
    val descriptors: ImmutableList<Descriptor>,
    val emptyDescriptorCells: ImmutableList<DescriptorCell>,
    val isLeaveDialogOpen: Boolean,
    val isSaving: Boolean,
) {
    /** Marked only (red outline + "Name missing"), never blocks (epic: mark, don't block). */
    val isNameMissing: Boolean = name.isBlank()

    /** One level per grade (every active level is a grade) → "grade 5" wording in Descriptors and Review texts. */
    val isGradeMode: Boolean = levels.isNotEmpty() && levels.all { it.grade != null }

    val levelsValid: Boolean = gradeScale?.let { levelsDraft.canProceed(it) } ?: false

    /** False only on Basics without any scale, on Levels with invalid levels, or while saving. */
    val canProceed: Boolean = !isSaving && when (step) {
        WizardStep.Basics -> gradeScale != null
        WizardStep.Levels -> levelsValid
        else -> true
    }

    /** Without a scale nothing could be stored that the editor can open (OQ-3). */
    val canSaveDraft: Boolean = gradeScale != null && !isSaving

    val stepStates: ImmutableList<WizardStepState> = WizardStep.entries.map { candidate ->
        WizardStepState(
            step = candidate,
            isDone = candidate < step,
            isCurrent = candidate == step,
            isEnabled = WizardStepNavigator.canEnter(candidate, step, gradeScale != null, levelsValid),
        )
    }.toImmutableList()

    /** Null → "New rubric" in the leave dialog body. */
    val leaveDialogTitleName: String? = name.takeUnless { it.isBlank() }

    val descriptorTotal: Int = criteria.leaves().size * levels.size

    val descriptorsWritten: Int = descriptorTotal - emptyDescriptorCells.size
}
