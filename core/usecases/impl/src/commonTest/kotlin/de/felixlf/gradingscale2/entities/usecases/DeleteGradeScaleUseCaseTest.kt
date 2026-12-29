package de.felixlf.gradingscale2.entities.usecases

import app.cash.turbine.test
import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.repositories.FakeGradeScaleRepository
import de.felixlf.gradingscale2.entities.repositories.FakeRubricDao
import de.felixlf.gradingscale2.entities.repositories.FakeRubricSnapshot
import de.felixlf.gradingscale2.entities.repositories.FakeRubricStateHolder
import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepository
import de.felixlf.gradingscale2.entities.repositories.RepositoryScopeFactory
import de.felixlf.gradingscale2.entities.repositories.RubricRepository
import de.felixlf.gradingscale2.entities.repositories.RubricRepositoryImpl
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DeleteGradeScaleUseCaseTest {

    private lateinit var fakeRepository: FakeGradeScaleRepository
    private val rubricState = FakeRubricStateHolder()

    private suspend fun TestScope.useCase(gradeScaleId: String): Option<Unit> =
        DeleteGradeScaleUseCaseImpl(fakeRepository, rubricRepository())(gradeScaleId)

    private fun TestScope.rubricRepository(): RubricRepository =
        RubricRepositoryImpl(FakeRubricDao(rubricState), RepositoryScopeFactory { backgroundScope })

    @BeforeTest
    fun setup() {
        fakeRepository = FakeGradeScaleRepository()

        // Add test data
        val testGradeScale = GradeScale(
            id = "1",
            gradeScaleName = "Test Scale",
            totalPoints = 10.0,
            grades = persistentListOf(
                Grade(
                    nameOfScale = "Test Scale",
                    namedGrade = "A",
                    percentage = 0.9,
                    idOfGradeScale = "1",
                    uuid = "uuid1",
                ),
            ),
        )
        fakeRepository.addGradeScale(testGradeScale)
    }

    @Test
    fun `test delete existing grade scale`() = runTest {
        // Given existing grade scale with ID "1"

        // When
        val result = useCase("1")

        // Then
        assertTrue(result.isSome())

        // Verify repository state
        fakeRepository.gradeScales.test {
            val scales = awaitItem()
            assertEquals(0, scales.size, "Repository should be empty after deletion")
            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `test delete non-existing grade scale`() = runTest {
        // Given: no grade scale with ID "999"

        // When
        val result = useCase("999")

        // Then
        assertTrue(result.isNone())

        // Verify repository state is unchanged
        fakeRepository.gradeScales.test {
            val scales = awaitItem()
            assertEquals(1, scales.size, "Repository should still contain the original grade scale")
            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `test delete when repository fails`() = runTest {
        // Given
        fakeRepository.shouldFail = true

        // When
        val result = useCase("1")

        // Then
        assertTrue(result.isNone())

        // Verify repository state is unchanged
        fakeRepository.gradeScales.test {
            val scales = awaitItem()
            assertEquals(1, scales.size, "Repository should still contain the original grade scale")
            cancelAndConsumeRemainingEvents()
        }
    }

    private val lowGrade = Grade(nameOfScale = "Test Scale", namedGrade = "B", percentage = 0.0, idOfGradeScale = "1", uuid = "uuid2")
    private val twoGrades = GradeScale(
        id = "two",
        gradeScaleName = "Two grades",
        totalPoints = 10.0,
        grades = persistentListOf(lowGrade, lowGrade.copy(namedGrade = "A", percentage = 0.505, uuid = "uuid1")),
    )
    private val levelsOfTwoGrades = persistentListOf(CustomLevel("uuid1", "A", 0.505), CustomLevel("uuid2", "B", 0.0))

    private fun rubric(id: String, gradeScaleId: String = "two", levelKey: String = "uuid1") = Rubric(
        id = id,
        name = "Rubric $id",
        gradeScaleId = gradeScaleId,
        criteria = persistentListOf(Criterion("c-$id", "Content", 1.0)),
        descriptors = persistentListOf(Descriptor(id, "c-$id", levelKey, "Great")),
    )

    private fun storeRubrics(vararg rubrics: Rubric) {
        rubricState.snapshot.value = FakeRubricSnapshot(rubrics = rubrics.toList().toImmutableList())
    }

    private fun storedRubrics(): List<Rubric> = rubricState.snapshot.value.rubrics

    /** Whether a rubric has grades does not matter here: a duplicate of a locked one can get another scale. */
    @Test
    fun `rubrics with one level per grade keep the levels of the deleted scale`() = runTest {
        fakeRepository.addGradeScale(twoGrades)
        val otherScale = rubric("other", gradeScaleId = "1")
        val custom = rubric("custom", levelKey = "L1").copy(levelMode = LevelMode.Custom(persistentListOf(CustomLevel("L1", "All", 0.0))))
        val draft = rubric("draft").copy(isDraft = true)
        val withoutTexts = rubric("empty").copy(descriptors = persistentListOf())
        storeRubrics(otherScale, custom, draft, withoutTexts)

        assertTrue(useCase("two").isSome())

        assertEquals(
            listOf(
                otherScale,
                custom,
                draft.copy(deletedScaleLevels = levelsOfTwoGrades),
                withoutTexts.copy(deletedScaleLevels = levelsOfTwoGrades),
            ),
            storedRubrics(),
        )
        assertEquals(listOf("1"), fakeRepository.gradeScales.first().map { it.id })
    }

    /** All scales were deleted before, and this one was created again with the same id: the copy is still the only order. */
    @Test
    fun `a rubric of an older scale with the same id keeps its older levels`() = runTest {
        fakeRepository.addGradeScale(twoGrades)
        val older = rubric("older", levelKey = "old").copy(deletedScaleLevels = persistentListOf(CustomLevel("old", "Old", 0.0)))
        storeRubrics(older)

        assertTrue(useCase("two").isSome())

        assertEquals(listOf(older), storedRubrics())
    }

    /** Without the copy the results of the rubric could never come back, whether or not it has grades yet. */
    @Test
    fun `the scale stays when a rubric cannot be written`() = runTest {
        fakeRepository.addGradeScale(twoGrades)
        storeRubrics(rubric("other", gradeScaleId = "1"), rubric("r"))
        rubricState.shouldFail = true

        assertTrue(useCase("two").isNone())

        assertEquals(listOf(rubric("other", gradeScaleId = "1"), rubric("r")), storedRubrics())
        assertEquals(listOf("1", "two"), fakeRepository.gradeScales.first().map { it.id })
    }

    @Test
    fun `the scale stays when only the last rubric cannot be written`() = runTest {
        fakeRepository.addGradeScale(twoGrades)
        storeRubrics(rubric("first"), rubric("last"))
        val repository = object : RubricRepository by rubricRepository() {
            override suspend fun upsertRubric(rubric: Rubric): Option<String> = if (rubric.id == "last") None else Some(rubric.id)
        }

        assertTrue(DeleteGradeScaleUseCaseImpl(fakeRepository, repository)("two").isNone())

        assertEquals(listOf("1", "two"), fakeRepository.gradeScales.first().map { it.id })
    }

    /** The streams of the repositories try again without end. */
    @Test
    fun `the scale stays when the rubrics cannot be read`() = runTest {
        val silentRubrics = object : RubricRepository by rubricRepository() {
            override val rubrics: SharedFlow<ImmutableList<Rubric>> = MutableSharedFlow()
        }

        assertTrue(DeleteGradeScaleUseCaseImpl(fakeRepository, silentRubrics)("1").isNone())

        assertEquals(listOf("1"), fakeRepository.gradeScales.first().map { it.id })
    }

    @Test
    fun `the scale stays when it cannot be read in time`() = runTest {
        val silentScales = object : GradeScaleRepository by fakeRepository {
            override fun getGradeScaleById(id: String): Flow<GradeScale?> = MutableSharedFlow()
        }

        assertTrue(DeleteGradeScaleUseCaseImpl(silentScales, rubricRepository())("1").isNone())

        assertEquals(listOf("1"), fakeRepository.gradeScales.first().map { it.id })
    }

    /** It is answered with null, not with silence: there are no levels to keep, and the teacher must get rid of it. */
    @Test
    fun `a damaged scale is deleted`() = runTest {
        storeRubrics(rubric("r", gradeScaleId = "1"))
        val damagedScale = object : GradeScaleRepository by fakeRepository {
            override fun getGradeScaleById(id: String): Flow<GradeScale?> = flowOf(null)
        }

        assertTrue(DeleteGradeScaleUseCaseImpl(damagedScale, rubricRepository())("1").isSome())

        assertTrue(fakeRepository.gradeScales.first().isEmpty())
        assertEquals(listOf(rubric("r", gradeScaleId = "1")), storedRubrics())
    }

    @Test
    fun `an unknown scale writes nothing`() = runTest {
        val orphan = rubric("orphan", gradeScaleId = "gone")
        storeRubrics(orphan)

        assertTrue(useCase("gone").isNone())

        assertEquals(listOf(orphan), storedRubrics())
    }

    /** The scale still exists, so the copy is not used, and the next save of the editor removes it. */
    @Test
    fun `a failed deletion leaves the copy behind`() = runTest {
        fakeRepository.addGradeScale(twoGrades)
        storeRubrics(rubric("r"))
        fakeRepository.shouldFail = true

        assertTrue(useCase("two").isNone())

        assertEquals(listOf(rubric("r").copy(deletedScaleLevels = levelsOfTwoGrades)), storedRubrics())
    }
}
