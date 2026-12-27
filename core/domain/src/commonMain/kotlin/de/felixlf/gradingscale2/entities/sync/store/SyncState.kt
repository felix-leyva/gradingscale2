package de.felixlf.gradingscale2.entities.sync.store

/** [uid] and [deviceId]: whose data this is. Written by #116 only. */
data class SyncState(
    val uid: String?,
    val deviceId: String?,
    val epoch: Long?,
    val nextSeq: Long,
    val cursor: Long,
    val isCapturing: Boolean,
)
