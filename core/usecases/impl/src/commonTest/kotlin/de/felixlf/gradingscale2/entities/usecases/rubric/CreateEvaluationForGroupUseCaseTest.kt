package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.None
import arrow.core.Some
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.repositories.EvaluationRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.FakeEvaluationDao
import de.felixlf.gradingscale2.entities.repositories.FakeRubricSnapshot
import de.felixlf.gradingscale2.entities.repositories.FakeRubricStateHolder
import de.felixlf.gradingscale2.entities.repositories.FakeSchoolClassDao
import de.felixlf.gradingscale2.entities.repositories.FakeTransitionalEvaluationClassDao
import de.felixlf.gradingscale2.entities.repositories.SchoolClassRepositoryImpl
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CreateEvaluationForGroupUseCaseTest {

    private val state = FakeRubricStateHolder()
    private var generatedIds = 0
    private val sut = CreateEvaluationForGroupUseCaseImpl(
        evaluationRepository = EvaluationRepositoryImpl(FakeEvaluationDao(state), FakeTransitionalEvaluationClassDao(state)),
        schoolClassRepository = SchoolClassRepositoryImpl(FakeSchoolClassDao(state)),
        idGenerator = RubricIdGenerator { "gen-${++generatedIds}" },
    )

    private val rubric = Rubric("r1", "Oral", gradeScaleId = "de", criteria = persistentListOf(Criterion("c1", "One", 1.0)))
    private val anna = Student("s1", "Anna")

    /** Distractors first: an archived "9b" and an active "9c" come before the active "9b". */
    private fun seed() {
        state.snapshot.value = FakeRubricSnapshot(
            rubrics = persistentListOf(rubric),
            students = persistentListOf(anna),
            classes = persistentListOf(
                SchoolClass("archived-9b", "9b", archived = true),
                SchoolClass("active-9c", "9c"),
                SchoolClass("active-9b", "9b", studentIds = persistentListOf("s1")),
            ),
        )
    }

    private fun evaluation(id: String) = state.snapshot.value.evaluations.single { it.id == id }

    @Test
    fun create_for_group_reuses_matching_active_class() = runTest {
        seed()
        assertEquals(Some("gen-1"), sut("r1", " Oral exam ", " 9B "))

        assertEquals(listOf("upsertEvaluation"), state.writes)
        assertEquals("active-9b", evaluation("gen-1").classId)
        assertEquals("Oral exam", evaluation("gen-1").name)
        assertEquals(listOf("s1"), evaluation("gen-1").students.map { it.student.id })
        assertEquals(3, state.snapshot.value.classes.size)
    }

    @Test
    fun blank_group_creates_a_new_blank_class() = runTest {
        seed()
        state.seedClass("blank-existing", "")
        assertEquals(Some("gen-1"), sut("r1", "Quiz", "  "))

        assertEquals(listOf("insertWithNewClass"), state.writes)
        assertEquals(SchoolClass("gen-2", ""), state.snapshot.value.classes.last())
        assertEquals("gen-2", evaluation("gen-1").classId)
        assertTrue(evaluation("gen-1").students.isEmpty())
    }

    @Test
    fun no_match_creates_a_class_named_with_the_trimmed_group() = runTest {
        seed()
        assertEquals(Some("gen-1"), sut("r1", "Quiz", " 10a "))
        assertEquals(SchoolClass("gen-2", "10a"), state.snapshot.value.classes.last())
        assertEquals("gen-2", evaluation("gen-1").classId)
    }

    @Test
    fun missing_rubric_or_failing_write_is_None_and_creates_no_class() = runTest {
        seed()
        assertEquals(None, sut("missing", "Quiz", "10a"))
        assertEquals(None, sut("missing", "Quiz", "9b"))
        state.shouldFail = true
        assertEquals(None, sut("r1", "Quiz", "9b"))
        assertEquals(3, state.snapshot.value.classes.size)
        assertTrue(state.snapshot.value.evaluations.isEmpty())
    }
}
