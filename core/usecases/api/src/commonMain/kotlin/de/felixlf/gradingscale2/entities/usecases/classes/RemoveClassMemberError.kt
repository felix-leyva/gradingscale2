package de.felixlf.gradingscale2.entities.usecases.classes

/** Why nothing was removed: only [Failed] is worth telling the teacher. */
sealed interface RemoveClassMemberError {
    /** Already gone: not a member, or the class or student no longer exists. */
    data object NotMember : RemoveClassMemberError

    /** A read timed out or the write was refused; the membership is unchanged. */
    data object Failed : RemoveClassMemberError
}
