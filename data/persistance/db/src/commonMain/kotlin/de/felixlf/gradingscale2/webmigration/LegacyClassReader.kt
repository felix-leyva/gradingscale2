package de.felixlf.gradingscale2.webmigration

import de.felixlf.gradingscale2.damaged.DamagedDataKind
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.store.RubricStoreData
import de.felixlf.gradingscale2.store.RubricStoreMigration
import de.felixlf.gradingscale2.store.StoredEvaluation
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.json.JsonElement

/**
 * Decodes the classes half and runs the pre-classes upgrade over it. The order matters: the upgrade has to run before
 * [LegacyOrphanFilter], which would otherwise drop every pre-classes evaluation (they have no class yet).
 */
internal object LegacyClassReader {
    fun read(
        students: List<JsonElement>,
        classes: List<JsonElement>,
        evaluations: List<JsonElement>,
        criterionGrades: List<JsonElement>,
    ): LegacyClassRows = upgraded(
        LegacyClassRows(
            students = LegacyItemDecoder.decode(students, DamagedDataKind.STUDENT, Student.serializer())
                .keepFirstBy(DamagedDataKind.STUDENT, Student::id, Student::id),
            classes = LegacyItemDecoder.decode(classes, DamagedDataKind.CLASS, SchoolClass.serializer())
                .keepFirstBy(DamagedDataKind.CLASS, SchoolClass::id, SchoolClass::id),
            evaluations = LegacyItemDecoder.decode(evaluations, DamagedDataKind.EVALUATION, StoredEvaluation.serializer())
                .keepFirstBy(DamagedDataKind.EVALUATION, StoredEvaluation::id, StoredEvaluation::id),
            // The model refuses a non-finite or out-of-range exactPercent, so no such grade gets through the decode.
            criterionGrades = LegacyItemDecoder.decode(criterionGrades, DamagedDataKind.CRITERION_GRADE, CriterionGrade.serializer()),
        ),
    )

    fun gradeId(grade: CriterionGrade): String = "${grade.evaluationId}/${grade.criterionId}"

    private fun upgraded(rows: LegacyClassRows): LegacyClassRows {
        val upgraded = RubricStoreMigration.migrate(
            RubricStoreData(
                students = rows.students.kept.toPersistentList(),
                classes = rows.classes.kept.toPersistentList(),
                evaluations = rows.evaluations.kept.toPersistentList(),
                criterionGrades = rows.criterionGrades.kept.toPersistentList(),
            ),
        )
        val unmatched = rows.criterionGrades.kept.size - upgraded.criterionGrades.size
        val lost = LegacySkip(DamagedDataKind.CRITERION_GRADE, "without id", "pre-classes grade without its student")
        return LegacyClassRows(
            students = rows.students.copy(kept = upgraded.students.toImmutableList()),
            classes = rows.classes.copy(kept = upgraded.classes.toImmutableList()),
            evaluations = rows.evaluations.copy(kept = upgraded.evaluations.toImmutableList()),
            criterionGrades = rows.criterionGrades
                .copy(kept = upgraded.criterionGrades.toImmutableList())
                .alsoSkipping(List(unmatched) { lost }),
        )
    }
}
