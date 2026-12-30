package de.felixlf.gradingscale2.entities.features.examples

import arrow.core.Either
import arrow.core.right
import de.felixlf.gradingscale2.entities.examples.ExampleRubric
import de.felixlf.gradingscale2.entities.models.remote.RemoteError
import de.felixlf.gradingscale2.entities.network.ExampleRubricApi
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CompletableDeferred

internal class FakeExampleRubricApi : ExampleRubricApi {
    var answer: Either<RemoteError, ImmutableList<ExampleRubric>> = persistentListOf<ExampleRubric>().right()

    /** The languages asked for, in order. */
    val requests = mutableListOf<String>()

    /** While set, a request waits for it. */
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun rubrics(language: String): Either<RemoteError, ImmutableList<ExampleRubric>> {
        requests += language
        gate?.await()
        return answer
    }
}
