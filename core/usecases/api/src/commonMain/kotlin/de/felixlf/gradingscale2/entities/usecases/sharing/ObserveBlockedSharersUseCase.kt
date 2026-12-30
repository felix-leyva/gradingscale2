package de.felixlf.gradingscale2.entities.usecases.sharing

import de.felixlf.gradingscale2.entities.sharing.BlockedSharer
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow

/** Whose shared items this device leaves out, newest first (#298). */
fun interface ObserveBlockedSharersUseCase {
    operator fun invoke(): Flow<ImmutableList<BlockedSharer>>
}
