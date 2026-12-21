package de.felixlf.gradingscale2.entities.usecases.classes

import app.cash.turbine.ReceiveTurbine

/** Skips intermediate emissions (several flows re-emit for one write) until [predicate] holds. */
internal suspend fun <T> ReceiveTurbine<T>.awaitUntil(predicate: (T) -> Boolean): T {
    val item = awaitItem()
    return if (predicate(item)) item else awaitUntil(predicate)
}
