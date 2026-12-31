package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.ServerAccount
import de.felixlf.gradingscale2.db.SyncRowSamples
import de.felixlf.gradingscale2.entities.rubric.RubricPart
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType

/** Compares the end with what the teacher did: devices can also agree on a loss. */
internal class LossCheck(private val ledger: TeacherLedger) {
    fun problems(end: StoredTables): List<ConvergenceProblem> = oldGrades(end) +
        (ledger.known - end.keys).filterNot(::isExplained).map { ServerAccount.encoded(it) }.sorted()
            .map { ConvergenceProblem(Check.NOTHING_LOST, "$it is gone without a reason") } +
        returnedRubrics(end)

    private fun oldGrades(end: StoredTables): List<ConvergenceProblem> = end.gradeValues
        .filter { (cell, value) -> cell !in ledger.restored && value in ledger.superseded[cell].orEmpty() }
        .map { (cell, value) -> ConvergenceProblem(Check.NO_OLD_GRADE, "${ServerAccount.encoded(cell)} has $value again") }

    private fun returnedRubrics(end: StoredTables): List<ConvergenceProblem> =
        end.rubrics.keys.filter { isDeleted(SyncCollectionType.Rubrics, it) }.sorted().flatMap { id ->
            val lost = ledger.rubrics.lostPieces(id, end)
            listOfNotNull(
                ConvergenceProblem(Check.RETURNED_WHOLE, "$id came back without $lost").takeIf { lost != RubricPieces() },
                ConvergenceProblem(Check.DELETED_STAYS, "$id is back and nothing needed it").takeUnless { isReturnExplained(id) },
            )
        }

    private fun isReturnExplained(rubricId: String): Boolean {
        val evaluations = ledger.rubricsOf.filterValues { rubricId in it }.keys
        val deletions = ledger.rubricDeletions.filter { it.rubricId == rubricId }
        return ledger.hasFalseOldCopy || deletions.any { (evaluations - it.knownEvaluations).isNotEmpty() }
    }

    private fun isExplained(key: RowKey): Boolean = when (key.collection) {
        SyncCollectionType.CriterionGrades -> isGradeExplained(key)
        SyncCollectionType.ClassMembers -> ledger.isTakenOut(key) || isDeleted(SyncCollectionType.Classes, key.components[0]) ||
            isDeleted(SyncCollectionType.Students, key.components[1])
        SyncCollectionType.Evaluations -> isDeleted(SyncCollectionType.Evaluations, key.components.single())
        SyncCollectionType.Grades ->
            isDeleted(SyncCollectionType.GradeScales, ledger.scaleOfGrade.getValue(key.components.single()))
        // Rosters follow the class: see RuleCheck.
        SyncCollectionType.RosterRows -> true
        else -> key in ledger.deleted
    }

    /** That the pupil left the class is no reason. */
    private fun isGradeExplained(cell: RowKey): Boolean {
        val (evaluation, pupil) = cell.components
        return ledger.isTakenOut(cell) || cell in ledger.takenByRubric || isSetAsideExplained(cell) ||
            isDeleted(SyncCollectionType.Evaluations, evaluation) || isDeleted(SyncCollectionType.Students, pupil)
    }

    /**
     * A grade is set aside when its criterion is gone. That is a loss too, unless a teacher took the criterion away, two devices
     * changed the criteria and one of them had to lose, or the evaluation got another rubric.
     */
    private fun isSetAsideExplained(cell: RowKey): Boolean {
        val (evaluation, _, criterion) = cell.components
        val rubrics = ledger.rubricsOf.getValue(evaluation)
        return cell in ledger.setAside && (
            rubrics.size > 1 || rubrics.any {
                ledger.rubrics.isLeafRemoved(it, criterion) || ledger.rubrics.isOverruled(it, RubricPart.Criteria)
            }
            )
    }

    private fun isDeleted(collection: SyncCollectionType, id: String): Boolean = SyncRowSamples.key(collection, id) in ledger.deleted
}
