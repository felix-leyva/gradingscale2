package de.felixlf.gradingscale2.entities.usecases.classes

import arrow.core.Option

/**
 * New class (§5.2). [copyMembersFromClassId] null = start empty; else the source's student ids in its order (archived
 * source allowed; the copy is active and never duplicates students). Name trimmed, blank allowed (§5.6).
 * Some(new class id); None when the source is missing, its read times out, or the write fails.
 * Undo = DeleteClassUseCase (the class is still unused).
 */
fun interface CreateClassUseCase {
    suspend operator fun invoke(name: String, copyMembersFromClassId: String?): Option<String>
}
