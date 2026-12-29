package de.felixlf.gradingscale2.entities.sync.store

/** [hasEpoch]: the data was downloaded completely or was pushed to a new account. [isDone]: [SyncStateRecord.setFirstSyncDone]. */
data class FirstSyncMarks(val hasEpoch: Boolean, val isDone: Boolean)
