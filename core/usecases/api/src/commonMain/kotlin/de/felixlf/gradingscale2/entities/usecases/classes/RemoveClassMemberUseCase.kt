package de.felixlf.gradingscale2.entities.usecases.classes

import arrow.core.Option

/** Removes the membership only (§5.4): grades stay (graded rows become "left class"). None when not a member. */
fun interface RemoveClassMemberUseCase {
    suspend operator fun invoke(classId: String, studentId: String): Option<RemovedClassMember>
}
