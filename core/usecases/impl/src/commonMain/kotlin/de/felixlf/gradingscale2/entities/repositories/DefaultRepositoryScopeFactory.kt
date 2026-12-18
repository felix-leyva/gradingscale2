package de.felixlf.gradingscale2.entities.repositories

import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

internal class DefaultRepositoryScopeFactory(
    private val dispatcherProvider: DispatcherProvider,
) : RepositoryScopeFactory {
    override fun invoke(name: String): CoroutineScope =
        CoroutineScope(SupervisorJob() + dispatcherProvider.io + CoroutineName(name))
}
