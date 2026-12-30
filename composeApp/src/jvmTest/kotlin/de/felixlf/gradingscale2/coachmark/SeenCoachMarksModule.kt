package de.felixlf.gradingscale2.coachmark

import arrow.core.Some
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.entities.usecases.GetSeenCoachMarksUseCase
import de.felixlf.gradingscale2.entities.usecases.SetCoachMarksSeenUseCase
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import org.koin.core.module.Module
import org.koin.dsl.module

/** What the device remembers of the marks, on top of any world: in `NavTestApp` all of them count as seen. */
internal fun seenCoachMarksModule(seen: MutableStateFlow<Set<CoachMarkScreen>>): Module = module {
    single { GetSeenCoachMarksUseCase { seen.map { it.toImmutableSet() } } }
    single { SetCoachMarksSeenUseCase { screen -> Some(Unit).also { seen.value += screen } } }
}
