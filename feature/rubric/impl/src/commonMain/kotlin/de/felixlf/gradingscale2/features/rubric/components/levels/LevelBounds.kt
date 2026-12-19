package de.felixlf.gradingscale2.features.rubric.components.levels

import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlin.math.roundToInt

/**
 * The design's raw bounds of a custom level, whole percents (prototype `bounds()`): start = 0 for the last level,
 * else its own start; end = 100 for the first level, else (start of the level above) − 1; starts clamped to 0..100
 * first. Unlike Levels.forCustomLevels it does not coerce end ≥ start, so an out-of-order level gets width 0 and
 * disappears from the bar and the preview, exactly as in the design render of [81, 85, 30, 0].
 */
internal data class LevelBounds(val start: Int, val end: Int) {
    val width: Int = maxOf(0, end - start + 1)
    val isEmpty: Boolean = width == 0

    companion object {
        private const val PERCENT = 100

        fun of(levels: ImmutableList<CustomLevel>): ImmutableList<LevelBounds> {
            val starts = levels.map { (it.startPercent.coerceIn(0.0, 1.0) * PERCENT).roundToInt() }
            return starts.indices.map { index ->
                LevelBounds(
                    start = if (index == starts.lastIndex) 0 else starts[index],
                    end = if (index == 0) PERCENT else starts[index - 1] - 1,
                )
            }.toImmutableList()
        }
    }
}
