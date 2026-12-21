package de.felixlf.gradingscale2.store

import kotlinx.collections.immutable.toPersistentList

/**
 * Pure legacy → v2 upgrade with the same rules and deterministic ids as 4.sqm, so a v1 store read before any write
 * shows the same ids the later write persists. Only evaluations with a blank classId are legacy-shaped (the v2
 * validator never writes one), and only those are migrated; v2-shaped evaluations are kept as they are, whatever
 * schemaVersion says. Returns the same instance when nothing is legacy-shaped, so the store can skip the write.
 */
internal object RubricStoreMigration {
    fun migrate(data: RubricStoreData): RubricStoreData {
        val legacyEvaluations = data.evaluations.filter { it.classId.isBlank() }
        if (legacyEvaluations.isEmpty()) return data
        val assignment = LegacyClassAssignment.assign(data.classes, legacyEvaluations)
        val matching = LegacyStudentMatching.match(legacyEvaluations, assignment, data.students)
        val evaluations = data.evaluations.map { evaluation ->
            val classId = assignment.classIdByEvaluationId[evaluation.id]
            if (classId == null) {
                LegacyRosterFill.appendNewMembers(evaluation, matching.classes)
            } else {
                LegacyRosterFill.fillEvaluation(evaluation, classId, matching.entries, matching.classes)
            }
        }
        return data.copy(
            schemaVersion = RubricStoreData.CURRENT_VERSION,
            evaluations = evaluations.toPersistentList(),
            criterionGrades = LegacyRosterFill.remapGrades(
                grades = data.criterionGrades,
                legacyEvaluationIds = legacyEvaluations.map { it.id }.toSet(),
                entries = matching.entries,
            ),
            students = matching.students,
            classes = matching.classes,
        )
    }
}
