package de.felixlf.gradingscale2.store

import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList

/**
 * Same rule as 4.sqm step 3: the k-th student with exactly this name in an evaluation is the k-th member with that
 * name in its class (class order = creation order), otherwise a new student '<evaluationId>/<oldStudentId>' is created
 * and joins the class. Names match exactly (case and spaces), because two "Anna"s in one class are two people (§8.2).
 */
internal object LegacyStudentMatching {
    fun match(
        legacyEvaluations: List<StoredEvaluation>,
        assignment: LegacyClassAssignmentResult,
        existingStudents: List<Student>,
    ): LegacyStudentMatchingResult {
        val initial = LegacyStudentMatchingResult(existingStudents.toPersistentList(), assignment.classes, persistentListOf())
        return legacyEvaluations.fold(initial) { result, evaluation ->
            val classId = assignment.classIdByEvaluationId.getValue(evaluation.id)
            evaluation.students.foldIndexed(result) { position, accumulated, legacyStudent ->
                val nameRank = evaluation.students.take(position).count { it.name == legacyStudent.name }
                matchOne(accumulated, evaluation.id, classId, legacyStudent, nameRank, position)
            }
        }
    }

    private fun matchOne(
        result: LegacyStudentMatchingResult,
        evaluationId: String,
        classId: String,
        legacyStudent: Student,
        nameRank: Int,
        position: Int,
    ): LegacyStudentMatchingResult {
        val schoolClass = result.classes.first { it.id == classId }
        val namesById = result.students.associate { it.id to it.name }
        val existingId = schoolClass.studentIds.filter { namesById[it] == legacyStudent.name }.getOrNull(nameRank)
        val studentId = existingId ?: "$evaluationId/${legacyStudent.id}"
        val entry = MatchedRosterEntry(evaluationId, legacyStudent.id, studentId, position)
        if (existingId != null) return result.copy(entries = result.entries.add(entry))
        return LegacyStudentMatchingResult(
            students = result.students.add(Student(id = studentId, name = legacyStudent.name)),
            classes = result.classes.replaceClass(schoolClass.copy(studentIds = schoolClass.studentIds.add(studentId))),
            entries = result.entries.add(entry),
        )
    }

    private fun List<SchoolClass>.replaceClass(updated: SchoolClass) =
        map { if (it.id == updated.id) updated else it }.toPersistentList()
}
