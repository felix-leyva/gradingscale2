package de.felixlf.gradingscale2.entities.usecases

import app.cash.turbine.test
import arrow.core.None
import arrow.core.Some
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.repositories.FakeGradeScaleRepository
import de.felixlf.gradingscale2.entities.util.GradeScaleGenerator
import de.felixlf.gradingscale2.entities.util.MockGradeScalesGenerator
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

@OptIn(ExperimentalCoroutinesApi::class)
class GetAllGradeScalesUseCaseTest {

    private lateinit var fakeRepository: FakeGradeScaleRepository
    private lateinit var mockGenerator: MockGradeScalesGenerator
    private lateinit var useCase: GetAllGradeScalesUseCaseImpl
    private val shipped get() = mockGenerator.gradeScales

    @BeforeTest
    fun setup() {
        fakeRepository = FakeGradeScaleRepository()
        mockGenerator = MockGradeScalesGenerator(size = 3) // Smaller size for tests
        useCase = GetAllGradeScalesUseCaseImpl(
            fakeRepository,
            BuiltInGradeScaleSeederImpl(fakeRepository, mockGenerator, ExampleRubricFixtures.noExample()),
        )
    }

    @Test
    fun `test get all grade scales when repository has data`() = runTest {
        // Given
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
        fakeRepository.builtInScalesCreated = true

        // When/Then
        useCase().test {
            val scales = awaitItem()
            assertEquals(1, scales.size)
            assertEquals("Test Scale", scales.first().gradeScaleName)
            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `test get all grade scales when repository is empty - should initialize with mock data`() = runTest {
        // Given - empty repository

        // When/Then
        useCase().test {
            val scales = awaitItem()

            // Should be populated with mock scales from the generator
            assertEquals(mockGenerator.gradeScales.size, scales.size)

            // Verify mock scales are present
            mockGenerator.gradeScaleNames.forEach { name ->
                assertTrue(scales.any { it.gradeScaleName == name })
            }

            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `test repository state after getting all grade scales`() = runTest {
        // Given - empty repository

        // When
        useCase().test {
            awaitItem() // Consume first emission
            cancelAndConsumeRemainingEvents()
        }

        // Then - verify that the repository has been populated
        fakeRepository.gradeScales.test {
            val scales = awaitItem()
            assertEquals(mockGenerator.gradeScales.size, scales.size)
            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `concurrent collectors on a new install create the scales exactly once`() = runTest {
        var generatorCalls = 0
        val slowGenerator = object : GradeScaleGenerator {
            override suspend fun getGradeScales(): List<GradeScale> {
                generatorCalls++
                delay(20)
                return shipped
            }
        }
        val synchronizedUseCase = GetAllGradeScalesUseCaseImpl(
            fakeRepository,
            BuiltInGradeScaleSeederImpl(fakeRepository, slowGenerator, ExampleRubricFixtures.noExample()),
        )

        val results = listOf(
            async { synchronizedUseCase().first() },
            async { synchronizedUseCase().first() },
            async { synchronizedUseCase().first() },
        ).awaitAll()

        assertEquals(1, generatorCalls)
        assertEquals(listOf(shipped), fakeRepository.createCalls)
        results.forEach { assertEquals(shipped, it) }
    }

    @Test
    fun `scales the teacher deleted do not come back`() = runTest {
        fakeRepository.builtInScalesCreated = true
        val unusedGenerator = object : GradeScaleGenerator {
            override suspend fun getGradeScales() = fail("nothing may be generated")
        }
        val useCase = GetAllGradeScalesUseCaseImpl(
            fakeRepository,
            BuiltInGradeScaleSeederImpl(fakeRepository, unusedGenerator, ExampleRubricFixtures.noExample()),
        )

        assertTrue(useCase().first().isEmpty())

        assertTrue(fakeRepository.createCalls.isEmpty())
        assertEquals(1, fakeRepository.flagReadCount)
    }

    @Test
    fun `a new install with scales of the teacher gets the shipped ones too`() = runTest {
        val own = shipped.first().copy(id = "own")
        fakeRepository.addGradeScale(own)

        assertEquals(listOf(own) + shipped, useCase().first())
    }

    @Test
    fun `a stored id is left out, also of a damaged scale`() = runTest {
        val damagedId = shipped[1].id
        fakeRepository.damagedIds = setOf("other", damagedId)

        assertEquals(shipped.map { it.id } - damagedId, useCase().first().map { it.id })
        assertTrue(fakeRepository.builtInScalesCreated)
    }

    @Test
    fun `a flag that can be read at the third attempt still creates the scales`() = runTest {
        fakeRepository.flagReads += listOf(None, None, Some(false))

        assertEquals(shipped, useCase().first())

        assertEquals(3, fakeRepository.flagReadCount)
        assertEquals(400, currentTime)
    }

    @Test
    fun `a flag that cannot be read writes nothing, still shows the list, and is read again by the next collection`() = runTest {
        fakeRepository.flagReads += List(3) { None }
        val own = shipped.first().copy(id = "own")
        fakeRepository.addGradeScale(own)

        assertEquals(listOf(own), useCase().first())
        assertEquals(3, fakeRepository.flagReadCount)
        assertEquals(400, currentTime)
        assertTrue(fakeRepository.createCalls.isEmpty())

        assertEquals(listOf(own) + shipped, useCase().first())
    }

    @Test
    fun `stored ids that cannot be read write nothing and are tried again`() = runTest {
        fakeRepository.storedIdsReadFails = true

        assertTrue(useCase().first().isEmpty())
        assertTrue(fakeRepository.createCalls.isEmpty())
        assertEquals(3, fakeRepository.flagReadCount)

        fakeRepository.storedIdsReadFails = false
        assertEquals(shipped, useCase().first())
    }

    @Test
    fun `a failed creation is repeated by the next collection, not at once`() = runTest {
        fakeRepository.createFails = true

        assertTrue(useCase().first().isEmpty())
        assertEquals(1, fakeRepository.createCalls.size)

        fakeRepository.createFails = false
        assertEquals(shipped, useCase().first())
        assertEquals(2, fakeRepository.createCalls.size)
    }
}
