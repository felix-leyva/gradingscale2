package de.felixlf.gradingscale2.entities.rubric

import arrow.core.getOrElse
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.leaves
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * The wizard's and the editor's whole working copy, kept pure so a pure-Kotlin UIModel can edit and save it and PITest
 * can verify the rules. [rubric] carries name, subject, scale id, criteria and descriptors (its id stays blank until the use case
 * generates one); [levels] stays separate because Rubric.levelMode cannot hold custom levels while one-per-grade is
 * selected (#19). Descriptors are kept for every level set seen in this session, so switching back restores them
 * (DescriptorMapper's "switching back" rule), and are pruned only when saving.
 */
@Serializable
data class RubricDraft(
    val rubric: Rubric,
    val levels: LevelsDraft = LevelsDraft(),
) {
    /**
     * True while the teacher has entered nothing: rubric fields equal [Empty]'s and [levels] is untouched
     * (LevelsDraft.isUntouched). Comparing whole drafts would fail on scales with > 7 grades, where the screen
     * auto-materialises the 4-level suggestion without any user input (KMK, 16 grades).
     * A name that was typed and then cleared again counts as untouched by design: there is nothing left to lose.
     */
    @Transient
    val isUntouched: Boolean = rubric.name.isEmpty() &&
        rubric.subject == null &&
        rubric.gradeScaleId.isEmpty() &&
        rubric.criteria.isEmpty() &&
        rubric.descriptors.isEmpty() &&
        levels.isUntouched

    /**
     * The columns the descriptor step shows. Empty while custom levels are not materialised yet (the screen
     * materialises them on entry), so no descriptor is ever written against a key that will not be saved.
     */
    fun activeLevels(gradeScale: GradeScale): ImmutableList<RubricLevel> = levels.toLevelMode(gradeScale)
        .map { levelMode -> Levels.forLevelMode(levelMode, gradeScale) }
        .getOrElse { persistentListOf() }

    /** Criteria come from CriteriaTree, which keeps sibling weights at 1.0, so Rubric's init invariant holds. */
    fun withCriteria(criteria: PersistentList<Criterion>): RubricDraft = copy(rubric = rubric.copy(criteria = criteria))

    /** Blank subject is stored as null: the review line and the DB treat "no subject" uniformly. */
    fun withBasics(name: String, subject: String): RubricDraft =
        copy(rubric = rubric.copy(name = name, subject = subject.takeUnless { it.isBlank() }))

    /**
     * Switches the scale and carries the descriptors over from [previousScale]'s active levels to the new ones
     * (DescriptorMapper.mergeMappedDescriptors). The outcome says what happened to them, so the teacher can be told.
     * [previousScale] is null when there was none (first pick) or when it was deleted. Then the rubric may have kept its
     * levels (Rubric.deletedScaleLevels); without them the texts have no order any more and are gathered in one level.
     */
    fun withGradeScale(gradeScale: GradeScale, previousScale: GradeScale?): ScaleChange {
        val switched = copy(rubric = rubric.copy(gradeScaleId = gradeScale.id, deletedScaleLevels = persistentListOf()))
        return when {
            previousScale != null -> switched.withDescriptorsFrom(activeLevels(previousScale), gradeScale)
            levels.resolvedMode(gradeScale) == LevelModeChoice.Custom -> ScaleChange(switched, ScaleChangeOutcome.LevelsUnchanged)
            rubric.deletedScaleLevels.isNotEmpty() ->
                switched.withDescriptorsFrom(Levels.forCustomLevels(rubric.deletedScaleLevels), gradeScale)
            else -> switched.withGatheredDescriptors(gradeScale)
        }
    }

    /**
     * Stores [newLevels] and maps descriptors only when the active level keys change (mode switch, preset, add or
     * remove). Typing a name or a start keeps the keys, so the per-keystroke path is a plain copy.
     * [previousScale] differs from [gradeScale] only when the scale was switched while its levels did not exist yet
     * (custom levels still to be suggested): [withGradeScale] had no target then, so the descriptors are mapped here.
     * After an empty list of custom levels, the texts that can be moved are the ones on the grades: the teacher had removed
     * all levels and then wrote one per grade.
     */
    fun withLevels(newLevels: LevelsDraft, gradeScale: GradeScale, previousScale: GradeScale = gradeScale): ScaleChange {
        val hadEmptyList = levels.customLevels?.isEmpty() == true && newLevels.resolvedMode(gradeScale) == LevelModeChoice.Custom
        val sourceLevels = if (hadEmptyList) Levels.forGradeScale(previousScale) else activeLevels(previousScale)
        return copy(levels = newLevels).withDescriptorsFrom(sourceLevels, gradeScale)
    }

    /** Delegates to DescriptorEdits.applyTo, so wizard and editor persist identical lists. Leaf-only (require). */
    fun withDescriptorEdit(edit: DescriptorEdit): RubricDraft = copy(rubric = DescriptorEdits.applyTo(rubric, edit))

    /** Leaves in rubric order × active levels in column order whose text is blank (DescriptorResolver's rule). */
    fun emptyDescriptorCells(gradeScale: GradeScale): ImmutableList<DescriptorCell> {
        val levelKeys = activeLevels(gradeScale).map { it.key }
        val writtenCells = rubric.descriptors
            .filter { it.text.isNotBlank() }
            .map { DescriptorCell(it.criterionId, it.levelKey) }
            .toSet()
        return rubric.criteria.leaves()
            .flatMap { leaf -> levelKeys.map { levelKey -> DescriptorCell(leaf.id, levelKey) } }
            .filterNot { it in writtenCells }
            .toImmutableList()
    }

    /**
     * What is persisted: levelMode = levels.toLevelMode(scale) (falls back to the rubric's current mode while custom
     * levels are not materialised), gradeScaleId = [gradeScale].id, descriptors pruned to leaf × active level keys so
     * the stored rubric equals what the wizard showed, isDraft as given. The scale exists, so no levels of a deleted one
     * are kept.
     */
    fun toRubricForSave(gradeScale: GradeScale, isDraft: Boolean): Rubric {
        val levelMode = levels.toLevelMode(gradeScale).getOrElse { rubric.levelMode }
        val activeKeys = Levels.forLevelMode(levelMode, gradeScale).map { it.key }.toSet()
        return rubric.copy(
            gradeScaleId = gradeScale.id,
            levelMode = levelMode,
            descriptors = rubric.descriptors
                .filter { it.criterionId in rubric.leafCriterionIds && it.levelKey in activeKeys }
                .toPersistentList(),
            isDraft = isDraft,
            deletedScaleLevels = persistentListOf(),
        )
    }

    private fun withDescriptorsFrom(sourceLevels: ImmutableList<RubricLevel>, gradeScale: GradeScale): ScaleChange {
        val targetLevels = activeLevels(gradeScale)
        if (sourceLevels.map { it.key } == targetLevels.map { it.key }) return ScaleChange(this, ScaleChangeOutcome.LevelsUnchanged)
        val merge = DescriptorMapper.mergeMappedDescriptors(rubric.descriptors, sourceLevels, targetLevels)
        val outcome = ScaleChangeClassifier.classify(merge, sourceLevels, targetLevels, rubric.leafCriterionIds)
        return ScaleChange(withDescriptors(merge), outcome)
    }

    private fun withGatheredDescriptors(gradeScale: GradeScale): ScaleChange {
        val targetLevels = activeLevels(gradeScale)
        val merge = DescriptorGatherer.gather(rubric.descriptors, targetLevels)
        val outcome = ScaleChangeClassifier.classifyGathered(merge, targetLevels, rubric.leafCriterionIds)
        return ScaleChange(withDescriptors(merge), outcome)
    }

    private fun withDescriptors(merge: DescriptorMerge): RubricDraft =
        copy(rubric = rubric.copy(descriptors = merge.descriptors.toPersistentList()))

    companion object {
        /** Blank id/name, no criteria, scale chosen later: the wizard's start state. */
        val Empty: RubricDraft = RubricDraft(
            rubric = Rubric(id = "", name = "", gradeScaleId = "", criteria = persistentListOf()),
        )

        /**
         * Editor working copy of a stored rubric. The levels mirror the stored LevelMode with an explicit mode choice
         * (never a suggestion), so activeLevels needs no localised names and toRubricForSave writes the same levels
         * back (round trip).
         */
        fun fromRubric(rubric: Rubric): RubricDraft = RubricDraft(
            rubric = rubric,
            levels = when (val levelMode = rubric.levelMode) {
                LevelMode.OnePerGrade -> LevelsDraft(modeChoice = LevelModeChoice.OnePerGrade)
                is LevelMode.Custom -> LevelsDraft(modeChoice = LevelModeChoice.Custom, customLevels = levelMode.levels)
            },
        )
    }
}
