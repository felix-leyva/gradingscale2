package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.setup.FirstSyncPart
import de.felixlf.gradingscale2.entities.sync.setup.FirstSyncProgress
import de.felixlf.gradingscale2.entities.sync.setup.SetupDirection
import de.felixlf.gradingscale2.entities.sync.setup.SyncGroup
import de.felixlf.gradingscale2.entities.sync.store.SetupCount
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Turns the counts of one first sync into what a screen shows. It remembers what was done, because a row which the teacher
 * edits meanwhile waits again, and a bar must not go back.
 *
 * Without an [outline] the process was started again: the direction is unknown, and so is a total until the epoch says that
 * everything has been downloaded. From then on it is what is done and what still waits.
 */
internal class FirstSyncTally(private val outline: FirstSyncOutline?) {
    private var reached = persistentMapOf<SyncGroup, Int>()

    fun progressOf(hasEpoch: Boolean, counts: List<SetupCount>): FirstSyncProgress {
        val parts = SyncGroup.entries.map { group -> partOf(group, hasEpoch, counts.filter { it.collection.group == group }) }
        return FirstSyncProgress(outline?.direction ?: SetupDirection.Combine, parts.toImmutableList())
    }

    private fun partOf(group: SyncGroup, hasEpoch: Boolean, counts: List<SetupCount>): FirstSyncPart {
        val done = maxOf(counts.sumOf { it.done }, reached[group] ?: 0)
        reached = reached.put(group, done)
        val total = when {
            outline != null -> outline.totals[group] ?: 0
            hasEpoch -> counts.sumOf { it.done + it.waiting }
            else -> null
        }
        return FirstSyncPart(group, done = if (total == null) done else minOf(done, total), total = total)
    }
}
