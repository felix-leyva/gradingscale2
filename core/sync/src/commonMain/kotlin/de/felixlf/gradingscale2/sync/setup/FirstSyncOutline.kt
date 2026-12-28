package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.setup.SetupDirection
import de.felixlf.gradingscale2.entities.sync.setup.SyncGroup
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.toImmutableMap

/**
 * What a take-over for [uid] expects its first sync to move. [totals] are the rows of both sides, each once: those stored
 * here after it and those the account has alive. A row this app cannot read is in none, because it never counts as done.
 */
internal data class FirstSyncOutline(
    val uid: String,
    val direction: SetupDirection,
    val totals: ImmutableMap<SyncGroup, Int>,
) {
    companion object {
        fun of(
            uid: String,
            direction: SetupDirection,
            storedKeys: Collection<RowKey>,
            account: AccountContent,
        ): FirstSyncOutline {
            val keys = storedKeys.toSet() + account.items.map { it.key }
            return FirstSyncOutline(uid, direction, keys.groupingBy { it.collection.group }.eachCount().toImmutableMap())
        }

        /** By whose work moves. With none on either side, what the account has comes down, and an empty one is filled. */
        fun directionOf(hasOwnDataHere: Boolean, accountHasOwnData: Boolean, accountHasRows: Boolean): SetupDirection = when {
            hasOwnDataHere && accountHasOwnData -> SetupDirection.Combine
            hasOwnDataHere -> SetupDirection.Upload
            accountHasOwnData || accountHasRows -> SetupDirection.Download
            else -> SetupDirection.Upload
        }
    }
}
