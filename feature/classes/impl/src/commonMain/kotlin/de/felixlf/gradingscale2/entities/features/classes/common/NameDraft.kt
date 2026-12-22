package de.felixlf.gradingscale2.entities.features.classes.common

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList

/**
 * A typed name, shown until the database has reported it. The reports come later than the writes and in their order, so
 * a report of an earlier typed name is a late answer to this field and must not bring deleted letters back. A name that
 * was never typed here was written by another screen and wins.
 *
 * @param reportable The names the database can still report, oldest first: the stored one, then every typed one.
 */
internal data class NameDraft(private val reportable: PersistentList<String>) {
    constructor(storedName: String, name: String) : this(persistentListOf(storedName, name))

    val name: String = reportable.last()

    fun typed(name: String): NameDraft = NameDraft(reportable.adding(name))

    /** Null = the stored name is shown from now on. A name that is not saved (yet) always stays. */
    fun after(storedName: String, status: NameSaveStatus): NameDraft? {
        val reported = reportable.indexOf(storedName)
        val isAnswered = reported < 0 || reported == reportable.lastIndex
        return when {
            isAnswered && status == NameSaveStatus.Saved -> null
            reported > 0 -> NameDraft(reportable.drop(reported).toPersistentList())
            else -> this
        }
    }
}
