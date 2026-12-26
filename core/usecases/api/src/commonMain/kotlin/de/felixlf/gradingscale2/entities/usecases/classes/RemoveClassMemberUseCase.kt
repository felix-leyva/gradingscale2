package de.felixlf.gradingscale2.entities.usecases.classes

import arrow.core.Either

/** Removes the membership only (§5.4): grades stay (graded rows become "left class"). */
fun interface RemoveClassMemberUseCase {
    suspend operator fun invoke(classId: String, studentId: String): Either<RemoveClassMemberError, RemovedClassMember>
}
