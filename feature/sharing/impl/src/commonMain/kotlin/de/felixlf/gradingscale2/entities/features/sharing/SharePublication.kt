package de.felixlf.gradingscale2.entities.features.sharing

import arrow.core.Either
import de.felixlf.gradingscale2.entities.sharing.NewShare
import de.felixlf.gradingscale2.entities.sharing.PublishedShare
import de.felixlf.gradingscale2.entities.sharing.SharingError
import kotlinx.coroutines.Deferred

/** A publish which was started. [share] is what is really sent, with the id of an earlier try if it repeats one. */
internal data class SharePublication(
    val share: NewShare,
    val result: Deferred<Either<SharingError, PublishedShare>>,
)
