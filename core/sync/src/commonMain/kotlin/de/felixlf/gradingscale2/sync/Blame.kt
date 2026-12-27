package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.store.FrozenRow
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf

/**
 * The rows that were refused alone in one run. That does not prove a row bad: wrong rules or a bug in the encoder refuse
 * good rows as well. Only an accepted row of the same [RowGroup] tells the two apart.
 */
internal data class Blame(
    /** Accused and not yet `FAILED`: their entries are still pending. */
    val open: PersistentList<FrozenRow> = persistentListOf(),
    /** All accused rows, which this run does not send again. */
    val leftOut: PersistentSet<RowKey> = persistentSetOf(),
    val acceptedGroups: PersistentSet<RowGroup> = persistentSetOf(),
    /** Rows with a provisional failure of an earlier run that got their second chance in this one. */
    private val secondChances: PersistentMap<RowKey, RowGroup> = persistentMapOf(),
) {
    val proven: List<FrozenRow> = open.filter { RowGroup.of(it) in acceptedGroups }

    /** The server probably refuses all of these, so more of them would only cost requests. */
    val closedGroups: Set<RowGroup> = (open - proven.toSet()).groupBy(RowGroup::of).filterValues { isGeneralFault(it.size) }.keys

    val isExhausted: Boolean = leftOut.size >= MAX_ACCUSED

    fun accepted(rows: List<FrozenRow>): Blame = copy(acceptedGroups = acceptedGroups.addingAll(rows.map(RowGroup::of)))

    fun accused(row: FrozenRow): Blame = copy(open = open.adding(row), leftOut = leftOut.adding(row.key))

    fun settled(row: FrozenRow): Blame = copy(open = open.removing(row))

    /** The row or the server's version of it changed meanwhile, so something else was refused. */
    fun acquitted(row: FrozenRow): Blame = copy(open = open.removing(row), leftOut = leftOut.removing(row.key))

    fun retried(keys: List<RowKey>, group: RowGroup): Blame = copy(secondChances = secondChances.puttingAll(keys.associateWith { group }))

    fun retriesLeft(group: RowGroup): Int = MAX_RETRIES - secondChances.values.count { it == group }

    fun codeOf(row: FrozenRow): String = if (row.key in secondChances) REFUSED else RowGroup.of(row).provisionalCode

    companion object {
        /** Stored for a row that is bad for good. Never rename it. */
        const val REFUSED = "REFUSED"
        private const val MAX_ACCUSED = 10
        private const val MAX_RETRIES = 5
        private const val GENERAL_FAULT = 3

        /** This many refused rows of a group, and none accepted, are more likely the fault of the server or this app. */
        fun isGeneralFault(refusedRows: Int): Boolean = refusedRows >= GENERAL_FAULT
    }
}
