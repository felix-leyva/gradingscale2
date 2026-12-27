package de.felixlf.gradingscale2.entities.sync.store

/**
 * [uid], [deviceId] and [accountEmail]: whose data this is, from [SyncStateRecord.adopt]. The address is that of the
 * take-over; it is stored because the owner can be signed out when a question has to name them.
 */
data class SyncState(
    val uid: String?,
    val deviceId: String?,
    val accountEmail: String?,
    val epoch: Long?,
    val nextSeq: Long,
    val cursor: Long,
    val isCapturing: Boolean,
    val isFirstSyncDone: Boolean,
) {
    /** Without the address, which must not get into a log. */
    override fun toString(): String = "SyncState(uid=$uid, deviceId=$deviceId, epoch=$epoch, nextSeq=$nextSeq, cursor=$cursor, " +
        "isCapturing=$isCapturing, isFirstSyncDone=$isFirstSyncDone)"
}
