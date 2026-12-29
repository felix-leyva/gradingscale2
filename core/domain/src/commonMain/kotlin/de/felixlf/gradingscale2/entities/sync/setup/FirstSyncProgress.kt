package de.felixlf.gradingscale2.entities.sync.setup

import kotlinx.collections.immutable.ImmutableList

/**
 * How far the first complete sync is (v1 04, v2 12). [parts] has one entry for each [SyncGroup], in their order; it counts
 * rows, so a screen draws a bar from it and counts "items" at most (v1 04), never a teacher's things. Its end is
 * [SyncSetupState.Done], not a full bar: refused rows never count as done.
 */
data class FirstSyncProgress(val direction: SetupDirection, val parts: ImmutableList<FirstSyncPart>)
