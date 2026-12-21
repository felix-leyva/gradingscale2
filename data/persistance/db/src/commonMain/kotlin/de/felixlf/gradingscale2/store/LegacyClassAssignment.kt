package de.felixlf.gradingscale2.store

import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.rubric.SchoolClassNames
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentMapOf

/**
 * Same rule as 4.sqm step 2: legacy evaluations in list order (oldest first) join the first class whose name matches
 * their group (SchoolClassNames); otherwise they create 'class-<evaluationId>' named with their trimmed spelling. A
 * blank group never matches, so it always gets its own blank class.
 */
internal object LegacyClassAssignment {
    fun assign(existingClasses: PersistentList<SchoolClass>, legacyEvaluations: List<StoredEvaluation>): LegacyClassAssignmentResult =
        legacyEvaluations.fold(LegacyClassAssignmentResult(existingClasses, persistentMapOf())) { result, evaluation ->
            val matching = result.classes.firstOrNull { SchoolClassNames.matches(it.name, evaluation.groupName) }
            if (matching != null) {
                result.copy(classIdByEvaluationId = result.classIdByEvaluationId.put(evaluation.id, matching.id))
            } else {
                val created = SchoolClass(id = CLASS_ID_PREFIX + evaluation.id, name = evaluation.groupName.trim())
                LegacyClassAssignmentResult(
                    classes = result.classes.add(created),
                    classIdByEvaluationId = result.classIdByEvaluationId.put(evaluation.id, created.id),
                )
            }
        }

    private const val CLASS_ID_PREFIX = "class-"
}
