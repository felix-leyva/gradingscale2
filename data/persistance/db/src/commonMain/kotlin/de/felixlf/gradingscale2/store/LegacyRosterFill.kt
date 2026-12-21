package de.felixlf.gradingscale2.store

import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList

/**
 * Same rules as 4.sqm steps 4–5: a legacy roster is its own migrated lines (positions kept) plus the other members of
 * its class appended as "Not started" (OQ-2 A: roster = class ∪ graded), and its grades move to the global ids.
 */
internal object LegacyRosterFill {
    fun fillEvaluation(
        evaluation: StoredEvaluation,
        classId: String,
        entries: List<MatchedRosterEntry>,
        classes: List<SchoolClass>,
    ): StoredEvaluation {
        val ownIds = entries.filter { it.evaluationId == evaluation.id }.sortedBy { it.position }.map { it.studentId }
        val appendedIds = classes.first { it.id == classId }.studentIds.filterNot { it in ownIds }
        return StoredEvaluation(
            id = evaluation.id,
            rubricId = evaluation.rubricId,
            name = evaluation.name,
            classId = classId,
            roster = (ownIds + appendedIds).map { StoredRosterEntry(studentId = it) }.toPersistentList(),
        )
    }

    /** AC-4 add rule for v2 evaluations of a class that gained members during a mixed-snapshot migration. */
    fun appendNewMembers(evaluation: StoredEvaluation, classes: List<SchoolClass>): StoredEvaluation {
        val members = classes.firstOrNull { it.id == evaluation.classId }?.studentIds ?: return evaluation
        val rosterIds = evaluation.roster.map { it.studentId }.toSet()
        val missing = members.filterNot { it in rosterIds }
        if (missing.isEmpty()) return evaluation
        return evaluation.copy(roster = evaluation.roster.addAll(missing.map { StoredRosterEntry(studentId = it) }))
    }

    /** Only legacy grades are remapped; a grade whose old student is not on its roster is dropped, like the SQL join. */
    fun remapGrades(
        grades: PersistentList<CriterionGrade>,
        legacyEvaluationIds: Set<String>,
        entries: List<MatchedRosterEntry>,
    ): PersistentList<CriterionGrade> {
        val studentIdByKey = entries.associate { LegacyGradeKey(it.evaluationId, it.oldStudentId) to it.studentId }
        return grades.mapNotNull { grade ->
            if (grade.evaluationId !in legacyEvaluationIds) {
                grade
            } else {
                studentIdByKey[LegacyGradeKey(grade.evaluationId, grade.studentId)]?.let { grade.copy(studentId = it) }
            }
        }.toPersistentList()
    }
}
