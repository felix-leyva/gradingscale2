package de.felixlf.gradingscale2.entities.usecases

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.repositories.PreferencesRepository
import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import de.felixlf.gradingscale2.entities.settings.ChosenGradePercentage
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** In-memory PreferencesRepository shared by the preference use case tests; [shouldFail] makes every setter return None. */
internal class FakePreferencesRepository : PreferencesRepository {
    val flow = MutableStateFlow<String?>(null)
    val autoAdvance = MutableStateFlow(true)
    val axesSwapped = MutableStateFlow(false)
    val sharingRules = MutableStateFlow<Int?>(null)
    val calculationSettings = MutableStateFlow(CalculationSettings())
    var shouldFail = false
    var savedId: String? = null

    override fun getLastSelectedGradeScaleId(): Flow<String?> = flow

    override suspend fun setLastSelectedGradeScaleId(gradeScaleId: String?): Option<Unit> {
        savedId = gradeScaleId
        return if (shouldFail) {
            None
        } else {
            flow.value = gradeScaleId
            Some(Unit)
        }
    }

    override fun getGradingAutoAdvance(): Flow<Boolean> = autoAdvance

    override suspend fun setGradingAutoAdvance(enabled: Boolean): Option<Unit> = if (shouldFail) {
        None
    } else {
        autoAdvance.value = enabled
        Some(Unit)
    }

    override fun getGradingAxesSwapped(): Flow<Boolean> = axesSwapped

    override suspend fun setGradingAxesSwapped(swapped: Boolean): Option<Unit> = if (shouldFail) {
        None
    } else {
        axesSwapped.value = swapped
        Some(Unit)
    }

    override fun getAcceptedSharingRules(): Flow<Int?> = sharingRules

    override suspend fun setAcceptedSharingRules(version: Int): Option<Unit> = if (shouldFail) {
        None
    } else {
        sharingRules.value = version
        Some(Unit)
    }

    override fun getCalculationSettings(): Flow<CalculationSettings> = calculationSettings

    override suspend fun setChosenGradePercentage(option: ChosenGradePercentage): Option<Unit> = if (shouldFail) {
        None
    } else {
        calculationSettings.value = calculationSettings.value.copy(chosenGrade = option)
        Some(Unit)
    }

    override suspend fun setShownDecimals(option: ShownDecimals): Option<Unit> = if (shouldFail) {
        None
    } else {
        calculationSettings.value = calculationSettings.value.copy(decimals = option)
        Some(Unit)
    }
}
