package de.felixlf.gradingscale2.entities.features.account.syncchanges

import de.felixlf.gradingscale2.entities.sync.RowKey

internal sealed interface SyncChangesCommand {
    /** "OK" and "OK to all": the ids that the screen showed, not those of the moment. */
    data class Confirm(val ids: Set<Long>) : SyncChangesCommand

    data class TryAgain(val key: RowKey) : SyncChangesCommand

    /** "Delete these grades" of the notice [noticeId]: [grades] are those which the screen showed, and no others. */
    data class DeleteGrades(val noticeId: Long, val grades: Set<RowKey>) : SyncChangesCommand

    /** No mail app took the report of the refused change [key]. */
    data class ReportNotOpened(val key: RowKey) : SyncChangesCommand
}
