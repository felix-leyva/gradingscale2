package de.felixlf.gradingscale2.sharedprefs

import arrow.core.Option
import de.felixlf.gradingscale2.entities.daos.PreferencesDao
import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import de.felixlf.gradingscale2.entities.settings.ChosenGradePercentage
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class PreferencesDaoImpl(
    private val preferencesStore: PreferenceStore,
) : PreferencesDao {
    override fun getLastSelectedGradeScaleId(): Flow<String?> {
        return preferencesStore.updates.map { it?.lastSelectedGradeScaleId }
    }

    override suspend fun setLastSelectedGradeScaleId(gradeScaleId: String?): Option<Unit> = Option.catch {
        preferencesStore.update { (it ?: AppPreferences.default).copy(lastSelectedGradeScaleId = gradeScaleId) }
    }

    override fun getGradingAutoAdvance(): Flow<Boolean> = preferencesStore.updates.map { it?.gradingAutoAdvance ?: true }

    override suspend fun setGradingAutoAdvance(enabled: Boolean): Option<Unit> = Option.catch {
        preferencesStore.update { (it ?: AppPreferences.default).copy(gradingAutoAdvance = enabled) }
    }

    override fun getGradingAxesSwapped(): Flow<Boolean> = preferencesStore.updates.map { it?.gradingAxesSwapped ?: false }

    override suspend fun setGradingAxesSwapped(swapped: Boolean): Option<Unit> = Option.catch {
        preferencesStore.update { (it ?: AppPreferences.default).copy(gradingAxesSwapped = swapped) }
    }

    override fun getAcceptedSharingRules(): Flow<Int?> = preferencesStore.updates.map { it?.acceptedSharingRules }

    override suspend fun setAcceptedSharingRules(version: Int): Option<Unit> = Option.catch {
        preferencesStore.update { (it ?: AppPreferences.default).copy(acceptedSharingRules = version) }
    }

    override fun getCalculationSettings(): Flow<CalculationSettings> =
        preferencesStore.updates.map { it.toCalculationSettings() }

    override suspend fun setChosenGradePercentage(option: ChosenGradePercentage): Option<Unit> = Option.catch {
        preferencesStore.update { (it ?: AppPreferences.default).copy(chosenGradePercentage = option.name) }
    }

    override suspend fun setShownDecimals(option: ShownDecimals): Option<Unit> = Option.catch {
        preferencesStore.update { (it ?: AppPreferences.default).copy(shownDecimals = option.name) }
    }

    /** Each on its own, so that a name of a newer version in one does not reset the other. */
    private fun AppPreferences?.toCalculationSettings(): CalculationSettings {
        val never = CalculationSettings()
        return CalculationSettings(
            chosenGrade = ChosenGradePercentage.entries.firstOrNull { it.name == this?.chosenGradePercentage } ?: never.chosenGrade,
            decimals = ShownDecimals.entries.firstOrNull { it.name == this?.shownDecimals } ?: never.decimals,
        )
    }
}
