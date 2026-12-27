package de.felixlf.gradingscale2.entities.features.sharing

import arrow.core.Either
import de.felixlf.gradingscale2.entities.sharing.SharingError
import kotlinx.coroutines.Deferred

internal data class PendingStop(val name: String, val call: Deferred<Either<SharingError, Unit>>)
