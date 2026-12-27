package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Option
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
}
