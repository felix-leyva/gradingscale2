package de.felixlf.gradingscale2.entities.usecases.classes

import arrow.core.Option

/**
 * One atomic write for every add path (quick add, paste, other classes, "Add to a class"): new students are created and
 * joined in the same transaction, and every evaluation of the class gets them as "Not started" (roster sync).
 * [newNames] are trimmed, blank ones dropped, duplicates kept (two "Nina"s are two students); their ids come from the
 * use-case layer, never from UI code. Ids already in the class are ignored; nothing left to add → Some(empty), no
 * write. None for an unknown class or student id, or a timed-out read (nothing written).
 */
fun interface AddClassMembersUseCase {
    suspend operator fun invoke(classId: String, studentIds: Collection<String>, newNames: Collection<String>): Option<AddedClassMembers>
}
