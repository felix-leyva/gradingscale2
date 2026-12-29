package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.collections.immutable.toPersistentList

/**
 * Rebuilds the deleted scale of a rubric with its old ids, so that the stored grades count again. The levels come from one
 * copy only, never from a mix. Shipped values win only where the copy does not contradict them, so a built-in scale that the
 * teacher edited keeps the teacher's values.
 */
object DeletedScaleRestore {
    /** Every scale that a release could create has these. */
    private const val TOTAL_POINTS = 10.0

    /**
     * Null = nothing to rebuild it from. [siblings]: other rubrics, of which only those on the same scale count.
     * [gradedLevelKeys]: the levels of the grades given with [rubric]; a source that is not its own must have them all, as
     * those of its texts. [fallbackName] is for a scale that is not [shipped], because its name was not kept.
     */
    fun scaleFor(
        rubric: Rubric,
        siblings: ImmutableList<Rubric>,
        shipped: ImmutableList<GradeScale>,
        fallbackName: String,
        gradedLevelKeys: ImmutableSet<String> = persistentSetOf(),
    ): RestorableScale? {
        val neededKeys = neededLevelKeys(rubric, gradedLevelKeys)
        val shippedScale = shipped.firstOrNull { it.id == rubric.gradeScaleId }
        val copy = bestCopy(copyIn(rubric), copiesIn(siblings, rubric, neededKeys))
        return when {
            copy == null -> shippedScale?.takeIf { it.hasGrades(neededKeys) }?.let { RestorableScale(it, isExact = false) }
            !DeletedScaleCopy.isExact(copy) && shippedScale != null && DeletedScaleCopy.isRoundingOf(copy, Levels.copyOf(shippedScale)) ->
                RestorableScale(shippedScale, isExact = false)
            else -> RestorableScale(
                scale = scaleOf(copy, id = rubric.gradeScaleId, name = shippedScale?.gradeScaleName ?: fallbackName),
                isExact = DeletedScaleCopy.isExact(copy),
            )
        }
    }

    private fun GradeScale.hasGrades(ids: Set<String>): Boolean = grades.map { it.uuid }.containsAll(ids)

    /** The rubric's own copy, unless another one is the same before it was rounded. */
    private fun bestCopy(own: ImmutableList<CustomLevel>?, others: List<ImmutableList<CustomLevel>>): ImmutableList<CustomLevel>? {
        val exactOthers = others.filter(DeletedScaleCopy::isExact)
        return when {
            own == null -> exactOthers.firstOrNull() ?: others.firstOrNull()
            DeletedScaleCopy.isExact(own) -> own
            else -> exactOthers.firstOrNull { DeletedScaleCopy.isRoundingOf(own, it) } ?: own
        }
    }

    private fun copiesIn(siblings: List<Rubric>, rubric: Rubric, neededKeys: Set<String>): List<ImmutableList<CustomLevel>> = siblings
        .filter { it.id != rubric.id && it.gradeScaleId == rubric.gradeScaleId }
        .sortedBy { it.id }
        .mapNotNull(::copyIn)
        .filter { copy -> copy.map { it.id }.containsAll(neededKeys) }

    private fun copyIn(rubric: Rubric): ImmutableList<CustomLevel>? = rubric.deletedScaleLevels
        .takeIf { rubric.levelMode == LevelMode.OnePerGrade && DeletedScaleCopy.isValid(it) }

    /** Own levels do not depend on the grades of the scale. */
    private fun neededLevelKeys(rubric: Rubric, gradedLevelKeys: Set<String>): ImmutableSet<String> = when (rubric.levelMode) {
        is LevelMode.Custom -> persistentSetOf()
        LevelMode.OnePerGrade -> (
            gradedLevelKeys + rubric.descriptors
                .filter { it.criterionId in rubric.leafCriterionIds && it.text.isNotBlank() }
                .map { it.levelKey }
            ).toImmutableSet()
    }

    private fun scaleOf(copy: ImmutableList<CustomLevel>, id: String, name: String) = GradeScale(
        id = id,
        gradeScaleName = name,
        totalPoints = TOTAL_POINTS,
        grades = copy
            .map { Grade(namedGrade = it.name, percentage = it.startPercent, idOfGradeScale = id, nameOfScale = name, uuid = it.id) }
            .toPersistentList(),
    )
}
