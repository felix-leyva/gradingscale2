package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.Option
import arrow.core.getOrElse
import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepository
import de.felixlf.gradingscale2.entities.repositories.PreferencesRepository
import de.felixlf.gradingscale2.entities.usecases.BuiltInGradeScaleSeeder
import kotlinx.coroutines.flow.first

/** What the app needs again after all data on this device was removed, for a deleted account and at a sign-out. */
internal class RemovalClearUp(
    private val builtInScales: BuiltInGradeScaleSeeder,
    private val preferences: PreferencesRepository,
    private val scales: GradeScaleRepository,
) {
    /** False if something is left to do; right to call again. */
    suspend fun run(): Boolean = createBuiltInScales() && forgetRemovedSelection()

    private suspend fun createBuiltInScales(): Boolean = Option.catch { builtInScales.createOnce() }.getOrElse { false }

    /** Only a selection whose scale is gone, so that a repeated clear-up keeps what the teacher selected since. */
    private suspend fun forgetRemovedSelection(): Boolean = Option.catch {
        val selected = preferences.getLastSelectedGradeScaleId().first() ?: return@catch true
        val stored = scales.getStoredGradeScaleIds().getOrElse { return@catch false }
        selected in stored || preferences.setLastSelectedGradeScaleId(null).isSome()
    }.getOrElse { false }
}
