package de.felixlf.gradingscale2.entities.usecases.account

enum class SignOutResult {
    Done,

    /**
     * Signed out, but the data is still here although it should be gone: it is not this account's, more would have been lost
     * than the teacher agreed to, an account is being deleted on this device, or the removal failed.
     */
    DataKept,
}
