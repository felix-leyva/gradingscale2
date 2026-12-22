package de.felixlf.gradingscale2.entities.features.rubric.weights

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.rubric.WeightMath
import de.felixlf.gradingscale2.features.rubric.weights.WeightsDonutGeometry
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Quantizes sibling weights while locking integer percentages and projects donut slice/handle geometry.
 */
internal object WeightsDonutStateBuilder {
    private const val FULL_CIRCLE_DEGREES = 360.0

    fun computeDisplayPercentages(
        weights: ImmutableList<Double>,
        locks: ImmutableList<Boolean>,
    ): ImmutableList<Int> {
        if (weights.isEmpty()) return persistentListOf()
        require(locks.size == weights.size) {
            "locks size (${locks.size}) must match weights size (${weights.size})"
        }
        val unlockedIndices = weights.indices.filter { !locks[it] }
        if (unlockedIndices.isEmpty()) {
            return quantizeToTotal(weights, total = 100)
        }

        val lockedIntsByIndex = weights.indices
            .filter { locks[it] }
            .associateWith { index -> (weights[index] * 100.0).roundToInt().coerceIn(0, 100) }
        val lockedSum = lockedIntsByIndex.values.sum()
        if (lockedSum > 100) {
            return quantizeToTotal(weights, total = 100)
        }

        val unlockedRemaining = 100 - lockedSum
        val unlockedWeights = WeightMath.fill(unlockedIndices.map { weights[it] }).toImmutableList()
        val unlockedInts = quantizeToTotal(unlockedWeights, total = unlockedRemaining)
        val unlockedPositionByIndex = unlockedIndices
            .mapIndexed { position, originalIndex -> originalIndex to position }
            .toMap()

        return weights.indices.map { index ->
            lockedIntsByIndex[index] ?: unlockedInts[unlockedPositionByIndex.getValue(index)]
        }.toImmutableList()
    }

    /**
     * Highest whole percent the weight at [index] may take. The one place for this rule: if the slider, the field and
     * the stored value used different limits, they would disagree.
     */
    fun maxAllowedPercent(
        index: Int,
        displayPercents: ImmutableList<Int>,
        locks: ImmutableList<Boolean>,
    ): Int = (100 - lockedOthersPercent(index, displayPercents, locks)).coerceIn(0, 100)

    /** What the locked siblings of [index] hold together; its own lock does not count. */
    fun lockedOthersPercent(
        index: Int,
        displayPercents: ImmutableList<Int>,
        locks: ImmutableList<Boolean>,
    ): Int = displayPercents.indices
        .filter { otherIndex -> otherIndex != index && locks[otherIndex] }
        .sumOf { otherIndex -> displayPercents[otherIndex] }

    /**
     * Hamilton largest-remainder quantization so displayed and applied whole percentages always sum
     * to [total] with deterministic index tie-breaking (earlier siblings receive tied +1 % remainders).
     */
    private fun quantizeToTotal(
        weights: ImmutableList<Double>,
        total: Int,
    ): ImmutableList<Int> {
        if (total <= 0) return List(weights.size) { 0 }.toImmutableList()

        val normalized = if (WeightMath.sumsToTotal(weights)) weights else WeightMath.fill(weights)
        val scaled = normalized.map { it * total }
        val floored = scaled.map { floor(it).toInt() }
        val remainder = (total - floored.sum()).coerceAtLeast(0)
        if (remainder == 0) return floored.toImmutableList()

        val boostedIndices = scaled.indices
            .sortedByDescending { index -> scaled[index] - floor(scaled[index]) }
            .take(remainder)
            .toSet()
        return floored.mapIndexed { index, value ->
            value + if (index in boostedIndices) 1 else 0
        }.toImmutableList()
    }

    fun buildSlicesAndHandles(
        siblings: PersistentList<Criterion>,
        weights: ImmutableList<Double>,
        locks: ImmutableList<Boolean>,
        displayPercents: ImmutableList<Int>,
        focusedIndex: Int,
    ): DonutGeometrySnapshot {
        val sweeps = weights.map { (it * FULL_CIRCLE_DEGREES).toFloat().coerceIn(0f, 360f) }
        val startAngles = sweeps.runningFold(0f) { acc, sweep -> acc + sweep }
        val slices = siblings.mapIndexed { index, criterion ->
            DonutSlice(
                index = index,
                criterionId = criterion.id,
                startAngleDegrees = startAngles[index],
                sweepAngleDegrees = sweeps[index],
                weightPercent = displayPercents[index],
                isFocused = index == focusedIndex,
                isLocked = locks[index],
            )
        }.toImmutableList()
        val handles = (0 until locks.lastIndex).mapNotNull { leftIndex ->
            if (!locks[leftIndex] && !locks[leftIndex + 1]) {
                DonutHandle(
                    leftIndex = leftIndex,
                    rightIndex = leftIndex + 1,
                    angleDegrees = WeightsDonutGeometry.normalizeAngleDegrees(startAngles[leftIndex + 1]),
                )
            } else {
                null
            }
        }.toImmutableList()
        return DonutGeometrySnapshot(slices = slices, handles = handles)
    }

    data class DonutGeometrySnapshot(
        val slices: ImmutableList<DonutSlice>,
        val handles: ImmutableList<DonutHandle>,
    )
}
