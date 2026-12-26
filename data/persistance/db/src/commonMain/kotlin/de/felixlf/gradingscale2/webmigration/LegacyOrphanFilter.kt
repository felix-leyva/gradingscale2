package de.felixlf.gradingscale2.webmigration

import de.felixlf.gradingscale2.damaged.DamagedDataKind
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.store.StoredEvaluation
import de.felixlf.gradingscale2.store.StoredRosterEntry
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList

/** Drops what would break a primary or foreign key: duplicates (also those of the upgrade) and orphans. */
internal object LegacyOrphanFilter {
    fun filter(rows: LegacyClassRows, rubrics: List<LegacyRubric>): LegacyClassRows {
        val students = rows.students.keepFirstBy(DamagedDataKind.STUDENT, Student::id, Student::id)
        val studentIds = students.kept.map { it.id }.toSet()
        val classes = withKnownMembers(rows.classes.keepFirstBy(DamagedDataKind.CLASS, SchoolClass::id, SchoolClass::id), studentIds)
        val evaluations = withKnownRosters(withParents(rows.evaluations, rubrics, classes.kept), studentIds)
        return LegacyClassRows(students, classes, evaluations, gradable(rows.criterionGrades, evaluations.kept, rubrics))
    }

    private fun withKnownMembers(classes: LegacyFiltered<SchoolClass>, studentIds: Set<String>): LegacyFiltered<SchoolClass> {
        val members = classes.kept.map { schoolClass ->
            LegacyFiltered(schoolClass.studentIds.toImmutableList())
                .keepFirstBy(DamagedDataKind.CLASS, { schoolClass.id }, { it })
                .keepIf(DamagedDataKind.CLASS, "member without its student", { schoolClass.id }) { it in studentIds }
        }
        val rows = classes.kept.zip(members) { schoolClass, kept -> schoolClass.copy(studentIds = kept.kept.toPersistentList()) }
        return classes.copy(kept = rows.toImmutableList()).alsoSkipping(members.flatMap { it.skipped })
    }

    private fun withParents(
        evaluations: LegacyFiltered<StoredEvaluation>,
        rubrics: List<LegacyRubric>,
        classes: List<SchoolClass>,
    ): LegacyFiltered<StoredEvaluation> {
        val rubricIds = rubrics.map { it.id }.toSet()
        val classIds = classes.map { it.id }.toSet()
        return evaluations.keepIf(DamagedDataKind.EVALUATION, "without its rubric or class", StoredEvaluation::id) {
            it.rubricId in rubricIds && it.classId in classIds
        }
    }

    private fun withKnownRosters(
        evaluations: LegacyFiltered<StoredEvaluation>,
        studentIds: Set<String>,
    ): LegacyFiltered<StoredEvaluation> {
        val rosters = evaluations.kept.map { evaluation ->
            LegacyFiltered(evaluation.roster.toImmutableList())
                .keepFirstBy(DamagedDataKind.EVALUATION, { evaluation.id }, StoredRosterEntry::studentId)
                .keepIf(DamagedDataKind.EVALUATION, "roster line without its student", { evaluation.id }) { it.studentId in studentIds }
        }
        val rows = evaluations.kept.zip(rosters) { evaluation, roster -> evaluation.copy(roster = roster.kept.toPersistentList()) }
        return evaluations.copy(kept = rows.toImmutableList()).alsoSkipping(rosters.flatMap { it.skipped })
    }

    private fun gradable(
        grades: LegacyFiltered<CriterionGrade>,
        evaluations: List<StoredEvaluation>,
        rubrics: List<LegacyRubric>,
    ): LegacyFiltered<CriterionGrade> {
        val criterionIdsByRubric = rubrics.associate { rubric ->
            rubric.id to rubric.criteria.flatMap { main -> listOf(main.id) + main.subCriteria.map { it.id } }.toSet()
        }
        val evaluationById = evaluations.associateBy { it.id }
        val rosterLines = evaluations
            .flatMap { evaluation -> evaluation.roster.map { LegacyRosterLine(evaluation.id, it.studentId) } }
            .toSet()
        return grades
            .keepFirstBy(DamagedDataKind.CRITERION_GRADE, LegacyClassReader::gradeId) {
                LegacyCriterionGradeKey(it.evaluationId, it.studentId, it.criterionId)
            }
            .keepIf(DamagedDataKind.CRITERION_GRADE, "without its roster line or criterion", LegacyClassReader::gradeId) {
                val rubricId = evaluationById[it.evaluationId]?.rubricId
                LegacyRosterLine(it.evaluationId, it.studentId) in rosterLines && it.criterionId in criterionIdsByRubric[rubricId].orEmpty()
            }
    }
}
