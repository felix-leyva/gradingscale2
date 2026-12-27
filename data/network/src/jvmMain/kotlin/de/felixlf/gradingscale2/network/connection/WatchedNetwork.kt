package de.felixlf.gradingscale2.network.connection

import arrow.core.Option
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlin.time.Duration.Companion.seconds

private val TIME_BETWEEN_LOOKS = 5.seconds

/** The JVM reports no changes, so this looks again and again. A look that fails says nothing about the network and is left out. */
internal fun watchedNetwork(hasNetwork: () -> Boolean): Flow<Boolean> = flow {
    while (true) {
        Option.catch { hasNetwork() }.onSome { emit(it) }
        delay(TIME_BETWEEN_LOOKS)
    }
}
