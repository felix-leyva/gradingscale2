package de.felixlf.gradingscale2.entities.examples

import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.collections.immutable.toPersistentList

/**
 * Tells the example of a new install from one the teacher has changed. A text of an older app version counts as changed.
 */
class UntouchedExample(shipped: ImmutableList<BundledExample>) {
    private val installed: ImmutableSet<Rubric> = shipped
        .mapNotNull { it.rubric.toRubric(ExampleRubricId.PREINSTALLED, it.gradeScaleId).getOrNull() }
        .map { it.withSortedDescriptors() }
        .toImmutableSet()

    /**
     * Only the content. Whoever asks has to know whether an evaluation uses the rubric. The whole object is compared, so that
     * a new field of [Rubric] counts by itself.
     */
    fun isUntouched(rubric: Rubric): Boolean = rubric.withSortedDescriptors() in installed

    /** The database gives them back in an order of its own. */
    private fun Rubric.withSortedDescriptors(): Rubric =
        copy(descriptors = descriptors.sortedWith(compareBy({ it.criterionId }, { it.levelKey }, { it.text })).toPersistentList())
}
