package de.felixlf.gradingscale2.entities.usecases.classes

import arrow.core.Option

/**
 * Undo of a removal: re-adds the member (appended, OQ-12 B). Roster sync "add back" clears leftClass and keeps grades;
 * ungraded rows return at the end of the roster. No-op (Some) if already a member; None if the student was deleted.
 */
fun interface RestoreClassMemberUseCase {
    suspend operator fun invoke(removed: RemovedClassMember): Option<Unit>
}
