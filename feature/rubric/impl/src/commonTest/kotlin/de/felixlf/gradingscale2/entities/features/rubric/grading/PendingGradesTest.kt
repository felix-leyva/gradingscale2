package de.felixlf.gradingscale2.entities.features.rubric.grading

import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.ANNA
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.EVALUATION_ID
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.LENA
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingTestFixtures.grade
import de.felixlf.gradingscale2.entities.features.rubric.grading.PendingGradePhase.Failed
import de.felixlf.gradingscale2.entities.features.rubric.grading.PendingGradePhase.InFlight
import de.felixlf.gradingscale2.entities.features.rubric.grading.PendingGradePhase.Written
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentMap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PendingGradesTest {
    private val results = GradingTestFixtures.results()

    private fun entry(
        studentId: String,
        criterionId: String,
        expected: CriterionGrade?,
        phase: PendingGradePhase = InFlight,
        writeId: Long = 1,
    ) = PendingGrade(EVALUATION_ID, GradeTarget(studentId, criterionId), expected, phase, writeId)

    private fun set(studentId: String, criterionId: String, levelKey: String, phase: PendingGradePhase = InFlight, exact: Double? = null) =
        entry(studentId, criterionId, grade(studentId, criterionId, levelKey, exact), phase)

    private fun clear(studentId: String, criterionId: String, phase: PendingGradePhase = InFlight) = entry(
        studentId,
        criterionId,
        null,
        phase,
    )

    private fun mapOf(vararg entries: PendingGrade) = entries.associateBy { it.target }.toPersistentMap()

    @Test
    fun isObserved_set_needsTheSameLevelAndExactValue() {
        assertTrue(PendingGrades.isObserved(set(LENA, "accents", "de-2", exact = 0.88), results))
        assertFalse(PendingGrades.isObserved(set(LENA, "accents", "de-2", exact = 0.87), results))
        assertFalse(PendingGrades.isObserved(set(LENA, "accents", "de-2"), results))
        assertFalse(PendingGrades.isObserved(set(LENA, "accents", "de-3", exact = 0.88), results))
        assertTrue(PendingGrades.isObserved(set(LENA, "range", "de-1"), results))
        assertFalse(PendingGrades.isObserved(set(LENA, "conj", "de-1"), results))
    }

    @Test
    fun isObserved_clear_isObservedWhenNothingIsStored() {
        assertTrue(PendingGrades.isObserved(clear(LENA, "conj"), results))
        assertFalse(PendingGrades.isObserved(clear(LENA, "range"), results))
        // Another student's grade on the same leaf is not Lena's.
        assertFalse(PendingGrades.isObserved(clear(ANNA, "conj"), results))
    }

    @Test
    fun expectedGradedLeafIds_addsUnobservedSetsAndRemovesUnobservedClears() {
        val entries = listOf(
            set(ANNA, "exec", "de-6"),
            clear(ANNA, "range"),
            set(LENA, "conj", "de-3", Written),
            clear(LENA, "range", InFlight),
        )
        assertEquals(setOf("wordchoice", "accents", "conj"), PendingGrades.expectedGradedLeafIds(LENA, results, entries))
    }

    @Test
    fun expectedGradedLeafIds_ignoresFailedAndOtherStudents() {
        val entries = listOf(set(ANNA, "conj", "de-1", Failed), set(ANNA, "structure", "de-1"), set(LENA, "conj", "de-3", Failed))
        assertEquals(setOf("range", "wordchoice", "accents"), PendingGrades.expectedGradedLeafIds(LENA, results, entries))
    }

    @Test
    fun expectedGradedLeafIds_studentNotInResults_onlyCountsPendingSets() {
        assertEquals(setOf("conj"), PendingGrades.expectedGradedLeafIds("new", results, listOf(set("new", "conj", "de-3"))))
    }

    @Test
    fun statusFor_inFlightIsSavingEvenWhenAlreadyObserved() {
        assertEquals(GradingSaveStatus.Saving, PendingGrades.statusFor(LENA, results, listOf(set(LENA, "range", "de-1"))))
    }

    @Test
    fun statusFor_writtenIsSavingUntilObserved() {
        assertEquals(GradingSaveStatus.Saving, PendingGrades.statusFor(LENA, results, listOf(set(LENA, "conj", "de-3", Written))))
        assertEquals(GradingSaveStatus.Saved, PendingGrades.statusFor(LENA, results, listOf(set(LENA, "range", "de-1", Written))))
    }

    @Test
    fun statusFor_failedWithoutSaving_isFailed_andSavingWins() {
        val failed = set(LENA, "conj", "de-3", Failed)
        assertEquals(GradingSaveStatus.Failed, PendingGrades.statusFor(LENA, results, listOf(failed)))
        assertEquals(GradingSaveStatus.Saving, PendingGrades.statusFor(LENA, results, listOf(failed, set(LENA, "structure", "de-1"))))
    }

    @Test
    fun statusFor_otherStudentsEntries_areIgnored() {
        val entries = listOf(set(ANNA, "conj", "de-1", Failed), set(ANNA, "range", "de-1"))
        assertEquals(GradingSaveStatus.Saved, PendingGrades.statusFor(LENA, results, entries))
        assertEquals(GradingSaveStatus.Saved, PendingGrades.statusFor(LENA, results, emptyList()))
    }

    @Test
    fun prune_dropsObservedWrittenEntriesOnly() {
        val observedWritten = set(LENA, "range", "de-1", Written)
        val unobservedWritten = set(LENA, "conj", "de-3", Written)
        val observedInFlight = set(LENA, "wordchoice", "de-2", InFlight)
        val observedFailed = set(LENA, "accents", "de-2", Failed, exact = 0.88)
        val pruned = PendingGrades.prune(mapOf(observedWritten, unobservedWritten, observedInFlight, observedFailed), results)
        assertEquals(mapOf(unobservedWritten, observedInFlight, observedFailed), pruned)
    }

    @Test
    fun prune_dropsEntriesOfDeletedLeavesAndRemovedStudents_inAnyPhase() {
        val kept = set(LENA, "conj", "de-3", InFlight)
        val entries = mapOf(set(LENA, "vocab", "de-1"), set(LENA, "gone", "de-1", Failed), set("removed", "conj", "de-1", Written), kept)
        assertEquals(mapOf(kept), PendingGrades.prune(entries, results))
    }

    @Test
    fun complete_okAndUnobserved_becomesWritten_andClearsTheStudentsFailures() {
        val write = set(LENA, "conj", "de-3").copy(writeId = 7)
        val otherFailure = set(ANNA, "conj", "de-1", Failed)
        val entries = mapOf(set(LENA, "structure", "de-1", Failed), otherFailure, write)
        val completion = PendingGrades.complete(entries, write, ok = true, latest = results)
        assertTrue(completion.isCurrent)
        assertEquals(mapOf(otherFailure, write.copy(phase = Written)), completion.entries)
    }

    @Test
    fun complete_okAndAlreadyShown_isRemoved() {
        val write = set(LENA, "range", "de-1").copy(writeId = 3)
        val completion = PendingGrades.complete(mapOf(set(LENA, "conj", "de-3", Failed), write), write, ok = true, latest = results)
        assertTrue(completion.isCurrent)
        assertEquals(persistentMapOf(), completion.entries)
    }

    @Test
    fun complete_okWithoutLoadedResults_becomesWritten() {
        val write = set(LENA, "range", "de-1")
        assertEquals(mapOf(write.copy(phase = Written)), PendingGrades.complete(mapOf(write), write, ok = true, latest = null).entries)
    }

    @Test
    fun complete_failure_becomesFailed_andKeepsOtherFailures() {
        val write = set(LENA, "conj", "de-3")
        val earlier = set(LENA, "structure", "de-1", Failed)
        val completion = PendingGrades.complete(mapOf(earlier, write), write, ok = false, latest = results)
        assertTrue(completion.isCurrent)
        assertEquals(mapOf(earlier, write.copy(phase = Failed)), completion.entries)
    }

    @Test
    fun complete_supersededOrMissingEntry_changesNothing() {
        val older = set(LENA, "conj", "de-3").copy(writeId = 1)
        val newer = clear(LENA, "conj").copy(writeId = 2)
        val entries = mapOf(set(LENA, "structure", "de-1", Failed), newer)
        listOf(true, false).forEach { ok ->
            val completion = PendingGrades.complete(entries, older, ok = ok, latest = results)
            assertFalse(completion.isCurrent)
            assertEquals(entries, completion.entries)
        }
        assertFalse(PendingGrades.complete(persistentMapOf(), older, ok = true, latest = results).isCurrent)
    }

    @Test
    fun results_withoutTheStudentsGrades_doNotObserveTheirSets() {
        val noGrades = GradingTestFixtures.results(grades = persistentListOf())
        assertFalse(PendingGrades.isObserved(set(LENA, "range", "de-1"), noGrades))
        assertTrue(PendingGrades.isObserved(clear(LENA, "range"), noGrades))
    }
}
