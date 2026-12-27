package de.felixlf.gradingscale2.entities.daos

import arrow.core.Option
import kotlinx.coroutines.flow.Flow

/**
 * Allows the access and modification of user preferences.
 */
interface PreferencesDao {
    /**
     * Get the last selected grade scale ID.
     */
    fun getLastSelectedGradeScaleId(): Flow<String?>

    /** null forgets it. */
    suspend fun setLastSelectedGradeScaleId(gradeScaleId: String?): Option<Unit>

    /** The grading screen's "Go to the next criterion after choosing" checkbox; true when never set (remembered, #22). */
    fun getGradingAutoAdvance(): Flow<Boolean>
    suspend fun setGradingAutoAdvance(enabled: Boolean): Option<Unit>

    /** The desktop grading grid's "Swap axes" (levels as rows); false when never set (remembered, #23). */
    fun getGradingAxesSwapped(): Flow<Boolean>
    suspend fun setGradingAxesSwapped(swapped: Boolean): Option<Unit>
}
