package de.felixlf.gradingscale2.webmigration

import de.felixlf.gradingscale2.damaged.DamagedDataKind
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.store.storedId
import kotlinx.collections.immutable.toImmutableList
import kotlinx.serialization.json.JsonElement

/** The stored grade scales as rows. Damaged ones are copied too, so that they stay where the other platforms keep them. */
internal object LegacyScaleReader {
    fun read(items: List<JsonElement>): LegacyCopied<LegacyGradeScale> {
        val scales = LegacyItemDecoder.decode(items, DamagedDataKind.GRADE_SCALE, LegacyGradeScale.serializer())
            .keepIf(DamagedDataKind.GRADE_SCALE, "has a number that rows cannot hold", LegacyGradeScale::id) { it.isFinite() }
            .keepFirstBy(DamagedDataKind.GRADE_SCALE, LegacyGradeScale::id, LegacyGradeScale::id)
        val refused = refusedByModel(items)
        val rows = withUniqueGrades(scales)
        return LegacyCopied(
            items = rows.copy(kept = (rows.kept + placeholders(items, scales.kept)).toImmutableList()),
            damagedItems = scales.kept.count { it in refused },
        )
    }

    private fun LegacyGradeScale.isFinite(): Boolean = totalPoints.isFinite() && grades.all { it.percentage.isFinite() }

    private fun refusedByModel(items: List<JsonElement>): Set<LegacyGradeScale> =
        items
            .filter { LegacyItemDecoder.decodeOrNone(it, GradeScale.serializer()).isNone() }
            .mapNotNull { LegacyItemDecoder.decodeOrNone(it, LegacyGradeScale.serializer()).getOrNull() }
            .toSet()

    /** A grade uuid is a key across all scales, and the grade insert would move an earlier grade to the later scale. */
    private fun withUniqueGrades(scales: LegacyFiltered<LegacyGradeScale>): LegacyFiltered<LegacyGradeScale> {
        val grades = scales.kept.withIndex().flatMap { (index, scale) -> scale.grades.map { IndexedValue(index, it) } }
        val unique = LegacyFiltered(grades.toImmutableList())
            .keepFirstBy(DamagedDataKind.GRADE, { it.value.uuid }, { it.value.uuid })
        val gradesByScale = unique.kept.groupBy({ it.index }, { it.value })
        return scales
            .copy(kept = scales.kept.mapIndexed { index, scale -> scale.copy(grades = gradesByScale[index].orEmpty()) }.toImmutableList())
            .alsoSkipping(unique.skipped)
    }

    /**
     * A scale that is skipped whole still takes its id, with a row that every read hides (no points): the id is not free,
     * and its rubrics keep pointing at that scale. The id mapping (6.sqm) leaves such a damaged row alone.
     */
    private fun placeholders(items: List<JsonElement>, copied: List<LegacyGradeScale>): List<LegacyGradeScale> {
        val copiedIds = copied.map { it.id }.toSet()
        return items
            .mapNotNull { it.storedId() }
            .distinct()
            .filterNot { it in copiedIds }
            .map { id -> LegacyGradeScale(id = id, gradeScaleName = "", totalPoints = 0.0, grades = emptyList()) }
    }
}
