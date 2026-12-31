package de.felixlf.gradingscale2.entities.repositories

import app.cash.turbine.test
import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.daos.PreferencesDao
import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import de.felixlf.gradingscale2.entities.settings.ChosenGradePercentage
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PreferencesRepositoryImplTest {

    private class FakePreferencesDao : PreferencesDao {
        val lastSelectedIdFlow = MutableStateFlow<String?>(null)
        var shouldFail = false
        var lastSavedId: String? = null

        override fun getLastSelectedGradeScaleId(): Flow<String?> = lastSelectedIdFlow

        override suspend fun setLastSelectedGradeScaleId(gradeScaleId: String?): Option<Unit> {
            lastSavedId = gradeScaleId
            return if (shouldFail) {
                None
            } else {
                lastSelectedIdFlow.value = gradeScaleId
                Some(Unit)
            }
        }

        val autoAdvanceFlow = MutableStateFlow(true)
        var lastSavedAutoAdvance: Boolean? = null

        override fun getGradingAutoAdvance(): Flow<Boolean> = autoAdvanceFlow

        override suspend fun setGradingAutoAdvance(enabled: Boolean): Option<Unit> {
            lastSavedAutoAdvance = enabled
            return if (shouldFail) None else Some(Unit).also { autoAdvanceFlow.value = enabled }
        }

        val axesSwappedFlow = MutableStateFlow(false)
        var lastSavedAxesSwapped: Boolean? = null

        override fun getGradingAxesSwapped(): Flow<Boolean> = axesSwappedFlow

        override suspend fun setGradingAxesSwapped(swapped: Boolean): Option<Unit> {
            lastSavedAxesSwapped = swapped
            return if (shouldFail) None else Some(Unit).also { axesSwappedFlow.value = swapped }
        }

        val sharingRulesFlow = MutableStateFlow<Int?>(null)

        override fun getAcceptedSharingRules(): Flow<Int?> = sharingRulesFlow

        override suspend fun setAcceptedSharingRules(version: Int): Option<Unit> =
            if (shouldFail) None else Some(Unit).also { sharingRulesFlow.value = version }

        /** Not a state flow: like the stored file it emits after every write, also of another preference. */
        val settingsFlow = MutableSharedFlow<CalculationSettings>(replay = 1).apply { tryEmit(CalculationSettings()) }

        override fun getCalculationSettings(): Flow<CalculationSettings> = settingsFlow

        override suspend fun setChosenGradePercentage(option: ChosenGradePercentage): Option<Unit> =
            if (shouldFail) None else Some(Unit).also { settingsFlow.emit(settingsFlow.first().copy(chosenGrade = option)) }

        override suspend fun setShownDecimals(option: ShownDecimals): Option<Unit> =
            if (shouldFail) None else Some(Unit).also { settingsFlow.emit(settingsFlow.first().copy(decimals = option)) }
    }

    private val dao = FakePreferencesDao()
    private val repository = PreferencesRepositoryImpl(dao)

    @Test
    fun getLastSelectedGradeScaleId_delegatesToDao() = runTest {
        dao.lastSelectedIdFlow.value = "scale-123"

        val result = repository.getLastSelectedGradeScaleId().first()
        assertEquals("scale-123", result)
    }

    @Test
    fun setLastSelectedGradeScaleId_success() = runTest {
        val result = repository.setLastSelectedGradeScaleId("scale-456")

        assertEquals(Some(Unit), result)
        assertEquals("scale-456", dao.lastSavedId)
        assertEquals("scale-456", repository.getLastSelectedGradeScaleId().first())
    }

    @Test
    fun setLastSelectedGradeScaleId_failure() = runTest {
        dao.shouldFail = true
        val result = repository.setLastSelectedGradeScaleId("scale-789")

        assertTrue(result.isNone())
        assertEquals("scale-789", dao.lastSavedId)
    }

    @Test
    fun gradingAutoAdvance_delegatesBothMethodsToDao() = runTest {
        dao.autoAdvanceFlow.value = false
        assertEquals(false, repository.getGradingAutoAdvance().first())

        assertEquals(Some(Unit), repository.setGradingAutoAdvance(true))
        assertEquals(true, dao.lastSavedAutoAdvance)
        assertEquals(true, repository.getGradingAutoAdvance().first())
    }

    @Test
    fun gradingAutoAdvance_failure_isReturnedUnchanged() = runTest {
        dao.shouldFail = true
        assertTrue(repository.setGradingAutoAdvance(false).isNone())
        assertEquals(false, dao.lastSavedAutoAdvance)
        assertEquals(true, repository.getGradingAutoAdvance().first())
    }

    @Test
    fun gradingAxesSwapped_delegatesBothMethodsToDao() = runTest {
        dao.axesSwappedFlow.value = true
        assertEquals(true, repository.getGradingAxesSwapped().first())

        assertEquals(Some(Unit), repository.setGradingAxesSwapped(false))
        assertEquals(false, dao.lastSavedAxesSwapped)
        assertEquals(false, repository.getGradingAxesSwapped().first())
        assertEquals(true, dao.autoAdvanceFlow.value)
    }

    @Test
    fun gradingAxesSwapped_failure_isReturnedUnchanged() = runTest {
        dao.shouldFail = true
        assertTrue(repository.setGradingAxesSwapped(true).isNone())
        assertEquals(true, dao.lastSavedAxesSwapped)
        assertEquals(false, repository.getGradingAxesSwapped().first())
    }

    @Test
    fun acceptedSharingRules_delegatesBothMethodsToDao() = runTest {
        assertEquals(null, repository.getAcceptedSharingRules().first())

        assertEquals(Some(Unit), repository.setAcceptedSharingRules(3))

        assertEquals(3, repository.getAcceptedSharingRules().first())
        assertEquals(3, dao.sharingRulesFlow.value)
    }

    @Test
    fun acceptedSharingRules_failure_isReturnedUnchanged() = runTest {
        dao.shouldFail = true
        assertTrue(repository.setAcceptedSharingRules(1).isNone())
        assertEquals(null, repository.getAcceptedSharingRules().first())
    }

    @Test
    fun calculationSettings_emitAChangeAndNotEveryWrite() = runTest {
        repository.getCalculationSettings().test {
            assertEquals(CalculationSettings(), awaitItem())

            dao.settingsFlow.emit(CalculationSettings())
            assertEquals(Some(Unit), repository.setChosenGradePercentage(ChosenGradePercentage.Middle))

            assertEquals(CalculationSettings(ChosenGradePercentage.Middle), awaitItem())
            dao.settingsFlow.emit(CalculationSettings(ChosenGradePercentage.Middle))
            expectNoEvents()
        }
    }

    @Test
    fun shownDecimals_delegateToDao_andKeepTheOtherSetting() = runTest {
        repository.setChosenGradePercentage(ChosenGradePercentage.Middle)

        assertEquals(Some(Unit), repository.setShownDecimals(ShownDecimals.One))

        assertEquals(
            CalculationSettings(ChosenGradePercentage.Middle, ShownDecimals.One),
            repository.getCalculationSettings().first(),
        )
    }

    @Test
    fun shownDecimals_failure_isReturnedUnchanged() = runTest {
        dao.shouldFail = true
        assertTrue(repository.setShownDecimals(ShownDecimals.Whole).isNone())
        assertEquals(CalculationSettings(), repository.getCalculationSettings().first())
    }

    @Test
    fun chosenGradePercentage_failure_isReturnedUnchanged() = runTest {
        dao.shouldFail = true
        assertTrue(repository.setChosenGradePercentage(ChosenGradePercentage.Highest).isNone())
        assertEquals(CalculationSettings(), repository.getCalculationSettings().first())
    }
}
