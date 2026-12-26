package de.felixlf.gradingscale2.secrets

internal sealed interface SecretStoreError {
    data object ProtectionUnavailable : SecretStoreError

    data class WriteFailed(val cause: Throwable) : SecretStoreError
}
