package de.felixlf.gradingscale2.entities.usecases

import app.cash.turbine.test
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.repositories.FakeGradeScaleRepository
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class InsertGradeScaleUseCaseTest {

    private lateinit var fakeRepository: FakeGradeScaleRepository
    private lateinit var useCase: InsertGradeScaleUseCaseImpl

    @BeforeTest
    fun setup() {
        fakeRepository = FakeGradeScaleRepository()
        useCase = InsertGradeScaleUseCaseImpl(fakeRepository)
    }

    @Test
    fun `test insert grade scale into empty repository`() = runTest {
        // Given
        val gradeScaleName = "New Scale"
        val defaultGradeName = "C"

        // When
        val result = useCase(gradeScaleName, defaultGradeName)

        // Then
        assertTrue(result.isSome())
        result.fold(
            ifEmpty = { /* Already checked with assertTrue above */ },
            ifSome = { id: String -> assertTrue(id.isNotBlank()) },
        )

        // Verify repository state
        fakeRepository.gradeScales.test {
            val scales = awaitItem()
            assertEquals(1, scales.size)

            val newScale = scales.first()
            assertEquals("New Scale", newScale.gradeScaleName)
            assertEquals(1, newScale.grades.size)
            assertEquals("C", newScale.grades[0].namedGrade)
            assertEquals(0.5, newScale.grades[0].percentage)

            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `test insert grade scale with existing scales in repository`() = runTest {
        // Given
        val existingScale = GradeScale(
            id = "5",
            gradeScaleName = "Existing Scale",
            totalPoints = 10.0,
            grades = persistentListOf(
                Grade(
                    nameOfScale = "Existing Scale",
                    namedGrade = "A",
                    percentage = 0.9,
                    idOfGradeScale = "5",
                    uuid = "uuid1",
                ),
            ),
        )
        fakeRepository.addGradeScale(existingScale)

        val gradeScaleName = "New Scale"
        val defaultGradeName = "C"

        // When
        val result = useCase(gradeScaleName, defaultGradeName)

        // Then
        assertTrue(result.isSome())
        result.fold(
            ifEmpty = { /* Already checked with assertTrue above */ },
            ifSome = { id: String -> assertNotEquals("5", id) },
        )

        // Verify repository state
        fakeRepository.gradeScales.test {
            val scales = awaitItem()
            assertEquals(2, scales.size)

            val newScale = scales.find { it.gradeScaleName == "New Scale" }
            assertTrue(newScale != null)
            assertEquals(result.getOrNull(), newScale?.id)
            assertEquals(1, newScale?.grades?.size)

            cancelAndConsumeRemainingEvents()
        }
    }

    @Test
    fun `test insert grade scale when repository fails`() = runTest {
        // Given
        fakeRepository.shouldFail = true
        val gradeScaleName = "New Scale"
        val defaultGradeName = "C"

        // When
        val result = useCase(gradeScaleName, defaultGradeName)

        // Then
        assertTrue(result.isNone())

        // Verify repository state is unchanged
        fakeRepository.gradeScales.test {
            val scales = awaitItem()
            assertEquals(0, scales.size)
            cancelAndConsumeRemainingEvents()
        }
    }

    /** Rubrics point to a scale by id without a foreign key, so a reused id would silently give them another scale. */
    @Test
    fun insert_afterDelete_getsNewId() = runTest {
        val keptId = useCase("Kept", "C").getOrNull()
        val deletedId = assertNotNull(useCase("Deleted", "C").getOrNull())
        assertTrue(fakeRepository.deleteGradeScale(deletedId).isSome())

        val newId = useCase("New", "C").getOrNull()

        assertNotEquals(deletedId, newId)
        val scales = fakeRepository.gradeScales.first()
        assertEquals(listOf(keptId, newId), scales.map { it.id })
        assertEquals(listOf(newId), scales.last().grades.map { it.idOfGradeScale })
    }
}
