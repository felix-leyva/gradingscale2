package de.felixlf.gradingscale2.features.rubric.components.levels

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** The 0–100 % bar (design `barSegments`): lowest level on the left, empty (out-of-order) levels skipped. */
internal object LevelBarBuilder {
    fun build(bounds: ImmutableList<LevelBounds>): ImmutableList<LevelBarSegment> = bounds
        .mapIndexed { index, levelBounds -> LevelBarSegment(rampIndex = index, number = index + 1, widthPercent = levelBounds.width) }
        .filter { it.widthPercent > 0 }
        .asReversed()
        .toImmutableList()
}
