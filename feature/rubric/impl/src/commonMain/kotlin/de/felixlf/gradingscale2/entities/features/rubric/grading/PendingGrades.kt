package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationResults
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.toPersistentMap

/** Pure reconciliation of the writer's pending writes with what the store has shown (no coroutines). */
internal object PendingGrades {
    /** True when [results] already contain [entry]'s expected state: same levelKey and exactPercent, or no grade for a clear. */
    fun isObserved(entry: PendingGrade, results: EvaluationResults): Boolean {
        val stored = results.resultForStudent(entry.target.studentId)
            ?.grades
            ?.firstOrNull { it.criterionId == entry.target.criterionId }
        val expected = entry.expected ?: return stored == null
        return stored?.levelKey == expected.levelKey && stored.exactPercent == expected.exactPercent
    }

    /**
     * Graded leaf ids of [studentId] as the teacher expects them: the calculator's graded leaves, plus unobserved
     * InFlight / Written sets, minus unobserved InFlight / Written clears. Failed entries and other students are ignored.
     */
    fun expectedGradedLeafIds(studentId: String, results: EvaluationResults, entries: Collection<PendingGrade>): Set<String> {
        val graded = results.resultForStudent(studentId)?.result?.mainCriteria.orEmpty()
            .flatMap { it.leaves }
            .filter { it.isGraded }
            .map { it.criterionId }
        val unobserved = entries.filter {
            it.target.studentId == studentId && it.phase != PendingGradePhase.Failed && !isObserved(it, results)
        }
        val sets = unobserved.filter { it.expected != null }.map { it.target.criterionId }
        val clears = unobserved.filter { it.expected == null }.map { it.target.criterionId }.toSet()
        return (graded + sets).toSet() - clears
    }

    /** Saving while [studentId] has an InFlight entry or an unobserved Written one, else Failed if one failed, else Saved. */
    fun statusFor(studentId: String, results: EvaluationResults, entries: Collection<PendingGrade>): GradingSaveStatus {
        val own = entries.filter { it.target.studentId == studentId }
        return when {
            own.any { it.isSaving(results) } -> GradingSaveStatus.Saving
            own.any { it.phase == PendingGradePhase.Failed } -> GradingSaveStatus.Failed
            else -> GradingSaveStatus.Saved
        }
    }

    /**
     * Called on every results emission: drops Written entries the results show, and entries of any phase whose
     * criterion is no longer a leaf or whose student left the evaluation (they would stay "saving…" / "not saved" for
     * ever). InFlight entries are otherwise kept: their completion decides.
     */
    fun prune(entries: PersistentMap<GradeTarget, PendingGrade>, results: EvaluationResults): PersistentMap<GradeTarget, PendingGrade> {
        val studentIds = results.evaluation.students.map { it.student.id }.toSet()
        return entries.filterValues { entry ->
            entry.target.criterionId in results.rubric.leafCriterionIds &&
                entry.target.studentId in studentIds &&
                !(entry.phase == PendingGradePhase.Written && isObserved(entry, results))
        }.toPersistentMap()
    }

    /**
     * Applied when [write] finished ([ok] = the use case returned Some). A write that is no longer the entry of its
     * target (a newer write replaced it, or the map was reset) changes nothing. Ok: every Failed entry of the student
     * is cleared (decided here, not by observation, so a write that changes nothing clears it too), and the entry is
     * removed when [latest] already shows it (a no-op write never re-emits: DAO, repository and use case are
     * distinctUntilChanged), else it becomes Written. Not ok: it becomes Failed.
     */
    fun complete(
        entries: PersistentMap<GradeTarget, PendingGrade>,
        write: PendingGrade,
        ok: Boolean,
        latest: EvaluationResults?,
    ): Completion {
        if (!isCurrent(entries, write)) return Completion(entries, isCurrent = false)
        val updated = if (ok) {
            val withoutFailures = entries.filterValues {
                !(it.target.studentId == write.target.studentId && it.phase == PendingGradePhase.Failed)
            }.toPersistentMap()
            if (latest != null && isObserved(write, latest)) {
                withoutFailures.removing(write.target)
            } else {
                withoutFailures.putting(write.target, write.copy(phase = PendingGradePhase.Written))
            }
        } else {
            entries.putting(write.target, write.copy(phase = PendingGradePhase.Failed))
        }
        return Completion(updated, isCurrent = true)
    }

    /** True while [write] is still the entry of its target: no newer write replaced it and the map was not reset. */
    fun isCurrent(entries: Map<GradeTarget, PendingGrade>, write: PendingGrade): Boolean = entries[write.target]?.writeId == write.writeId

    private fun PendingGrade.isSaving(results: EvaluationResults): Boolean =
        phase == PendingGradePhase.InFlight || (phase == PendingGradePhase.Written && !isObserved(this, results))

    /** [isCurrent] false = the completion belonged to a superseded write: no status, snackbar or streak change. */
    data class Completion(val entries: PersistentMap<GradeTarget, PendingGrade>, val isCurrent: Boolean)
}
