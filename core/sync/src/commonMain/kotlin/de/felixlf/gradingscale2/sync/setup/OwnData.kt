package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.setup.DataCounts

/**
 * Whether a side has work of a teacher, and how much: rubrics (drafts and damaged ones too), classes, pupils, evaluations,
 * and scales that are not untouched built-in ones. The untouched example rubric ([ShippedContent]), tombstones, a deleted built-in
 * scale and the calculator are none.
 */
internal object OwnData {
    fun countsOf(local: LocalContent, shipped: ShippedContent): DataCounts = countsOf(local.rows, shipped.builtIns)
        .copy(rubrics = local.storedRubrics.size - oneIf(shipped.hasUntouchedExample(local)))

    /** A row this app cannot read counts in its collection: it may be anything. */
    fun countsOf(account: AccountContent, shipped: ShippedContent): DataCounts {
        val readable = countsOf(account.items, shipped.builtIns)
        val unreadable = account.unreadableKeys.groupingBy { it.collection }.eachCount()
        return DataCounts(
            rubrics = readable.rubrics + unreadable.of(SyncCollectionType.Rubrics) - oneIf(shipped.hasUntouchedExample(account)),
            classes = readable.classes + unreadable.of(SyncCollectionType.Classes),
            students = readable.students + unreadable.of(SyncCollectionType.Students),
            evaluations = readable.evaluations + unreadable.of(SyncCollectionType.Evaluations),
            ownScales = readable.ownScales + unreadable.of(SyncCollectionType.GradeScales),
        )
    }

    fun isIn(local: LocalContent, shipped: ShippedContent): Boolean = countsOf(local, shipped) != NONE

    /** Also an account of which nothing can be read but that something is there. */
    fun isIn(account: AccountContent, shipped: ShippedContent): Boolean =
        account.hasUnreadableRows || countsOf(account, shipped) != NONE

    private fun countsOf(rows: List<SyncItem>, builtIns: BuiltInScales) = DataCounts(
        rubrics = rows.count { it is SyncItem.Rubric },
        classes = rows.count { it is SyncItem.SchoolClass },
        students = rows.count { it is SyncItem.Student },
        evaluations = rows.count { it is SyncItem.Evaluation },
        ownScales = ScaleUnit.of(rows).count { !builtIns.isUntouched(it) },
    )

    private fun oneIf(condition: Boolean): Int = if (condition) 1 else 0

    private fun Map<SyncCollectionType, Int>.of(collection: SyncCollectionType): Int = this[collection] ?: 0

    private val NONE = DataCounts(rubrics = 0, classes = 0, students = 0, evaluations = 0, ownScales = 0)
}
