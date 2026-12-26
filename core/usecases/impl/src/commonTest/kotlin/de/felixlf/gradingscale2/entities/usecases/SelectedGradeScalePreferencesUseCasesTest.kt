package de.felixlf.gradingscale2.entities.usecases

import arrow.core.Some
import de.felixlf.gradingscale2.entities.repositories.FakeGradeScaleRepository
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SelectedGradeScalePreferencesUseCasesTest {

    private val repository = FakePreferencesRepository()
    private val scales = FakeGradeScaleRepository()

    @Test
    fun getLastSelectedGradeScaleIdUseCase_retrievesFirstFromRepository() = runTest {
        val useCase = GetLastSelectedGradeScaleIdUseCaseImpl(repository, scales)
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
        val useCase = GetLastSelectedGradeScaleIdUseCaseImpl(repository, scales)
        repository.flow.value = ""
        assertNull(useCase())

        repository.flow.value = "   "
        assertNull(useCase())
    }

    private suspend fun selectedWith(savedId: String?, vararg storedIds: String): String? {
        repository.flow.value = savedId
        scales.damagedIds = storedIds.toSet()
        return GetLastSelectedGradeScaleIdUseCaseImpl(repository, scales)()
    }

    @Test
    fun anOldBuiltInId_becomesTheIdTheMigrationGave() = runTest {
        assertEquals("builtin-3", selectedWith("3", "builtin-2", "builtin-3"))
        assertEquals("builtin-0", selectedWith("0", "builtin-0"))
        assertEquals("builtin-9", selectedWith("9", "builtin-9"))
        assertNull(repository.savedId, "reading must not write")
    }

    @Test
    fun anOldIdThatIsStillStored_isTheTeachersOwnScale() = runTest {
        assertEquals("3", selectedWith("3", "builtin-2", "3"))
        assertEquals("3", selectedWith("3", "builtin-3", "3"))
    }

    @Test
    fun aDeletedScale_keepsItsOldId() = runTest {
        assertEquals("3", selectedWith("3", "builtin-2", "33"))
        assertEquals("3", selectedWith("3"))
    }

    @Test
    fun onlySingleDigitsAreOldBuiltInIds() = runTest {
        val uuid = "6f1c2d3e-0000-4000-8000-000000000003"
        assertEquals("10", selectedWith("10", "builtin-10"))
        assertEquals("a", selectedWith("a", "builtin-a"))
        assertEquals("builtin-3", selectedWith("builtin-3", "builtin-builtin-3"))
        assertEquals(uuid, selectedWith(uuid, "builtin-$uuid"))
        assertNull(selectedWith(null, "builtin-3"))
        assertNull(selectedWith(" ", "builtin- "))
    }

    @Test
    fun unreadableIds_keepTheSavedOne() = runTest {
        scales.storedIdsReadFails = true
        assertEquals("3", selectedWith("3", "builtin-3"))
    }
}
