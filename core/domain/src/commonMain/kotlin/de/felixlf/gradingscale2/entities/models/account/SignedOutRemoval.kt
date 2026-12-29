package de.felixlf.gradingscale2.entities.models.account

/** What `LocalDataDao.removeAfterSignOut` did. */
enum class SignedOutRemoval {
    Removed,

    /**
     * Nothing was changed: the data does not belong to that account any more, or more changes would be lost than the teacher
     * agreed to.
     */
    Refused,
}
