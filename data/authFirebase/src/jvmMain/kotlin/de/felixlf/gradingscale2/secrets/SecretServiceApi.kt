package de.felixlf.gradingscale2.secrets

import arrow.core.Either

/** The one item this app keeps in the freedesktop Secret Service (GNOME Keyring, KWallet). */
internal interface SecretServiceApi {
    fun store(secret: String): Boolean

    /** Right(null) when no secret was returned, which also happens when the item stays locked. */
    fun lookup(): Either<SecretServiceError, String?>

    /** Whether the item exists, locked or not. */
    fun search(): Either<SecretServiceError, Boolean>
}
