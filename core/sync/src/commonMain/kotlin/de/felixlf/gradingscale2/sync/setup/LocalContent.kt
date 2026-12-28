package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.store.StoredRubric
import de.felixlf.gradingscale2.entities.rubric.RubricStructureValidator
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toImmutableSet

/**
 * Everything this device has stored. [rows] are all rows that can be read; [storedRubrics] are all rubrics, the damaged
 * ones too. Not a data class: the rows hold names.
 */
internal class LocalContent(
    val rows: ImmutableList<SyncItem>,
    val storedRubrics: ImmutableList<StoredRubric>,
) {
    val rowsByKey: ImmutableMap<RowKey, SyncItem> = rows.associateBy { it.key }.toImmutableMap()

    val rubricsById: ImmutableMap<String, StoredRubric> = storedRubrics.associateBy { it.id }.toImmutableMap()

    /** Readable rubrics with ids that can be rewritten. All others keep every reference as it is. */
    val movableRubrics: ImmutableList<SyncItem.Rubric> = rows.filterIsInstance<SyncItem.Rubric>()
        .filter { RubricStructureValidator.isValid(it.rubric) }
        .sortedWith(compareBy({ it.sortKey }, { it.rubric.id }))
        .toImmutableList()

    /** Scales which a rubric that cannot be rewritten points at. They must never go. */
    val pinnedScaleIds: ImmutableSet<String> = movableRubrics.map { it.rubric.id }.toSet().let { movable ->
        storedRubrics.filterNot { it.id in movable }.map { it.gradeScaleId }.toImmutableSet()
    }

    /** Also of damaged rubrics, which are no [rows]: they are alive here all the same. */
    val storedKeys: ImmutableSet<RowKey> =
        (rowsByKey.keys + storedRubrics.map { RowKey(SyncCollectionType.Rubrics, persistentListOf(it.id)) }).toImmutableSet()

    init {
        val referred = rows.filterIsInstance<SyncItem.Evaluation>().map { it.rubricId } +
            rows.filterIsInstance<SyncItem.Rubric>().map { it.rubric.id }
        require(referred.all { it in rubricsById }) { "Every stored rubric has to be named, or its grades look stale" }
    }
}
