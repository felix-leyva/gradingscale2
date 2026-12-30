package de.felixlf.gradingscale2.entities.network

import arrow.core.Either
import de.felixlf.gradingscale2.entities.examples.ExampleRubric
import de.felixlf.gradingscale2.entities.models.remote.RemoteError
import kotlinx.collections.immutable.ImmutableList

interface ExampleRubricApi {
    /** Usable examples by `order`, then id. Right(empty) when nothing is stored for [language]: that is no fault. */
    suspend fun rubrics(language: String): Either<RemoteError, ImmutableList<ExampleRubric>>
}
