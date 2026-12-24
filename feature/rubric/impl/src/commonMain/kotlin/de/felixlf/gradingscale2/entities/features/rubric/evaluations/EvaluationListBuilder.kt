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
    fun build(rubricName: String, progress: ImmutableList<EvaluationProgress>, chosenFilter: EvaluationFilter): EvaluationListUIState {
        val filter = usableFilter(progress, chosenFilter)
        return EvaluationListUIState(
            isLoading = false,
            rubricName = rubricName,
            sections = sectionsOf(progress.filter { it.isShownBy(filter) }),
            filterOptions = filterOptionsOf(progress, filter),
        )
    }

    /** [chosenFilter] while it shows at least one evaluation, else All. */
    fun usableFilter(progress: ImmutableList<EvaluationProgress>, chosenFilter: EvaluationFilter): EvaluationFilter =
        if (progress.any { it.isShownBy(chosenFilter) }) chosenFilter else EvaluationFilter.All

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
