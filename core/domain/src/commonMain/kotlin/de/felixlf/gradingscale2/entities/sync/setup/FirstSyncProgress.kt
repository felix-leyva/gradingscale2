package de.felixlf.gradingscale2.entities.sync.setup

import kotlinx.collections.immutable.ImmutableList

/** How far the first complete sync is (v1 04, v2 12). [parts] is empty as long as nothing counts them. */
data class FirstSyncProgress(val direction: SetupDirection, val parts: ImmutableList<FirstSyncPart>)
