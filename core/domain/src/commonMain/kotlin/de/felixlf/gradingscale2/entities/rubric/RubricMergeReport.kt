package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableSet

/**
 * What the teacher should know about a merge of [RubricThreeWayMerge]. [taken]: parts that came from the other device.
 * [overruled]: parts of the other device that lost against this one. Descriptors are judged cell by cell, so they can be in
 * both, and different cells changed on the two sides overrule nothing. A draft flag is not told: no screen has words for it.
 */
data class RubricMergeReport(val taken: ImmutableSet<RubricPart>, val overruled: ImmutableSet<RubricPart>) {
    val isEmpty: Boolean = taken.isEmpty() && overruled.isEmpty()

    companion object {
        /**
         * [merged] is what became of the two, also if [local] was kept whole. Without a [base] nobody knows who changed what,
         * so every difference is overruled. [gradeScales] as for the merge.
         */
        fun of(
            base: Rubric?,
            local: Rubric,
            server: Rubric,
            merged: Rubric,
            gradeScales: ImmutableList<GradeScale>,
        ): RubricMergeReport {
            // With local as the base every difference is a change of the server
            val agreed = base ?: local
            fun <T> changeOf(part: (Rubric) -> T) = PartChange(part(agreed), part(local), part(server), part(merged))
            val changes = mapOf(
                RubricPart.Name to listOf(changeOf { it.name }),
                RubricPart.Subject to listOf(changeOf { it.subject }),
                RubricPart.Levels to listOf(changeOf(RubricLevelsPart::of)),
                RubricPart.Criteria to listOf(changeOf { it.criteria }),
                RubricPart.Descriptors to textChanges(agreed, local, server, merged, gradeScales),
            )
            return RubricMergeReport(
                taken = changes.partsWithAny { it.isTaken },
                overruled = changes.partsWithAny { it.isOverruled },
            )
        }

        /**
         * Texts whose criterion or level is gone in [merged] are left out. If the other device removed that part, it is told as
         * taken. Known limit: if this device removed it, a text that the other one wrote or edited there is dropped and not told,
         * on purpose.
         */
        private fun textChanges(
            base: Rubric,
            local: Rubric,
            server: Rubric,
            merged: Rubric,
            gradeScales: ImmutableList<GradeScale>,
        ): List<PartChange<String?>> {
            fun sideOf(rubric: Rubric) = DescriptorSide.of(rubric, base, merged, gradeScales)
            val (baseSide, localSide, serverSide, mergedSide) = listOf(base, local, server, merged).map(::sideOf)
            return DescriptorThreeWayMerge.keptCells(baseSide, localSide, serverSide, mergedSide).map { cell ->
                PartChange(
                    base = baseSide.texts[cell],
                    local = localSide.textOf(cell, baseSide),
                    server = serverSide.textOf(cell, baseSide),
                    merged = mergedSide.texts[cell],
                )
            }
        }

        private fun Map<RubricPart, List<PartChange<*>>>.partsWithAny(predicate: (PartChange<*>) -> Boolean): ImmutableSet<RubricPart> =
            filterValues { it.any(predicate) }.keys.toImmutableSet()
    }
}
