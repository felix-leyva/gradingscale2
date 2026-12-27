package de.felixlf.gradingscale2.entities.models.account

/**
 * How far deleting an account has come. No stage says that the account is gone because nobody is signed in: a revoked
 * login or a sign-out looks the same. Names are stored: never rename one. An unknown one is read as [Online], which asks
 * the server again.
 */
enum class AccountDeletionStage {
    /** The deletion marker may be written. */
    Online,

    /** The online data is gone, the account is not. */
    Account,

    /** Stored just before the account is deleted, so it may be gone. */
    AccountRequested,

    /** The account is gone: the server said so, or the teacher did. Only this device is left. */
    Local,
}
