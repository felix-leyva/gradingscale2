package de.felixlf.gradingscale2.webmigration

import arrow.core.Either
import arrow.core.raise.either
import de.felixlf.gradingscale2.damaged.DamagedDataKind
import de.felixlf.gradingscale2.damaged.DamagedDataReporter
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGrade
import kotlinx.collections.immutable.toImmutableList
import kotlinx.serialization.json.JsonElement

/** Turns the three stored documents into rows. */
internal class LegacyWebReader(
    private val reporter: DamagedDataReporter,
) {
    /** Writes nothing. The result is referentially consistent: writing it cannot hit a key or foreign-key constraint. */
    fun read(text: LegacyWebText): Either<LegacyMigrationError, LegacyWebRows> = either {
        val (scales) = LegacyStoreParser.lists(LegacyStore.GRADE_SCALES, text.gradeScales, "gradeScales").bind()
        val (weighted) = LegacyStoreParser.lists(LegacyStore.WEIGHTED_GRADES, text.weightedGrades, "weightedGrades").bind()
        val document = LegacyStoreParser
            .lists(LegacyStore.RUBRICS, text.rubrics, "rubrics", "students", "classes", "evaluations", "criterionGrades")
            .bind()
        val (rubrics, students, classes, evaluations, criterionGrades) = document
        rows(
            scales = LegacyScaleReader.read(scales),
            weighted = weightedGrades(weighted),
            rubrics = LegacyRubricReader.read(rubrics),
            classRows = LegacyClassReader.read(students, classes, evaluations, criterionGrades),
        )
    }

    private fun weightedGrades(items: List<JsonElement>): LegacyFiltered<WeightedGrade> =
        LegacyItemDecoder.decode(items, DamagedDataKind.WEIGHTED_GRADE, WeightedGrade.serializer())
            .keepFirstBy(DamagedDataKind.WEIGHTED_GRADE, WeightedGrade::uuid, WeightedGrade::uuid)

    private fun rows(
        scales: LegacyCopied<LegacyGradeScale>,
        weighted: LegacyFiltered<WeightedGrade>,
        rubrics: LegacyCopied<LegacyRubric>,
        classRows: LegacyClassRows,
    ): LegacyWebRows {
        val kept = LegacyOrphanFilter.filter(classRows, rubrics.items.kept)
        val skipped = scales.items.skipped + weighted.skipped + rubrics.items.skipped +
            kept.students.skipped + kept.classes.skipped + kept.evaluations.skipped + kept.criterionGrades.skipped
        skipped.forEach { reporter.report(it.kind, it.id, it.reason) }
        return LegacyWebRows(
            gradeScales = scales.items.kept,
            weightedGrades = weighted.kept,
            students = kept.students.kept,
            classes = kept.classes.kept,
            rubrics = rubrics.items.kept,
            evaluations = kept.evaluations.kept,
            criterionGrades = kept.criterionGrades.kept.map(::storableInRows).toImmutableList(),
            skippedItems = skipped.size,
            damagedItems = scales.damagedItems + rubrics.damagedItems + kept.criterionGrades.kept.count(::isNotANumber),
        )
    }

    /**
     * SQLite binds NaN as NULL, which means "the level's own percent" and would turn a damaged grade into a valid one. It
     * stays damaged with a value out of range instead; ±∞ and other such values are stored as they are.
     */
    private fun storableInRows(grade: CriterionGrade): CriterionGrade =
        if (isNotANumber(grade)) grade.copy(exactPercent = NOT_A_NUMBER_IN_ROWS) else grade

    private fun isNotANumber(grade: CriterionGrade): Boolean = grade.exactPercent?.isNaN() == true

    private companion object {
        const val NOT_A_NUMBER_IN_ROWS = -1.0
    }
}
