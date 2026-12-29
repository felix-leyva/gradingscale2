package de.felixlf.gradingscale2.entities.sync.store

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet

/** `sync_parked`. */
interface ParkedRows {
    /** Without [ParkReason.LOST_CRITERION]: those are local grades ([SetAsideGrades]). */
    suspend fun all(): ImmutableList<ParkedRow>

    /** There is one entry per key: this one replaces it. Writes nothing if the same one is stored. */
    suspend fun park(row: ParkedRow)

    suspend fun remove(rowKey: String)

    /** All of [all]: a complete download brings them again. Grades that were set aside stay. */
    suspend fun removeAll()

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
