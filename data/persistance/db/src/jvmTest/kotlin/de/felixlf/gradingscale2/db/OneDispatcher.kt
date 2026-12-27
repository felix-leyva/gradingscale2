package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.coroutines.CoroutineDispatcher

/** The dispatcher of a test for everything, so that the in-memory database runs in virtual time too. */
internal class OneDispatcher(dispatcher: CoroutineDispatcher) : DispatcherProvider {
    override val main: CoroutineDispatcher = dispatcher
    override val immediate: CoroutineDispatcher = dispatcher
    override val io: CoroutineDispatcher = dispatcher
}
