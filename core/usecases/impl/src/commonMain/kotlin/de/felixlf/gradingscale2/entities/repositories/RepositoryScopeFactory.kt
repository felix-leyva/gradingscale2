package de.felixlf.gradingscale2.entities.repositories

import kotlinx.coroutines.CoroutineScope

internal fun interface RepositoryScopeFactory {
    operator fun invoke(name: String): CoroutineScope
}
