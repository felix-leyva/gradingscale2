package de.felixlf.gradingscale2.entities.sync.store

/**
 * [uid], [deviceId] and [accountEmail]: whose data this is, from [SyncStateRecord.adopt]. The address is that of the
 * take-over; it is stored because the owner can be signed out when a question has to name them. [epoch] is null while a [resync]
 * runs. [installationId]: the installation that this data belongs to, null as long as no app version stored one.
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
    val installationId: String?,
    val resync: Resync?,
) {
    private val lastKnownEpoch: Long? = epoch ?: resync?.epoch

    /** Whether this device has never had an account with data: only then can one without an epoch be a new one. */
    val knowsNoEpoch: Boolean = lastKnownEpoch == null

    /**
     * Whether the account is still the one this device knows, or both have never had an epoch. Ask this instead of comparing
     * [epoch], or a device in a [resync] takes an emptied account for a new one. It does not say that sending is allowed: that
     * also needs [resync] to be null.
     */
    fun isOfEpoch(serverEpoch: Long?): Boolean = lastKnownEpoch == serverEpoch

    /**
     * Whether the account was restored since: only a restore raises the epoch. A lower one or none at all says nothing about
     * the rows here, and neither does the first one that this device sees.
     */
    fun isBehind(serverEpoch: Long?): Boolean = lastKnownEpoch != null && serverEpoch != null && serverEpoch > lastKnownEpoch

    /** Without the address, which must not get into a log. */
    override fun toString(): String = "SyncState(uid=$uid, deviceId=$deviceId, epoch=$epoch, nextSeq=$nextSeq, cursor=$cursor, " +
        "isCapturing=$isCapturing, isFirstSyncDone=$isFirstSyncDone, installationId=$installationId, resync=$resync)"
}
