package de.felixlf.gradingscale2.entities.rubric

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * List edits for the custom-levels editor (wizard step 3, later the editor). They keep the structural rule that the
 * last level starts at 0 % so 0–100 % stays covered; ordering and gap rules stay reported, not enforced, by
 * [Levels.validateCustomLevels], because a teacher may type through invalid intermediate values. Edits that target a
 * stale id are no-ops: text fields emit through snapshotFlow, so a SetStart/Rename can arrive after its row was
 * deleted.
 */
object CustomLevelEdits {
    private const val HUNDREDTHS: Int = 100

    /**
     * False only when every level is a single point wide (101 levels): nothing left to split. Drives the
     * "Add level" button and lets callers skip id generation.
     */
    fun canAddLevel(levels: ImmutableList<CustomLevel>): Boolean = levels.isEmpty() || widestLevel(levels).width > 0

    /**
     * Inserts a level by splitting the widest one (first on ties), above it, at the grade start closest to the
     * widest level's midpoint `(lo + hi + 1) / 2` (distance ties → the higher start), else at the midpoint rounded
     * half up. An empty list gets one level at 0 %. All maths runs in integer hundredths (`(x * 100).roundToInt()`,
     * as [Levels.forGradeScale] does), so ulp-short ends such as `0.29 − 0.01 = 0.27999999999999997` count as 28.
     * Widths come from [Levels.forCustomLevels] (clamped), so invalid lists still pick a target.
     * [newId] is invoked only on success, so a None result consumes no id. Returns None exactly when ![canAddLevel].
     */
    fun addLevel(
        levels: PersistentList<CustomLevel>,
        gradeScale: GradeScale,
        newId: () -> String,
        newName: String,
    ): Option<PersistentList<CustomLevel>> {
        if (levels.isEmpty()) return Some(persistentListOf(CustomLevel(id = newId(), name = newName, startPercent = 0.0)))
        val widest = widestLevel(levels)
        if (widest.width == 0) return None
        val cut = cutHundredths(widest, gradeScale)
        return Some(levels.addingAt(widest.index, CustomLevel(id = newId(), name = newName, startPercent = cut / HUNDREDTHS.toDouble())))
    }

    /** Removes [levelId] (unknown id → unchanged) and re-anchors the new last level at 0.0. */
    fun removeLevel(levels: PersistentList<CustomLevel>, levelId: String): PersistentList<CustomLevel> {
        val index = levels.indexOfFirst { it.id == levelId }
        if (index < 0) return levels
        val remaining = levels.removingAt(index)
        if (remaining.isEmpty()) return remaining
        return remaining.replacingAt(remaining.lastIndex, remaining.last().copy(startPercent = 0.0))
    }

    /** Names are stored verbatim (blank allowed: the design does not block it). Unknown id → unchanged. */
    fun renameLevel(levels: PersistentList<CustomLevel>, levelId: String, name: String): PersistentList<CustomLevel> =
        levels.map { if (it.id == levelId) it.copy(name = name) else it }.toPersistentList()

    /**
     * Stores the raw start (may be > 1.0 or out of order: validation reports it next to the field).
     * No-op for an unknown id and for the last level, whose start is fixed at 0.0 (a stale emission after a delete
     * can target the row that just became last).
     */
    fun setLevelStart(levels: PersistentList<CustomLevel>, levelId: String, startPercent: Double): PersistentList<CustomLevel> {
        val index = levels.indexOfFirst { it.id == levelId }
        if (index < 0 || index == levels.lastIndex) return levels
        return levels.replacingAt(index, levels[index].copy(startPercent = startPercent))
    }

    private fun widestLevel(levels: ImmutableList<CustomLevel>): LevelSpan = Levels.forCustomLevels(levels)
        .mapIndexed { index, level -> LevelSpan(index, level.startPercent.toHundredths(), level.endPercent.toHundredths()) }
        .reduce { widest, candidate -> if (candidate.width > widest.width) candidate else widest }

    /** Doubled values keep the half-point midpoint integral: `2 * mid = lo + hi + 1`. */
    private fun cutHundredths(widest: LevelSpan, gradeScale: GradeScale): Int {
        val doubledMidpoint = widest.start + widest.end + 1
        return Levels.forGradeScale(gradeScale)
            .map { it.startPercent.toHundredths() }
            .filter { it > widest.start && it <= widest.end }
            // Grade starts are best first, so reduce keeps the higher start on a distance tie.
            .reduceOrNull { closest, candidate ->
                if (abs(2 * candidate - doubledMidpoint) < abs(2 * closest - doubledMidpoint)) candidate else closest
            }
            ?: ((doubledMidpoint + 1) / 2)
    }

    private fun Double.toHundredths(): Int = (this * HUNDREDTHS).roundToInt()

    /** A level's whole-percent bounds; [width] counts steps (`end − start`), so a single-point level is 0. */
    private data class LevelSpan(val index: Int, val start: Int, val end: Int) {
        val width: Int = end - start
    }
}
