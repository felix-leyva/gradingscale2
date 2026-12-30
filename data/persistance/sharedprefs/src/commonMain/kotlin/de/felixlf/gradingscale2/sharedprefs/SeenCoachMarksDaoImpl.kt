package de.felixlf.gradingscale2.sharedprefs

import arrow.core.Option
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.entities.daos.SeenCoachMarksDao
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SeenCoachMarksDaoImpl(
    private val preferencesStore: PreferenceStore,
) : SeenCoachMarksDao {
    /** A name this version does not know (written by a newer one) is left out here and kept in the file. */
    override fun getSeenCoachMarks(): Flow<ImmutableSet<CoachMarkScreen>> = preferencesStore.updates.map { preferences ->
        val seenNames = preferences?.seenCoachMarks.orEmpty()
        CoachMarkScreen.entries.filter { it.name in seenNames }.toImmutableSet()
    }

    override suspend fun addSeenCoachMark(screen: CoachMarkScreen): Option<Unit> = Option.catch {
        preferencesStore.update { stored ->
            val preferences = stored ?: AppPreferences.default
            preferences.copy(seenCoachMarks = preferences.seenCoachMarks + screen.name)
        }
    }
}
