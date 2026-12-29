package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.ServerAccount
import de.felixlf.gradingscale2.db.SyncRowSamples
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType

/** Compares the end with what the teacher did: devices can also agree on a loss. */
internal class LossCheck(private val ledger: TeacherLedger) {
    fun problems(end: StoredTables): List<ConvergenceProblem> = oldGrades(end) +
        (ledger.known - end.keys).filterNot(::isExplained).map { ServerAccount.encoded(it) }.sorted()
            .map { ConvergenceProblem(Check.NOTHING_LOST, "$it is gone without a reason") }

    private fun oldGrades(end: StoredTables): List<ConvergenceProblem> = end.gradeValues
        .filter { (cell, value) -> cell !in ledger.restored && value in ledger.superseded[cell].orEmpty() }
        .map { (cell, value) -> ConvergenceProblem(Check.NO_OLD_GRADE, "${ServerAccount.encoded(cell)} has $value again") }

    private fun isExplained(key: RowKey): Boolean = when (key.collection) {
        SyncCollectionType.CriterionGrades -> isGradeExplained(key)
        SyncCollectionType.ClassMembers -> ledger.isTakenOut(key) || isDeleted(SyncCollectionType.Classes, key.components[0]) ||
            isDeleted(SyncCollectionType.Students, key.components[1])
        SyncCollectionType.Evaluations -> isEvaluationDeleted(key.components.single())
        SyncCollectionType.Grades ->
            isDeleted(SyncCollectionType.GradeScales, ledger.scaleOfGrade.getValue(key.components.single()))
        // Rosters follow the class: see RuleCheck.
        SyncCollectionType.RosterRows -> true
        else -> key in ledger.deleted
    }

    /** That the pupil left the class is no reason. */
    private fun isGradeExplained(cell: RowKey): Boolean {
        val (evaluation, pupil) = cell.components
        return ledger.isTakenOut(cell) || cell in ledger.takenByRubric || cell in ledger.setAside ||
            isEvaluationDeleted(evaluation) || isDeleted(SyncCollectionType.Students, pupil)
    }

    private fun isEvaluationDeleted(id: String): Boolean = isDeleted(SyncCollectionType.Evaluations, id) ||
        ledger.rubricsOf[id].orEmpty().any { isDeleted(SyncCollectionType.Rubrics, it) }

    private fun isDeleted(collection: SyncCollectionType, id: String): Boolean = SyncRowSamples.key(collection, id) in ledger.deleted
}
