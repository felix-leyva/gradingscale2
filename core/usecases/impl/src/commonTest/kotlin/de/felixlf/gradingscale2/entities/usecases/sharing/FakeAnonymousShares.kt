package de.felixlf.gradingscale2.entities.usecases.sharing

import arrow.core.Either
import arrow.core.right
import de.felixlf.gradingscale2.entities.sharing.AnonymousShares
import de.felixlf.gradingscale2.entities.sharing.HandOverResult
import de.felixlf.gradingscale2.entities.sharing.SharingError
import kotlinx.coroutines.CompletableDeferred

/** Answers [answers] in turn, then [HandOverResult.Done]. A call waits while there is a [gate]. */
internal class FakeAnonymousShares : AnonymousShares {
    val answers = mutableListOf<Either<SharingError, HandOverResult>>()

    /** The account of every call. */
    val calls = mutableListOf<String>()

    /** The calls which came to an end. */
    var finished = 0
        private set
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun handOver(toUid: String): Either<SharingError, HandOverResult> {
        calls += toUid
        gate?.await()
        finished++
        return answers.removeFirstOrNull() ?: HandOverResult.Done.right()
    }
}
