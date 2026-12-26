package de.felixlf.gradingscale2.secrets

import arrow.core.Either

/**
 * Plain key/value secrets that outlive the process. Free of Firebase types: the account client keeps its
 * refresh token here too.
 */
internal interface SecretStore {
    /** Right(null) = nothing stored. Left = something may be stored but cannot be opened now: do not replace it. */
    fun read(name: String): Either<SecretStoreError, String?>

    /** Typed so callers on SDK callback threads never see a throw; the value stays readable in this process. */
    fun write(name: String, value: String): Either<SecretStoreError, Unit>

    fun remove(name: String): Either<SecretStoreError, Unit>

    /** Deletes the file even if it cannot be opened: sign-out must work with a locked keychain. Resets the open decision. */
    fun erase(): Either<SecretStoreError, Unit>

    /** False only when the file is confirmed absent: [read] answers Right(null) for a damaged file too. */
    fun hasFile(): Boolean
}
