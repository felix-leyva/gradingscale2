package de.felixlf.gradingscale2.entities.sync.store

import de.felixlf.gradingscale2.entities.rubric.RubricPart
import de.felixlf.gradingscale2.entities.sync.RowKey
import kotlinx.collections.immutable.ImmutableSet

/**
 * What the engine tells the teacher about [subject]; `SyncNotice` is the same as a screen reads it. Not data classes: they
 * hold names. How many changes or grades were lost is not told but counted when the notice is read, so that a pull that runs
 * twice cannot count twice.
 */
sealed interface NewNotice {
    val subject: RowKey

    /** The lost changes are the `DISCARDED` entries whose cause is the server key of [subject]. */
    class DeletedElsewhere(override val subject: RowKey, val name: String?, val evaluationName: String?) : NewNotice

    /** [subject] is the rubric. The grades are those of it in [SetAsideGrades]: call it after every put there. */
    class GradesSetAside(override val subject: RowKey) : NewNotice

    /** [evaluationName]: the first evaluation of the class, which is why it is back. */
    class ClassIsBack(
        override val subject: RowKey,
        val className: String,
        val evaluationName: String,
        val wasDeletedHere: Boolean,
    ) : NewNotice

    /**
     * An evaluation needs the deleted rubric [subject]. Which one is looked up when the notice is read, because a later page may
     * bring it.
     */
    class RubricIsBack(override val subject: RowKey, val rubricName: String, val deleted: DeletedWhere) : NewNotice

    class RubricCombined(
        override val subject: RowKey,
        val rubricName: String,
        val taken: ImmutableSet<RubricPart>,
        val overruled: ImmutableSet<RubricPart>,
    ) : NewNotice

    /**
     * [subject] is the rubric. [levelKeys] are the levels this pull took away (grade ids or custom level ids), so that what
     * the teacher changes here later is never told as the other device's doing. No count: it is made when the notice is read.
     */
    class LevelsGone(
        override val subject: RowKey,
        val rubricName: String,
        val levelKeys: ImmutableSet<String>,
    ) : NewNotice

    /** The scale [gradeScaleId] of the rubric [subject] was deleted elsewhere. */
    class ScaleGone(
        override val subject: RowKey,
        val rubricName: String,
        val gradeScaleId: String,
    ) : NewNotice
}
