package de.felixlf.gradingscale2.entities.sync.notice

import de.felixlf.gradingscale2.entities.rubric.RubricPart
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.device.AccountDevice
import de.felixlf.gradingscale2.entities.sync.store.DeletedWhere
import de.felixlf.gradingscale2.entities.sync.store.SetAsideGrade
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet

/**
 * One entry of "What sync changed", about the thing [subject]. A [device] always has a name; null: say "on another device".
 * It holds names of pupils, so no variant is a data class, and toString() prints kind and collection only.
 */
sealed interface SyncNotice {
    val subject: RowKey
    val device: AccountDevice?

    /**
     * Another device deleted it, and unsent changes of this one went with it. [name] is null for a thing nobody can read,
     * [evaluationName] is there only for one grade or one pupil in an evaluation.
     */
    class DeletedElsewhere(
        val id: Long,
        override val subject: RowKey,
        override val device: AccountDevice?,
        val name: String?,
        val evaluationName: String?,
        val lostGrades: Int,
        /** Changes of the thing itself and of what was below it, without [lostGrades]. */
        val otherLostChanges: Int,
    ) : SyncNotice {
        override fun toString() = describe("DeletedElsewhere")
    }

    /** Grades of one rubric whose criterion is gone. [isSeen]: the teacher pressed OK, but the only copy of them is still here. */
    class GradesSetAside(
        val id: Long,
        override val subject: RowKey,
        override val device: AccountDevice?,
        val rubricName: String?,
        val grades: ImmutableList<SetAsideGrade>,
        val isSeen: Boolean,
    ) : SyncNotice {
        override fun toString() = describe("GradesSetAside")
    }

    /** [wasDeletedHere]: this device had deleted the class and [device] uses it in [evaluationName]; else the other way round. */
    class ClassIsBack(
        val id: Long,
        override val subject: RowKey,
        override val device: AccountDevice?,
        val className: String,
        val evaluationName: String,
        val wasDeletedHere: Boolean,
    ) : SyncNotice {
        override fun toString() = describe("ClassIsBack")
    }

    /** The rubric [subject] had been deleted and [evaluationName], the first of its evaluations, needs it. */
    class RubricIsBack(
        val id: Long,
        override val subject: RowKey,
        override val device: AccountDevice?,
        val rubricName: String,
        val evaluationName: String,
        val deleted: DeletedWhere,
    ) : SyncNotice {
        override fun toString() = describe("RubricIsBack")
    }

    /**
     * [taken]: parts that came from the other device. [overruled]: parts of the other device that lost against this one (as in
     * `RubricMergeReport`). A part can be in both: some texts were taken and others not, or two merges before the OK ended
     * differently.
     */
    class RubricCombined(
        val id: Long,
        override val subject: RowKey,
        override val device: AccountDevice?,
        val rubricName: String,
        val taken: ImmutableSet<RubricPart>,
        val overruled: ImmutableSet<RubricPart>,
    ) : SyncNotice {
        override fun toString() = describe("RubricCombined")
    }

    /** A pull took levels of the rubric [subject] away and [gradeCount] stored grades still have no level. Never 0. */
    class LevelsGone(
        val id: Long,
        override val subject: RowKey,
        override val device: AccountDevice?,
        val rubricName: String,
        val gradeCount: Int,
    ) : SyncNotice {
        override fun toString() = describe("LevelsGone")
    }

    /** The rubric [subject] has evaluations that show no result, because another device deleted its grade scale. */
    class ScaleGone(
        val id: Long,
        override val subject: RowKey,
        override val device: AccountDevice?,
        val rubricName: String,
        /** One per grade with grades: no other scale can be chosen, by the rule of the rubric editor. */
        val isScaleLocked: Boolean,
    ) : SyncNotice {
        override fun toString() = describe("ScaleGone")
    }

    /**
     * The present state of a change that the server refuses, with the names of now. [name] is that of the pupil for what
     * belongs to one, of the scale for its levels, and null if nobody can tell. [code] and the collection are the only things
     * a report may contain.
     */
    class NotAccepted(
        override val subject: RowKey,
        val name: String?,
        val evaluationName: String?,
        val isDeletion: Boolean,
        val code: String,
    ) : SyncNotice {
        /** The change is from here. */
        override val device: AccountDevice? = null

        override fun toString() = describe("NotAccepted")
    }
}

private fun SyncNotice.describe(kind: String): String = "$kind(${subject.collection})"
