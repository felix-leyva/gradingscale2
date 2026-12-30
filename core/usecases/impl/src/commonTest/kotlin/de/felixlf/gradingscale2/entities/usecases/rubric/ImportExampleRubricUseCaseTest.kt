package de.felixlf.gradingscale2.entities.usecases.rubric

import arrow.core.Either
import de.felixlf.gradingscale2.entities.repositories.FakeGradeScaleRepository
import de.felixlf.gradingscale2.entities.repositories.FakeRubricStateHolder
import de.felixlf.gradingscale2.entities.usecases.ExampleRubricFixtures
import de.felixlf.gradingscale2.entities.util.MockGradeScalesGenerator
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ImportExampleRubricUseCaseTest {
    private val rubricState = FakeRubricStateHolder()
    private val scales = FakeGradeScaleRepository().apply {
        MockGradeScalesGenerator(size = 2).gradeScales.forEach(::addGradeScale)
    }
    private var lastId = 0
    private val example = ExampleRubricFixtures.example

    private val storedRubrics get() = rubricState.snapshot.value.rubrics

    private fun TestScope.useCase(): ImportExampleRubricUseCase = ImportExampleRubricUseCaseImpl(
        gradeScaleRepository = scales,
        rubricRepository = ExampleRubricFixtures.rubricRepository(rubricState, backgroundScope),
        idGenerator = { "uuid-${++lastId}" },
    )

    @Test
    fun `the copy is stored on the scale of the preview`() = runTest {
        val result = useCase()(example, "1")

        assertEquals(Either.Right("example-uuid-1"), result)
        assertEquals(listOf(example.toRubric("example-uuid-1", "1").getOrNull()), storedRubrics.toList())
    }

    @Test
    fun `importing twice gives two copies`() = runTest {
        val import = useCase()

        val ids = listOf(import(example, "0"), import(example, "0")).map { it.getOrNull() }

        assertEquals(listOf<String?>("example-uuid-1", "example-uuid-2"), ids)
        assertEquals(ids, storedRubrics.map { it.id })
    }

    @Test
    fun `a scale that is gone writes nothing`() = runTest {
        assertEquals(Either.Left(ImportExampleError.ScaleMissing), useCase()(example, "gone"))
        assertTrue(storedRubrics.isEmpty())
    }

    @Test
    fun `scales that cannot be read are not called missing`() = runTest {
        scales.storedIdsReadFails = true

        assertEquals(Either.Left(ImportExampleError.NotSaved), useCase()(example, "1"))
        assertTrue(storedRubrics.isEmpty())
    }

    @Test
    fun `a refused write is told`() = runTest {
        rubricState.shouldFail = true

        assertEquals(Either.Left(ImportExampleError.NotSaved), useCase()(example, "1"))
    }

    @Test
    fun `an example without a valid rubric is not stored`() = runTest {
        assertEquals(Either.Left(ImportExampleError.NotSaved), useCase()(example.copy(criteria = persistentListOf()), "1"))
        assertTrue(storedRubrics.isEmpty())
    }
}
