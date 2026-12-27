package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** How large the next batch is: refused ones are halved until the bad row is alone (§4.3). */
internal data class Bisection(
    /** Rows of the last refused batch, one of which is bad, in the order they were sent. Empty: nothing is suspected. */
    private val suspects: ImmutableList<RowKey> = persistentListOf(),
    /** The first refusal blames nothing: the rows may only have been out of date. */
    val hasRefusal: Boolean = false,
    private val goesAlone: Boolean = false,
) {
    val hasSuspects: Boolean = suspects.isNotEmpty()

    /** Null: every row. */
    val candidates: Set<RowKey>? = if (hasSuspects) suspects.take(maxOf(1, suspects.size / 2)).toSet() else null

    val maxRows: Int = if (goesAlone) 1 else BatchDraft.MAX_ROWS

    fun accepted(rows: List<RowKey>): Bisection =
        copy(suspects = (suspects - rows.toSet()).toImmutableList(), goesAlone = false)

    fun refused(rows: List<RowKey>): Bisection =
        if (hasRefusal) copy(suspects = rows.toImmutableList()) else copy(hasRefusal = true)

    /** One row alone comes next: if that is refused too, more than one row is bad, or the server refuses them all. */
    fun accused(): Bisection = copy(suspects = persistentListOf(), goesAlone = true)

    fun withoutSuspects(): Bisection = copy(suspects = persistentListOf())
}
