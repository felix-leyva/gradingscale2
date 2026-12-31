package de.felixlf.gradingscale2.entities.rubric

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.ImmutableList

/**
 * Combines a rubric that two devices changed since they last agreed, part by part: name, subject, levels (scale, level
 * mode and levels, which only make sense together), draft flag, criteria tree and each descriptor. A part changed on one
 * side is taken from that side. A part changed on both keeps [local][merge]: it has not been uploaded yet, so it is the
 * later sync.
 *
 * The criteria tree is never mixed, so sibling weights always come from one device and still sum to 1.
 */
object RubricThreeWayMerge {
    /**
     * [base] is the last synced version. Without one nothing tells what changed, so [local] is kept.
     * [gradeScales] are needed to know which levels a "one per grade" rubric has. Without its scale only descriptors on levels
     * of another scale, or on own levels, are dropped.
     */
    fun merge(
        base: Rubric?,
        local: Rubric,
        server: Rubric,
        gradeScales: ImmutableList<GradeScale>,
    ): Rubric {
        require(server.id == local.id && (base == null || base.id == local.id)) { "Only one rubric can be merged" }
        if (base == null) return local

        val levels = pick(RubricLevelsPart.of(base), RubricLevelsPart.of(local), RubricLevelsPart.of(server))
        val structure = local.copy(
            name = pick(base.name, local.name, server.name),
            subject = pick(base.subject, local.subject, server.subject),
            gradeScaleId = levels.gradeScaleId,
            levelMode = levels.levelMode,
            deletedScaleLevels = levels.deletedScaleLevels,
            isDraft = pick(base.isDraft, local.isDraft, server.isDraft),
            criteria = pick(base.criteria, local.criteria, server.criteria),
        )
        return structure.copy(
            descriptors = DescriptorThreeWayMerge.merge(
                base = DescriptorSide.of(base, base, structure, gradeScales),
                local = DescriptorSide.of(local, base, structure, gradeScales),
                server = DescriptorSide.of(server, base, structure, gradeScales),
                merged = DescriptorSide.of(structure, base, structure, gradeScales),
                rubricId = local.id,
            ),
        )
    }

    internal fun <T> pick(base: T, local: T, server: T): T = if (local == base) server else local
}
