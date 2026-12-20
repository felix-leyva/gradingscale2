package de.felixlf.gradingscale2.entities.usecases

import arrow.core.Some
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SelectedGradeScalePreferencesUseCasesTest {

    private val repository = FakePreferencesRepository()

    @Test
    fun getLastSelectedGradeScaleIdUseCase_retrievesFirstFromRepository() = runTest {
        val useCase = GetLastSelectedGradeScaleIdUseCaseImpl(repository)
        repository.flow.value = "my-scale"

        val result = useCase()
        assertEquals("my-scale", result)
    }

    @Test
    fun setLastSelectedGradeScaleIdUseCase_delegatesToRepository() = runTest {
        val useCase = SetLastSelectedGradeScaleIdUseCaseImpl(repository)

        val result = useCase("new-scale")
        assertEquals(Some(Unit), result)
        assertEquals("new-scale", repository.savedId)

        repository.shouldFail = true
        val failedResult = useCase("fail-scale")
        assertTrue(failedResult.isNone())
    }

    @Test
    fun getLastSelectedGradeScaleIdUseCase_treatsBlankStoredIdAsNull() = runTest {
        val useCase = GetLastSelectedGradeScaleIdUseCaseImpl(repository)
        repository.flow.value = ""
        assertNull(useCase())

        repository.flow.value = "   "
        assertNull(useCase())
    }
}
