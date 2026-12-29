package de.felixlf.gradingscale2.entities.usecases.rubric

import app.cash.turbine.test
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.repositories.CriterionGradeRepository
import de.felixlf.gradingscale2.entities.repositories.FakeRubricSnapshot
import de.felixlf.gradingscale2.entities.rubric.RosterOrder
import de.felixlf.gradingscale2.entities.rubric.StudentGradingStatus
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.anna
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.evaluation
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.germanScale
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.grade
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.jonas
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.lena
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.mia
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.noScaleRubric
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.oralRubric
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.schoolClass
import de.felixlf.gradingscale2.entities.usecases.classes.ClassesTestHarness.Companion.zoe
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GetEvaluationProgressUseCaseTest {

    private val nineB = schoolClass("class-9b", "9b", lena, mia, anna, jonas)
    private val eightA = schoolClass("class-8a", "8a", zoe, archived = true)

    /** Neither A–Z nor in the order of the expected next student. */
    private val nineBRoster = arrayOf(RosterStudent(lena), RosterStudent(mia), RosterStudent(anna), RosterStudent(jonas))

    /** Of another class and rubric, fully graded and first in every list, so a missing filter or lookup shows. */
    private val distractor = evaluation("e0", eightA.id, RosterStudent(zoe), rubricId = "r0")
    private val distractorRubric = oralRubric.copy(
        id = "r0",
        name = "Distractor",
        criteria = persistentListOf(oralRubric.criteria[0].copy(id = "c0", weight = 1.0)),
    )

    private fun TestScope.seeded(
        evaluations: List<Evaluation>,
        grades: List<CriterionGrade> = emptyList(),
        wrapGrades: (CriterionGradeRepository) -> CriterionGradeRepository = { it },
    ) = ClassesTestHarness(this, wrapGrades = wrapGrades).apply {
        gradeScales.addGradeScale(germanScale.copy(id = "other-scale"))
        state.snapshot.value = FakeRubricSnapshot(
            rubrics = persistentListOf(distractorRubric, oralRubric, noScaleRubric),
            students = persistentListOf(zoe, lena, mia, anna, jonas),
            classes = persistentListOf(eightA, nineB),
            evaluations = (listOf(distractor) + evaluations).toImmutableList(),
            grades = (listOf(grade("e0", zoe, "c0")) + grades).toImmutableList(),
        )
    }

    private fun complete(evaluationId: String, vararg students: Student): List<CriterionGrade> =
        students.flatMap { listOf(grade(evaluationId, it, "c1"), grade(evaluationId, it, "c2")) }

    private suspend fun ClassesTestHarness.progress(selection: EvaluationSelection = EvaluationSelection.All) = getProgress(
        selection,
    ).first()

    private suspend fun ClassesTestHarness.progressOf(evaluationId: String) = progress().single { it.evaluation.id == evaluationId }

    @Test
    fun no_evaluations_emit_an_empty_list() = runTest {
        assertEquals(persistentListOf(), ClassesTestHarness(this).progress())
        assertEquals(persistentListOf(), seeded(emptyList()).progress(EvaluationSelection.OfClass(nineB.id)))
    }

    @Test
    fun nobody_some_and_all_students_are_done() = runTest {
        val harness = seeded(
            evaluations = listOf("nobody", "some", "all").map { evaluation(it, nineB.id, *nineBRoster) },
            grades = complete("some", anna) + grade("some", jonas) + complete("all", anna, jonas, lena, mia),
        )

        val expected = EvaluationProgress(
            evaluation = harness.storedEvaluation("nobody"),
            rubricName = "Oral exam, year 9",
            isClassArchived = false,
            studentCount = 4,
            doneCount = 0,
            hasGrades = false,
            nextStudentId = anna.id,
        )
        assertEquals(
            listOf(
                EvaluationProgress(
                    evaluation = harness.storedEvaluation("e0"),
                    rubricName = "Distractor",
                    isClassArchived = true,
                    studentCount = 1,
                    doneCount = 1,
                    hasGrades = true,
                    nextStudentId = null,
                ),
                expected,
                expected.copy(evaluation = harness.storedEvaluation("some"), doneCount = 1, hasGrades = true, nextStudentId = jonas.id),
                expected.copy(evaluation = harness.storedEvaluation("all"), doneCount = 4, hasGrades = true, nextStudentId = null),
            ),
            harness.progress(),
        )
    }

    @Test
    fun evaluation_without_students_has_nobody_next() = runTest {
        val progress = seeded(listOf(evaluation("e1", nineB.id))).progressOf("e1")

        assertEquals(0, progress.studentCount)
        assertEquals(0, progress.doneCount)
        assertEquals(false, progress.hasGrades)
        assertEquals(null, progress.nextStudentId)
    }

    /** Anna and Mia left: Mia without a grade is not listed, Anna with one comes after every member. */
    @Test
    fun students_who_left_count_only_with_grades_and_come_last() = runTest {
        val roster =
            arrayOf(RosterStudent(mia, leftClass = true), RosterStudent(anna, leftClass = true), RosterStudent(lena), RosterStudent(jonas))
        val harness = seeded(
            evaluations = listOf(evaluation("members-open", nineB.id, *roster), evaluation("members-done", nineB.id, *roster)),
            grades = listOf(grade("members-open", anna), grade("members-done", anna)) + complete("members-done", lena, jonas),
        )

        val membersOpen = harness.progressOf("members-open")
        assertEquals(3, membersOpen.studentCount)
        assertEquals(0, membersOpen.doneCount)
        assertEquals(jonas.id, membersOpen.nextStudentId)

        val membersDone = harness.progressOf("members-done")
        assertEquals(3, membersDone.studentCount)
        assertEquals(2, membersDone.doneCount)
        assertEquals(anna.id, membersDone.nextStudentId)
    }

    @Test
    fun grades_of_a_criterion_that_is_gone_do_not_count() = runTest {
        val harness = seeded(
            evaluations = listOf(evaluation("only-gone", nineB.id, *nineBRoster), evaluation("also-gone", nineB.id, *nineBRoster)),
            grades = listOf(grade("only-gone", anna, "gone"), grade("also-gone", anna, "gone")) + complete("also-gone", anna),
        )

        val onlyGone = harness.progressOf("only-gone")
        assertEquals(0 to false, onlyGone.doneCount to onlyGone.hasGrades)
        assertEquals(anna.id, onlyGone.nextStudentId)

        val alsoGone = harness.progressOf("also-gone")
        assertEquals(1 to true, alsoGone.doneCount to alsoGone.hasGrades)
        assertEquals(jonas.id, alsoGone.nextStudentId)
    }

    @Test
    fun progress_is_unknown_without_the_rubric_or_its_scale() = runTest {
        val roster = nineBRoster + RosterStudent(zoe, leftClass = true)
        val harness = seeded(
            evaluations = listOf(
                evaluation("no-rubric", nineB.id, *roster, rubricId = "deleted-rubric"),
                evaluation("no-scale", nineB.id, *roster, rubricId = noScaleRubric.id),
            ),
            grades = listOf(grade("no-scale", anna, "c3")),
        )

        val noRubric = harness.progressOf("no-rubric")
        val unknown = EvaluationProgress(
            evaluation = harness.storedEvaluation("no-rubric"),
            rubricName = null,
            isClassArchived = false,
            studentCount = 5,
            doneCount = null,
            hasGrades = false,
            nextStudentId = anna.id,
        )
        assertEquals(unknown, noRubric)
        assertEquals(
            unknown.copy(evaluation = harness.storedEvaluation("no-scale"), rubricName = "Essay", hasGrades = true),
            harness.progressOf("no-scale"),
        )
    }

    @Test
    fun progress_becomes_known_when_the_scale_is_stored() = runTest {
        val harness = seeded(
            evaluations = listOf(evaluation("e1", nineB.id, *nineBRoster, rubricId = noScaleRubric.id)),
            grades = listOf(grade("e1", anna, "c3")),
        )

        harness.getProgress(EvaluationSelection.OfClass(nineB.id)).test {
            assertEquals(null, awaitItem().single().doneCount)
            harness.gradeScales.addGradeScale(germanScale.copy(id = noScaleRubric.gradeScaleId))
            assertEquals(1, awaitItem().single().doneCount)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun each_selection_keeps_only_its_evaluations_in_storage_order() = runTest {
        val harness = seeded(
            listOf(
                evaluation("e9", nineB.id, rubricId = noScaleRubric.id),
                evaluation("e2", eightA.id),
                evaluation("e1", nineB.id),
            ),
        )
        suspend fun ids(selection: EvaluationSelection) = harness.progress(selection).map { it.evaluation.id }

        assertEquals(listOf("e0", "e9", "e2", "e1"), ids(EvaluationSelection.All))
        assertEquals(listOf("e9", "e1"), ids(EvaluationSelection.OfClass(nineB.id)))
        assertEquals(emptyList(), ids(EvaluationSelection.OfClass("missing")))
    }

    @Test
    fun one_query_reads_the_grades_of_the_selected_evaluations_only() = runTest {
        val requestedIds = mutableListOf<Collection<String>>()
        val harness = seeded(
            evaluations = listOf(evaluation("e1", nineB.id, *nineBRoster), evaluation("e2", nineB.id, *nineBRoster)),
            wrapGrades = { repository ->
                object : CriterionGradeRepository by repository {
                    override fun getGradesForEvaluations(evaluationIds: Collection<String>): Flow<ImmutableList<CriterionGrade>> {
                        requestedIds += evaluationIds
                        return repository.getGradesForEvaluations(evaluationIds)
                    }
                }
            },
        )

        harness.progress(EvaluationSelection.OfClass(nineB.id))

        assertEquals(listOf<Collection<String>>(listOf("e1", "e2")), requestedIds)
    }

    @Test
    fun one_written_grade_gives_one_new_value() = runTest {
        val harness = seeded(
            evaluations = listOf(evaluation("e1", nineB.id, *nineBRoster), evaluation("e2", nineB.id, *nineBRoster)),
            grades = listOf(grade("e2", anna, "c1")),
        )

        harness.getProgress(EvaluationSelection.OfClass(nineB.id)).test {
            val (first, second) = awaitItem()
            assertEquals(0 to anna.id, second.doneCount to second.nextStudentId)

            assertTrue(harness.gradeRepository.upsertCriterionGrade(grade("e2", anna, "c2")).isSome())
            assertEquals(listOf(first, second.copy(doneCount = 1, nextStudentId = jonas.id)), awaitItem())
            testScheduler.runCurrent()
            expectNoEvents()

            assertTrue(harness.gradeRepository.upsertCriterionGrade(grade("e2", anna, "c2").copy(exactPercent = 0.5)).isSome())
            assertTrue(harness.gradeRepository.upsertCriterionGrade(grade("e0", zoe, "c0").copy(exactPercent = 0.5)).isSome())
            testScheduler.runCurrent()
            expectNoEvents()
        }
    }

    @Test
    fun archiving_the_class_is_followed_and_a_missing_class_is_not_archived() = runTest {
        val harness = seeded(listOf(evaluation("e1", nineB.id), evaluation("e2", "missing-class")))

        harness.getProgress(EvaluationSelection.All).test {
            assertEquals(listOf(true, false, false), awaitItem().map { it.isClassArchived })
            assertTrue(harness.setArchived(nineB.id, true).isSome())
            assertEquals(listOf(true, true, false), awaitItem().map { it.isClassArchived })
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** The evaluation page and the lists must agree on who is done and who is next. */
    @Test
    fun agrees_with_the_results_of_each_single_evaluation() = runTest {
        val roster = nineBRoster + RosterStudent(zoe, leftClass = true)
        val harness = seeded(
            evaluations = listOf(
                evaluation("nobody", nineB.id, *roster),
                evaluation("some", nineB.id, *roster),
                evaluation("all", nineB.id, *roster),
                evaluation("empty", nineB.id),
                evaluation("no-rubric", nineB.id, *roster, rubricId = "deleted-rubric"),
                evaluation("no-scale", nineB.id, *roster, rubricId = noScaleRubric.id),
            ),
            grades = complete("some", anna, lena) + grade("some", jonas, "c2") + grade("some", mia, "gone") +
                complete("all", anna, jonas, lena, mia, zoe) + grade("no-scale", anna, "c3"),
        )

        val progress = harness.progress()

        assertEquals(listOf(1, 0, 2, 5, 0, null, null), progress.map { it.doneCount })
        progress.forEach { actual ->
            val evaluationId = actual.evaluation.id
            val results = harness.getResults(evaluationId).first()
            val listedIds = RosterOrder.of(actual.evaluation.students, results?.gradedStudentIds).map { it.student.id }
            val doneIds = listedIds.filter { id ->
                results?.resultForStudent(id)?.let { StudentGradingStatus.of(it.result) } is StudentGradingStatus.Complete
            }
            assertEquals(listedIds.size, actual.studentCount, evaluationId)
            assertEquals(doneIds.size.takeIf { results != null }, actual.doneCount, evaluationId)
            assertEquals((listedIds - doneIds.toSet()).firstOrNull(), actual.nextStudentId, evaluationId)
            if (results != null) assertEquals(results.gradedStudentIds.isNotEmpty(), actual.hasGrades, evaluationId)
        }
    }

    @Test
    fun calculates_on_the_io_dispatcher_and_not_where_it_is_collected() = runTest {
        val ioDispatcher = BlockTrackingDispatcher(StandardTestDispatcher(testScheduler))
        val readsOnIo = mutableListOf<Boolean>()
        val harness = seeded(
            evaluations = listOf(evaluation("e1", nineB.id, *nineBRoster)),
            grades = complete("e1", anna),
            wrapGrades = { repository ->
                object : CriterionGradeRepository by repository {
                    override fun getGradesForEvaluations(evaluationIds: Collection<String>) =
                        repository.getGradesForEvaluations(evaluationIds).map { grades ->
                            grades.onEachRead { readsOnIo += ioDispatcher.isRunning }
                        }
                }
            },
        )
        val dispatchers = object : DispatcherProvider {
            override val main: CoroutineDispatcher = StandardTestDispatcher(testScheduler)
            override val immediate: CoroutineDispatcher = main
            override val io: CoroutineDispatcher = ioDispatcher
        }

        val progress = harness.progressUseCase(dispatchers)(EvaluationSelection.OfClass(nineB.id)).first()

        assertEquals(1, progress.single().doneCount)
        assertTrue(readsOnIo.isNotEmpty())
        assertTrue(readsOnIo.all { it })
    }

    private fun <T> ImmutableList<T>.onEachRead(onRead: () -> Unit): ImmutableList<T> {
        val source = this
        return object : ImmutableList<T> by source {
            override fun iterator(): Iterator<T> {
                onRead()
                return source.iterator()
            }
        }
    }

    @Test
    fun a_student_with_a_damaged_grade_is_not_done_and_is_next() = runTest {
        val damaged = grade("e1", lena, "c2").copy(exactPercent = 1.5)
        val harness = seeded(
            evaluations = listOf(evaluation("e1", nineB.id, *nineBRoster)),
            grades = complete("e1", anna, jonas, mia) + grade("e1", lena, "c1") + damaged,
        )

        val progress = harness.progressOf("e1")

        assertEquals(3, progress.doneCount)
        assertEquals(true, progress.hasGrades)
        assertEquals(lena.id, progress.nextStudentId)
    }

    @Test
    fun grades_without_their_level_start_an_evaluation_but_finish_nobody() = runTest {
        val gone = listOf("c1", "c2").map { CriterionGrade("e1", lena.id, it, levelKey = "gone") }
        val harness = seeded(listOf(evaluation("e1", nineB.id, *nineBRoster)), grades = gone)

        val progress = harness.progress().first { it.evaluation.id == "e1" }

        assertEquals(0, progress.doneCount)
        assertTrue(progress.hasGrades)
        assertEquals(anna.id, progress.nextStudentId)
    }
}
