package de.felixlf.gradingscale2.entities.features.gradeexport

import de.felixlf.gradingscale2.entities.usecases.classes.ClassEvaluation
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** [unticked] and not the ticked ids: every evaluation starts ticked. */
internal fun classExportItems(evaluations: ImmutableList<ClassEvaluation>, unticked: Set<String>): ImmutableList<ClassExportItem> =
    evaluations.map { item ->
        ClassExportItem(
            evaluationId = item.evaluation.id,
            name = item.evaluation.name,
            rubricName = item.rubricName,
            doneCount = item.completedCount,
            studentCount = item.rosterCount,
            isSelected = item.evaluation.id !in unticked,
        )
    }.toImmutableList()
