package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Option
import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import de.felixlf.gradingscale2.entities.settings.ChosenGradePercentage
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import kotlinx.coroutines.flow.Flow

internal interface PreferencesRepository {
    /**
     * Get the last selected grade scale ID.
     */
    fun getLastSelectedGradeScaleId(): Flow<String?>

    /**
     * Set the last selected grade scale ID.
     * @param gradeScaleId The ID of the grade scale to set as last selected, null to forget it.
     * @return An [Option] containing Unit if the operation was successful, or None if it failed.
     */
    suspend fun setLastSelectedGradeScaleId(gradeScaleId: String?): Option<Unit>

    /** The grading screen's auto-advance checkbox; true when never set. */
    fun getGradingAutoAdvance(): Flow<Boolean>

    /** None when the preference could not be written; the old value then stays. */
    suspend fun setGradingAutoAdvance(enabled: Boolean): Option<Unit>

    /** The desktop grading grid's "Swap axes"; false when never set. */
    fun getGradingAxesSwapped(): Flow<Boolean>

    /** None when the preference could not be written; the old value then stays. */
    suspend fun setGradingAxesSwapped(swapped: Boolean): Option<Unit>

    /** The version of the sharing rules accepted on this device; null when none was. */
    fun getAcceptedSharingRules(): Flow<Int?>

    /** None when the preference could not be written; the old value then stays. */
    suspend fun setAcceptedSharingRules(version: Int): Option<Unit>

    /** Emits only when one of these settings changes, not at every write of another preference. */
    fun getCalculationSettings(): Flow<CalculationSettings>

    /** None when the preference could not be written; the old value then stays. */
    suspend fun setChosenGradePercentage(option: ChosenGradePercentage): Option<Unit>

    /** None when the preference could not be written; the old value then stays. */
    suspend fun setShownDecimals(option: ShownDecimals): Option<Unit>
}
