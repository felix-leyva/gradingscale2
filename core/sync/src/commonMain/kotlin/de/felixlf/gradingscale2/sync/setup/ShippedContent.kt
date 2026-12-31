package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.examples.BundledExample
import de.felixlf.gradingscale2.entities.examples.ExampleRubricId
import de.felixlf.gradingscale2.entities.examples.UntouchedExample
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** What the app itself brings, so that "nobody touched it" has one answer for counting and for combining. */
internal class ShippedContent(val scales: ImmutableList<GradeScale>, examples: ImmutableList<BundledExample>) {
    val builtIns: BuiltInScales = BuiltInScales(scales)
    private val untouchedExample = UntouchedExample(examples)

    /** Untouched means that no evaluation uses it either: its grades would be the teacher's work. */
    fun hasUntouchedExample(local: LocalContent): Boolean = isUntouched(local.rowsByKey[EXAMPLE], local.rows)

    /** An evaluation that this app cannot read may be one of the example. */
    fun hasUntouchedExample(account: AccountContent): Boolean =
        !account.mayHideEvaluations && isUntouched(account.item(EXAMPLE), account.items)

    /** The place in the list is not compared: it is the time of the install. */
    private fun isUntouched(example: SyncItem?, rows: List<SyncItem>): Boolean = example is SyncItem.Rubric &&
        example.sourceShareId == null &&
        untouchedExample.isUntouched(example.rubric) &&
        rows.none { it is SyncItem.Evaluation && it.rubricId == ExampleRubricId.PREINSTALLED }

    companion object {
        /** The same on every device, so two devices that never met have a row under it. */
        val EXAMPLE = RowKey(SyncCollectionType.Rubrics, persistentListOf(ExampleRubricId.PREINSTALLED))
    }
}
