package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Option
import de.felixlf.gradingscale2.entities.daos.PreferencesDao
import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import de.felixlf.gradingscale2.entities.settings.ChosenGradePercentage
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged

internal class PreferencesRepositoryImpl(private val preferencesDao: PreferencesDao) : PreferencesRepository {
    /**
     * Get the last selected grade scale ID.
     */
    override fun getLastSelectedGradeScaleId(): Flow<String?> = preferencesDao.getLastSelectedGradeScaleId()

    /**
     * Set the last selected grade scale ID.
     * @param gradeScaleId The ID of the grade scale to set as last selected, null to forget it.
     * @return An [Option] containing Unit if the operation was successful, or None if it failed.
     */
    override suspend fun setLastSelectedGradeScaleId(gradeScaleId: String?): Option<Unit> =
        preferencesDao.setLastSelectedGradeScaleId(gradeScaleId)

    override fun getGradingAutoAdvance(): Flow<Boolean> = preferencesDao.getGradingAutoAdvance()

    override suspend fun setGradingAutoAdvance(enabled: Boolean): Option<Unit> = preferencesDao.setGradingAutoAdvance(enabled)

    override fun getGradingAxesSwapped(): Flow<Boolean> = preferencesDao.getGradingAxesSwapped()

    override suspend fun setGradingAxesSwapped(swapped: Boolean): Option<Unit> = preferencesDao.setGradingAxesSwapped(swapped)

    override fun getAcceptedSharingRules(): Flow<Int?> = preferencesDao.getAcceptedSharingRules()

    override suspend fun setAcceptedSharingRules(version: Int): Option<Unit> = preferencesDao.setAcceptedSharingRules(version)

    override fun getCalculationSettings(): Flow<CalculationSettings> = preferencesDao.getCalculationSettings().distinctUntilChanged()

    override suspend fun setChosenGradePercentage(option: ChosenGradePercentage): Option<Unit> =
        preferencesDao.setChosenGradePercentage(option)

    override suspend fun setShownDecimals(option: ShownDecimals): Option<Unit> = preferencesDao.setShownDecimals(option)
}
