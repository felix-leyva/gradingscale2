package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.SyncItem

/** Rule 11: two imports of one share which are still equal become one, the account's. */
internal class RubricTwins(candidates: List<SyncItem.Rubric>) {
    private val unpaired = Unpaired(candidates.sortedWith(compareBy({ it.sortKey }, { it.rubric.id })))

    /** An equal [SyncItem.sourceShareId][SyncItem.Rubric.sourceShareId] alone means nothing: "import again" makes two on purpose. */
    fun take(mine: SyncItem.Rubric): SyncItem.Rubric? {
        if (mine.sourceShareId == null || mine.rubric.isDraft) return null
        val content = byPlace(mine)
        return unpaired.take { free -> free.firstOrNull { byPlace(it) == content } }
    }

    /**
     * The content with every id of its own replaced by its place, so that two copies compare. The scale, the share and the
     * draft flag stay as they are.
     */
    private fun byPlace(item: SyncItem.Rubric): String {
        val rubric = item.rubric
        val criterionIds = rubric.allCriteria.withIndex().associate { (place, criterion) -> criterion.id to "c$place" }
        val levelKeys = rubric.ownLevels.withIndex().associate { (place, level) -> level.id to "l$place" }
        return ContentHash.of(item.copy(rubric = rubric.renamed("", criterionIds, levelKeys), sortKey = 0))
    }
}
