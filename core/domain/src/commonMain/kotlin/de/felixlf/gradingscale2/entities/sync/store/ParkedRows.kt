package de.felixlf.gradingscale2.entities.sync.store

import kotlinx.collections.immutable.ImmutableSet

/** `sync_parked`. Read side only; #111 adds the writing and stores each server row whole, `deletedAt` included. */
interface ParkedRows {
    /**
     * Row keys of **every** parked server row (all reasons but [ParkReason.LOST_CRITERION], a local grade). None of them
     * is pushed: the server has a version that this device could not take over, or not completely.
     */
    suspend fun heldKeys(): ImmutableSet<String>

    /**
     * Those of [heldKeys] that are tombstones. Their children wait too, because the server takes no child of a deleted
     * parent. Children of other held rows do not wait.
     */
    suspend fun heldTombstoneKeys(): ImmutableSet<String>
}
