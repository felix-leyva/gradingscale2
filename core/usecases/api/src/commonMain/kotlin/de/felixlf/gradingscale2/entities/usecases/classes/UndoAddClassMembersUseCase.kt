package de.felixlf.gradingscale2.entities.usecases.classes

import arrow.core.Option

/**
 * Undo of an add: removes every added membership in one write, then deletes the students this add created (OQ-6 A),
 * so no trace is left. If the membership write fails → None and no student is deleted. The student deletes are best
 * effort: a failure leaves a harmless student in no class; grades entered meanwhile on a created student go too.
 */
fun interface UndoAddClassMembersUseCase {
    suspend operator fun invoke(added: AddedClassMembers): Option<Unit>
}
