package de.felixlf.gradingscale2.entities.sync.store

/** Whose data this is, as [SyncStateRecord.adopt] writes it. A stored [uid] also means that changes are recorded. Both null: local only. */
data class SyncOwner(val uid: String?, val deviceId: String?)
