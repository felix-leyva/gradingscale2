package de.felixlf.gradingscale2

import de.felixlf.gradingscale2.entities.network.AuthInitializer

internal expect class AuthInitializerImpl() : AuthInitializer {
    override fun invoke()
}

internal class CommonAuthInitializerImpl : AuthInitializer {
    override operator fun invoke() {
        // Do nothing: the platform initializes Firebase where an SDK is used, and desktop uses none
    }
}
