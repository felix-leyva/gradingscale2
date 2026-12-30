package de.felixlf.gradingscale2.entities.usecases.sharing

import de.felixlf.gradingscale2.entities.sharing.HiddenShare
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

/** The shared items hidden on this device, newest first (#298). */
fun interface ObserveHiddenSharesUseCase {
    operator fun invoke(): Flow<ImmutableList<HiddenShare>>
}
