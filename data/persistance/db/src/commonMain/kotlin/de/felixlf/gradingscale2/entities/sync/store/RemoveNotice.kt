package de.felixlf.gradingscale2.entities.sync.store

import de.felixlf.gradingscale2.SyncNoticeQueries

/** With the lost changes that it counts. Call it in a transaction. */
internal suspend fun SyncNoticeQueries.removeNotice(id: Long) {
    deleteLostChangesOf(id)
    deleteNotice(id)
}
