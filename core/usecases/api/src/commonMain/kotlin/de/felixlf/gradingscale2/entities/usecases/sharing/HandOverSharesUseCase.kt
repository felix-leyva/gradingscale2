package de.felixlf.gradingscale2.entities.usecases.sharing

/**
 * Hands what was shared without an account over to the account, once the data of this device is that account's (#138). It
 * follows the sign-in and the owner of the data until it is cancelled, and says nothing. Does nothing without sharing.
 */
fun interface HandOverSharesUseCase {
    suspend operator fun invoke()
}
