package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.store.StoredRelations
import kotlinx.collections.immutable.ImmutableList

/** Knows only which [evaluations] a class has; every other question is an error. */
internal class EvaluationRelations(private val evaluations: ImmutableList<RowKey>) : StoredRelations {
    override suspend fun evaluationsOf(classId: String): ImmutableList<RowKey> = evaluations

    override suspend fun firstEvaluationWith(rubricId: String) = error("not read")

    override suspend fun rubricWith(criterionId: String) = error("not read")

    override suspend fun rubricsWithoutLevelsOf(scaleId: String) = error("not read")

    override suspend fun rubricsOf(scaleId: String) = error("not read")

    override suspend fun onePerGradeRubricsOf(scaleId: String) = error("not read")

    override suspend fun studentsMissingInClass(classId: String) = error("not read")

    override suspend fun nextMemberPosition(classId: String) = error("not read")

    override suspend fun membersOf(classId: String) = error("not read")

    override suspend fun nextRosterPosition(evaluationId: String) = error("not read")

    override suspend fun rosterDifferences() = error("not read")

    override suspend fun childrenOnlyOnServer() = error("not read")

    override suspend fun rootsOnlyOnServer() = error("not read")
}
