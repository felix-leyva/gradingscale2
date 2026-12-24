package de.felixlf.gradingscale2.features.rubric.evaluations

import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationClassOption
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationRubricOption
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.NewEvaluationUIState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** The classes of boards 60 / 66, the marked states and a realistic school list, for previews and renders. */
internal object NewEvaluationPreviewData {
    const val RUBRIC_NAME = "Oral exam, year 9"
    const val LONG_NAME = "Mathematics advanced course, years 11 and 12"
    const val UNNAMED_ID = "unnamed"

    private val class9b = listOf("Anna Becker", "Emre Yilmaz", "Jonas Weber", "Lena Hoffmann", "Mia Koch", "Paul Schneider")

    private val orchestra = listOf("Anna", "Clara", "David", "Ella", "Emre", "Finn", "Hannah").flatMap { firstName ->
        listOf("Becker", "Hohenstein-Liebenfels", "Neumann", "Wagner").map { "$firstName $it" }
    }

    val boardClasses: ImmutableList<EvaluationClassOption> = persistentListOf(
        option("9a", listOf("Clara Neumann", "David Fischer", "Ella Wagner", "Finn Schulz", "Hannah Braun", "Luca Richter", "Sofia Wolf")),
        option("9b", class9b),
        option("Spanish club", listOf("Anna Becker", "Clara Neumann", "Lena Hoffmann", "Sofia Wolf", "Tim Krüger")),
    )

    /** An empty class, a class whose name is missing, and a name that wraps. */
    val markedClasses: ImmutableList<EvaluationClassOption> = persistentListOf(
        option("10b", emptyList()),
        option("", class9b).copy(classId = UNNAMED_ID),
        option(LONG_NAME, listOf("Mia Koch")),
    )

    /** 14 classes, one with a roster of 28: shows whether lists scroll and the roster line wraps. */
    val manyClasses: ImmutableList<EvaluationClassOption> = listOf(
        listOf("5a", "5c", "6a", "6b", "7a", "7c", "8a", "9a", "9b", "10a", "Chess club").map { option(it, class9b) },
        listOf(option(LONG_NAME, listOf("Mia Koch")), option("Orchestra", orchestra), option("Spanish club", class9b)),
    ).flatten().toImmutableList()

    /** Two with the same name, one without a name, one that wraps. */
    val rubrics: ImmutableList<EvaluationRubricOption> = persistentListOf(
        EvaluationRubricOption("r1", "Oral exam", "Spanish"),
        EvaluationRubricOption("r2", "Oral exam", "French"),
        EvaluationRubricOption("r3", ""),
        EvaluationRubricOption("r4", "Essay on the causes of the First World War", "History"),
    )

    fun fixedRubric(classes: ImmutableList<EvaluationClassOption> = boardClasses) =
        NewEvaluationUIState(isLoading = false, fixedRubric = EvaluationRubricOption("r1", RUBRIC_NAME), classOptions = classes)

    fun freeRubric(rubrics: ImmutableList<EvaluationRubricOption> = this.rubrics) =
        NewEvaluationUIState(
            isLoading = false,
            isRubricFixed = false,
            rubricOptions = rubrics,
            hasSavedRubrics = rubrics.isNotEmpty(),
            classOptions = boardClasses,
        )

    private fun option(name: String, studentNames: List<String>) =
        EvaluationClassOption(classId = name, name = name, studentNames = studentNames.toImmutableList())
}
