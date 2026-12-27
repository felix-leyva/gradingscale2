package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.store.ParkReason

/**
 * Line 0 of the merge table: a row whose `rev` is known is skipped. A parked row is the exception, because it was not taken
 * over, or not completely.
 */
internal object KnownRevisionRule {
    /**
     * [rev] is null if nobody can read it, and then nobody can say that the row is known. [parkedAs] is the reason of the
     * row's entry in `sync_parked`. [isNewerSchema]: this app does not know the `s` of the row, so a second look would drop
     * the same fields again.
     */
    fun check(rev: Long?, knownRev: Long?, parkedAs: ParkReason?, isNewerSchema: Boolean): RevisionCheck = when {
        rev == null || knownRev == null || rev > knownRev -> RevisionCheck.DUE
        rev < knownRev -> RevisionCheck.OUTDATED
        parkedAs == null || (parkedAs == ParkReason.NEWER_SCHEMA && isNewerSchema) -> RevisionCheck.KNOWN
        else -> RevisionCheck.DUE
    }
}
