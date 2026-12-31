package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.SyncItem

/**
 * The place in the list is not compared: it differs between devices. So equal does not mean that there is nothing to write:
 * only a row with the account's place too is known.
 */
internal fun SyncItem.hasContentOf(other: SyncItem): Boolean = ContentHash.of(withoutPlace()) == ContentHash.of(other.withoutPlace())

/** Without an `else`: a new collection has to say what its place is. */
private fun SyncItem.withoutPlace(): SyncItem = when (this) {
    is SyncItem.GradeScale -> copy(sortKey = 0)
    is SyncItem.Grade -> copy(sortKey = 0)
    is SyncItem.Rubric -> copy(sortKey = 0)
    is SyncItem.SchoolClass -> copy(sortKey = 0)
    is SyncItem.Student -> copy(sortKey = 0)
    is SyncItem.ClassMember -> copy(position = 0)
    is SyncItem.Evaluation -> copy(sortKey = 0)
    is SyncItem.RosterRow -> copy(position = 0)
    is SyncItem.CriterionGrade -> this
}
