package de.felixlf.gradingscale2.entities.daos

import arrow.core.Option
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass

/**
 * Transitional until #22 (delete it with the EditEvaluationUseCase bridge): the old per-evaluation edits need
 * multi-table writes that must be atomic, and they have no place in the target class API.
 */
interface TransitionalEvaluationClassDao {
    /**
     * "Remove student from this evaluation": in one transaction, deletes the student's grades and roster row in
     * [evaluationId]; if they are still a member of its class, also removes the membership and applies the roster
     * rules to the sibling evaluations. This also removes a leaver whose row stayed after their last grade was cleared.
     * None when the student is not on that roster.
     */
    suspend fun removeRosterStudent(evaluationId: String, studentId: String): Option<Unit>

    /** The old details dialog (name + group): evaluation name and its class's name in one transaction. */
    suspend fun updateDetails(evaluationId: String, name: String, className: String): Option<Unit>

    /**
     * Interim create with a new class: class and evaluation (roster materialized from the class) in one transaction.
     * None when the rubric is missing or the class id exists already; nothing is written then.
     */
    suspend fun insertWithNewClass(evaluation: Evaluation, newClass: SchoolClass): Option<Unit>
}
