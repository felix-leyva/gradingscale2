package de.felixlf.gradingscale2.secrets

import arrow.core.Either

/**
 * Plain key/value secrets that outlive the process. Free of Firebase types so the #101 REST client
 * can keep its refresh token here.
 */
internal interface SecretStore {
    /** Right(null) = nothing stored. Left = something may be stored but cannot be opened now: do not replace it. */
    fun read(name: String): Either<SecretStoreError, String?>

    /** Typed so callers on SDK callback threads never see a throw; the value stays readable in this process. */
    fun write(name: String, value: String): Either<SecretStoreError, Unit>

    fun remove(name: String): Either<SecretStoreError, Unit>
}
