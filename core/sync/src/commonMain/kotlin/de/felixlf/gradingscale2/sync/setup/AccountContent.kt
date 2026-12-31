package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.KnownRow
import de.felixlf.gradingscale2.entities.sync.transport.PullPage
import de.felixlf.gradingscale2.sync.RemoteContent
import de.felixlf.gradingscale2.sync.RemoteRow
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toImmutableSet

/**
 * All rows of the account, as one look has read them. A row this app cannot read, also one of a newer schema, has no
 * [item]. A tombstone counts whatever its schema: without it the first pull would delete the row here.
 *
 * But the engine applies what it can decode of a newer schema, and what stays here is written over such a row one day. So
 * whether the account differs is asked of [appliedItem], and what is recorded as known or deleted there only of [item].
 */
internal class AccountContent private constructor(
    private val rows: ImmutableMap<RowKey, RemoteRow>,
    /** Rows whose key this app cannot even name. */
    private val unnamedRows: Int,
) {
    val items: ImmutableList<SyncItem> = rows.values.mapNotNull { readable(it)?.item }.toImmutableList()

    /** What the first pull can write here: also the rows of a newer schema, without the fields that this app does not know. */
    val appliedItems: ImmutableList<SyncItem> = rows.values.mapNotNull { decoded(it)?.item }.toImmutableList()

    val unreadableKeys: ImmutableSet<RowKey> =
        rows.filterValues { it.content !is RemoteContent.Tombstone && readable(it) == null }.keys.toImmutableSet()

    val hasRows: Boolean = rows.isNotEmpty() || unnamedRows > 0

    val hasUnreadableRows: Boolean = unreadableKeys.isNotEmpty() || unnamedRows > 0

    /**
     * Nobody can tell whose scale such a grade is, so no scale is known to be complete. Rows whose key cannot be named are
     * not looked at: rule 10 may then pair with a scale that has one more grade, and only what is equal here moves to it.
     */
    val hasUnreadableGrades: Boolean = unreadableKeys.any { it.collection == SyncCollectionType.Grades }

    /** Any such row may be a rubric which uses a scale. A row whose key cannot be named counts, because rule 5 deletes. */
    val mayHideRubrics: Boolean = unnamedRows > 0 || unreadableKeys.any { it.collection == SyncCollectionType.Rubrics }

    /**
     * Any such row may be one more grade of a scale that looks untouched: its key does not name the scale. A grade of a newer
     * schema does not count, as [appliedItems] has it with its scale.
     */
    val mayHideGrades: Boolean =
        unnamedRows > 0 || unreadableKeys.any { it.collection == SyncCollectionType.Grades && isMalformed(it) }

    /** Any such row may be an evaluation of the example. As [mayHideRubrics]. */
    val mayHideEvaluations: Boolean = unnamedRows > 0 || unreadableKeys.any { it.collection == SyncCollectionType.Evaluations }

    fun item(key: RowKey): SyncItem? = rows[key]?.let { readable(it)?.item }

    fun appliedItem(key: RowKey): SyncItem? = rows[key]?.let { decoded(it)?.item }

    fun isDeleted(key: RowKey): Boolean = rows[key]?.content is RemoteContent.Tombstone

    fun isUnreadable(key: RowKey): Boolean = key in unreadableKeys

    /** Unreadable, and not even [appliedItem] tells what the account has: such a row cannot be compared with one here. */
    fun isMalformed(key: RowKey): Boolean = isUnreadable(key) && appliedItem(key) == null

    /** What the take-over records as known of this row; null if it has nothing that could be compared later. */
    fun knownRow(key: RowKey): KnownRow? {
        val row = rows[key] ?: return null
        val content = row.content
        return if (content is RemoteContent.Tombstone) content.asKnown(before = null) else readable(row)?.asKnown()
    }

    private fun readable(row: RemoteRow): RemoteContent.Upsert? = decoded(row)?.takeUnless { row.isNewerSchema }

    private fun decoded(row: RemoteRow): RemoteContent.Upsert? = row.content as? RemoteContent.Upsert

    companion object {
        fun of(pages: List<PullPage>): AccountContent =
            newestOf(pages.flatMap { page -> page.rows.map { RemoteRow.of(it) } + page.unreadable.map { RemoteRow.of(it) } })

        /** A page repeats the rows at its edge, maybe changed since: the newest version counts. */
        private fun newestOf(rows: List<RemoteRow>): AccountContent {
            val (named, unnamed) = rows.partition { it.key != null }
            val newest = named.groupBy { checkNotNull(it.key) }
                .mapValues { (_, versions) -> versions.maxBy { it.rev ?: Long.MIN_VALUE } }
            return AccountContent(newest.toImmutableMap(), unnamed.size)
        }
    }
}
