package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * Builds each criterion's share of the final grade from a criteria tree.
 *
 * Normalises by the actual main-weight total (not a fixed 100) so a tree that is unbalanced mid-edit still
 * closes the circle and matches [RubricCalculator]'s normalisation by weight sum. When every main weight is 0
 * ("mark, don't block") all criteria are still listed, at share 0.0, instead of dividing 0 by 0.
 */
object GradeShareCalculator {

    fun breakdown(criteria: ImmutableList<Criterion>): GradeShareBreakdown {
        val mainWeightTotal = criteria.sumOf { it.weight }
        val mainShares = criteria.map { main -> shareOf(main.weight.toDouble(), mainWeightTotal) }
        val mainOffsets = cumulativeOffsets(start = 0.0, shares = mainShares)

        val mains = criteria.mapIndexed { mainIndex, main ->
            CriterionShare.Main(
                id = main.id,
                name = main.name,
                mainIndex = mainIndex,
                localWeight = main.weight,
                shareOfTotal = mainShares[mainIndex],
                offsetOfTotal = mainOffsets[mainIndex],
                subCount = main.subCriteria.size,
            )
        }
        val subs = criteria.flatMapIndexed { mainIndex, main ->
            subSharesOf(main = main, mainIndex = mainIndex, parentOffset = mainOffsets[mainIndex], mainWeightTotal = mainWeightTotal)
        }
        return GradeShareBreakdown(mains = mains.toImmutableList(), subs = subs.toImmutableList())
    }

    private fun subSharesOf(
        main: Criterion,
        mainIndex: Int,
        parentOffset: Double,
        mainWeightTotal: Int,
    ): List<CriterionShare.Sub> {
        val shares = main.subCriteria.map { sub ->
            shareOf(RubricCalculator.effectiveWeight(main.weight, sub.weight), mainWeightTotal)
        }
        val offsets = cumulativeOffsets(start = parentOffset, shares = shares)
        return main.subCriteria.mapIndexed { subIndex, sub ->
            CriterionShare.Sub(
                id = sub.id,
                name = sub.name,
                mainIndex = mainIndex,
                localWeight = sub.weight,
                shareOfTotal = shares[subIndex],
                offsetOfTotal = offsets[subIndex],
                subIndex = subIndex,
                subCount = main.subCriteria.size,
                parentId = main.id,
                parentName = main.name,
            )
        }
    }

    private fun shareOf(weight: Double, mainWeightTotal: Int): Double = if (mainWeightTotal > 0) weight / mainWeightTotal else 0.0

    private fun cumulativeOffsets(start: Double, shares: List<Double>): List<Double> =
        shares.runningFold(start) { offset, share -> offset + share }
}
