package de.felixlf.gradingscale2.entities.features.rubric.editor

import de.felixlf.gradingscale2.entities.examples.ExampleRubricId
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.rubric.RubricLevel
import de.felixlf.gradingscale2.entities.usecases.rubric.CriterionGradeCount
import de.felixlf.gradingscale2.entities.usecases.rubric.RubricUsage
import de.felixlf.gradingscale2.entities.usecases.sync.SyncWord
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf

/**
 * Continuous editor state; every derived value is a stored val, tested synchronously in EditRubricUIStateBuilderTest.
 * [usage] null = not loaded yet. [deleteImpacts] holds stored criteria only and stays empty while the rubric is not in
 * use. [levelsComeFromScale] comes from the stored mode choice, not from the scale, so an in-use one-per-grade rubric
 * stays locked even when its scale was deleted: its grade keys belong to that scale.
 */
internal data class EditRubricUIState(
    val isLoading: Boolean,
    val isMissing: Boolean,
    val rubricId: String,
    val name: String = "",
    val gradeScales: ImmutableList<GradeScale> = persistentListOf(),
    val gradeScale: GradeScale? = null,
    val levelsComeFromScale: Boolean = false,
    val criteria: PersistentList<Criterion> = persistentListOf(),
    val levels: ImmutableList<RubricLevel> = persistentListOf(),
    val descriptors: ImmutableList<Descriptor> = persistentListOf(),
    val usage: RubricUsage? = null,
    val deleteImpacts: ImmutableMap<String, CriterionGradeCount> = persistentMapOf(),
    val saveStatus: SaveStatus = SaveStatus.Saved,
    /** What the save state may add about sync; [saveStatus] wins over it unless everything is saved. */
    val syncWord: SyncWord = SyncWord.Unsaid,
    val isBusy: Boolean = false,
    val evaluationBlocker: EvaluationBlocker? = null,
    /** The rubric names a scale that does not exist any more. */
    val isGradeScaleDeleted: Boolean = false,
    /** Enough of the deleted scale is known to store it again. */
    val canRestoreScale: Boolean = false,
) {
    /** "Saving…" and "Not saved" always win over a sync word. */
    val shownSyncWord: SyncWord = if (saveStatus == SaveStatus.Saved) syncWord else SyncWord.Unsaid

    /** An example of the app, preinstalled or imported: the editor says that it is not official. */
    val isExample: Boolean = ExampleRubricId.isExample(rubricId)

    /** Marked only (red outline + "Name missing"), never blocking (design note "Missing things"). */
    val isNameMissing: Boolean = name.isBlank()
    val isInUse: Boolean = usage?.isInUse == true

    /** Lock icon + note: the levels come from the scale and grades already use them. */
    val isScaleLocked: Boolean = ScaleLockRule.isLocked(usage, levelsComeFromScale)
    val canChangeScale: Boolean = ScaleLockRule.canChange(usage, levelsComeFromScale) && !isBusy

    /** Existing evaluations change nothing: the button always creates a new one, and nobody could be graded in it. */
    val canUseForEvaluation: Boolean = evaluationBlocker == null
    val isGradeMode: Boolean = levels.isNotEmpty() && levels.all { it.grade != null }

    /**
     * The impact to confirm before an edit deletes the grades of [criterionId] (delete, or its first sub-criterion), or
     * null to make the edit at once (new or ungraded criteria, or the rubric is not in use). Pure, so the
     * confirmation rule is unit-tested instead of living in a composable.
     */
    fun deleteImpactFor(criterionId: String): CriterionGradeCount? = deleteImpacts[criterionId]?.takeIf { it.hasGrades }
}
