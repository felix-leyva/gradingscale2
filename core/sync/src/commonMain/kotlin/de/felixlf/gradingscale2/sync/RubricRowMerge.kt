package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.rubric.RubricStructureValidator
import de.felixlf.gradingscale2.entities.rubric.RubricThreeWayMerge
import de.felixlf.gradingscale2.entities.sync.SyncItem
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableSet

/** What a rubric becomes that was changed here and on another device (§7.3). Pure, so that it is tested without a database. */
internal object RubricRowMerge {
    /** Scales that [merge] should get, each once: those of "one per grade" versions. */
    fun neededScaleIds(base: SyncItem.Rubric?, local: SyncItem.Rubric, server: SyncItem.Rubric): ImmutableSet<String> =
        listOfNotNull(base, local, server)
            .filter { it.rubric.levelMode == LevelMode.OnePerGrade }
            .map { it.rubric.gradeScaleId }
            .toImmutableSet()

    /**
     * [base] is what both devices last agreed on; null keeps [local]. So does a result with ids that a save would refuse
     * ([RubricStructureValidator]). `sortKey` and `sourceShareId` follow the same rule as the parts: a rubric that was deleted
     * and restored elsewhere has a new place in the lists.
     */
    fun merge(
        base: SyncItem.Rubric?,
        local: SyncItem.Rubric,
        server: SyncItem.Rubric,
        gradeScales: ImmutableList<GradeScale>,
    ): SyncItem.Rubric {
        if (base == null) return local
        val merged = RubricThreeWayMerge.merge(base.rubric, local.rubric, server.rubric, gradeScales)
        if (!RubricStructureValidator.isValid(merged)) return local
        return SyncItem.Rubric(
            rubric = merged,
            sortKey = pick(base.sortKey, local.sortKey, server.sortKey),
            sourceShareId = pick(base.sourceShareId, local.sourceShareId, server.sourceShareId),
        )
    }

    private fun <T> pick(base: T, local: T, server: T): T = if (local == base) server else local
}
