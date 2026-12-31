package de.felixlf.gradingscale2.entities.daos

import arrow.core.Option
import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import de.felixlf.gradingscale2.entities.settings.ChosenGradePercentage
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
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

    /**
     * The version of the sharing rules accepted on this device; null when none was. It says something about the device, so
     * neither a sign-out nor the deletion of an account forgets it.
     */
    fun getAcceptedSharingRules(): Flow<Int?>
    suspend fun setAcceptedSharingRules(version: Int): Option<Unit>

    /** Belongs to the device: neither a sign-out nor the deletion of an account resets it. */
    fun getCalculationSettings(): Flow<CalculationSettings>
    suspend fun setChosenGradePercentage(option: ChosenGradePercentage): Option<Unit>
    suspend fun setShownDecimals(option: ShownDecimals): Option<Unit>
}
