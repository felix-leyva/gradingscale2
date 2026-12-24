package de.felixlf.gradingscale2.entities.features.rubric.evaluations

import de.felixlf.gradingscale2.entities.features.rubric.students.NextStudent
import de.felixlf.gradingscale2.entities.rubric.NameOrder
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationProgress
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** Groups, order and class filter of the evaluation list. */
internal object EvaluationListBuilder {
    /** [progress] in storage order, which is the order of creation: evaluations have no date to sort by. */
    fun build(
        progress: ImmutableList<EvaluationProgress>,
        filter: EvaluationFilter,
        hasUsableRubric: Boolean,
    ): EvaluationListUIState = EvaluationListUIState(
        isLoading = false,
        sections = sectionsOf(progress.filter { it.isShownBy(filter) }),
        filterOptions = filterOptionsOf(progress, filter),
        hasUsableRubric = hasUsableRubric,
    )

    /**
     * [chosen] while it shows all [newEvaluations] and at least one evaluation; else the class of the new ones, or All
     * when they are of several classes.
     */
    fun filterShowing(
        newEvaluations: List<EvaluationProgress>,
        progress: ImmutableList<EvaluationProgress>,
        chosen: EvaluationFilter,
    ): EvaluationFilter = when {
        newEvaluations.any { !it.isShownBy(chosen) } ->
            newEvaluations.map(::groupFilterOf).distinct().singleOrNull() ?: EvaluationFilter.All
        progress.any { it.isShownBy(chosen) } -> chosen
        else -> EvaluationFilter.All
    }

    private fun groupFilterOf(progress: EvaluationProgress): EvaluationFilter =
        if (progress.isClassArchived) EvaluationFilter.Archived else EvaluationFilter.OfClass(progress.evaluation.classId)

    private fun EvaluationProgress.isShownBy(filter: EvaluationFilter): Boolean = when (filter) {
        EvaluationFilter.All -> !isClassArchived
        EvaluationFilter.Archived -> isClassArchived
        is EvaluationFilter.OfClass -> !isClassArchived && evaluation.classId == filter.classId
    }

    private fun sectionsOf(progress: List<EvaluationProgress>): ImmutableList<EvaluationListSection> {
        val itemsByGroup = progress.asReversed().map(::itemOf).groupBy { it.group }
        return EvaluationGroup.entries.mapNotNull { group ->
            itemsByGroup[group]?.let { EvaluationListSection(group, it.toImmutableList()) }
        }.toImmutableList()
    }

    private fun itemOf(progress: EvaluationProgress) = EvaluationListItem(
        id = progress.evaluation.id,
        name = progress.evaluation.name,
        className = progress.evaluation.className,
        rubricName = progress.rubricName,
        group = groupOf(progress),
        studentCount = progress.studentCount,
        doneCount = progress.doneCount,
        nextStudent = nextStudentOf(progress),
    )

    private fun groupOf(progress: EvaluationProgress): EvaluationGroup = when {
        progress.studentCount == 0 -> EvaluationGroup.NotStarted
        progress.doneCount == progress.studentCount -> EvaluationGroup.Done
        progress.hasGrades -> EvaluationGroup.InProgress
        else -> EvaluationGroup.NotStarted
    }

    /** Nobody with unknown progress: grading would only say that the rubric or its scale is gone. */
    private fun nextStudentOf(progress: EvaluationProgress): NextStudent? =
        progress.evaluation.students
            .takeIf { progress.doneCount != null }
            ?.firstOrNull { it.student.id == progress.nextStudentId }
            ?.let { NextStudent(studentId = it.student.id, name = it.student.name) }

    private fun filterOptionsOf(
        progress: ImmutableList<EvaluationProgress>,
        selected: EvaluationFilter,
    ): ImmutableList<EvaluationFilterOption> {
        if (progress.isEmpty()) return persistentListOf()
        val (archived, active) = progress.partition { it.isClassArchived }
        val classes = active.map { it.evaluation }
            .distinctBy { it.classId }
            .sortedWith(compareBy(NameOrder) { it.className })
            .map { EvaluationFilterOption(EvaluationFilter.OfClass(it.classId), it.className) }
        val archive = if (archived.isEmpty()) emptyList() else listOf(EvaluationFilterOption(EvaluationFilter.Archived))
        return (listOf(EvaluationFilterOption(EvaluationFilter.All)) + classes + archive)
            .map { it.copy(isSelected = it.filter == selected) }
            .toImmutableList()
    }
}
