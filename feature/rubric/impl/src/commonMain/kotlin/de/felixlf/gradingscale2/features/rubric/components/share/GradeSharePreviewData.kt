package de.felixlf.gradingscale2.features.rubric.components.share

import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.rubric.GradeShareBreakdown
import de.felixlf.gradingscale2.entities.rubric.GradeShareCalculator
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf

/** Sample trees for the share previews only (the oral exam used by the criteria tree previews). */
internal object GradeSharePreviewData {
    val oralExamCriteria: PersistentList<Criterion> = persistentListOf(
        Criterion(
            id = "vocab",
            name = "Vocabulary",
            weight = 30,
            subCriteria = persistentListOf(
                Criterion(id = "range", name = "Range", weight = 60),
                Criterion(id = "word-choice", name = "Word choice", weight = 40),
            ),
        ),
        Criterion(
            id = "grammar",
            name = "Grammar",
            weight = 40,
            subCriteria = persistentListOf(
                Criterion(id = "accents", name = "Accents", weight = 25),
                Criterion(id = "conjugation", name = "Conjugation", weight = 50),
                Criterion(id = "structure", name = "Sentence structure", weight = 25),
            ),
        ),
        Criterion(id = "execution", name = "Execution", weight = 30),
    )

    val singleGradedDirectlyCriteria: PersistentList<Criterion> = persistentListOf(
        Criterion(id = "presentation", name = "Presentation", weight = 100),
    )

    val allZeroCriteria: PersistentList<Criterion> = persistentListOf(
        Criterion(id = "content", name = "Content", weight = 0),
        Criterion(
            id = "form",
            name = "",
            weight = 0,
            subCriteria = persistentListOf(
                Criterion(id = "layout", name = "Layout", weight = 60),
                Criterion(id = "spelling", name = "Spelling", weight = 40),
            ),
        ),
    )

    val oralExam: GradeShareBreakdown = GradeShareCalculator.breakdown(oralExamCriteria)
    val singleGradedDirectly: GradeShareBreakdown = GradeShareCalculator.breakdown(singleGradedDirectlyCriteria)
    val allZero: GradeShareBreakdown = GradeShareCalculator.breakdown(allZeroCriteria)
}
