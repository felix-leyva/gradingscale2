package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.core.usecases.di.usecasesModule
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.entities.daos.CriterionGradeDao
import de.felixlf.gradingscale2.entities.daos.GradeScaleDao
import de.felixlf.gradingscale2.entities.daos.RubricDao
import de.felixlf.gradingscale2.entities.examples.BundledExample
import de.felixlf.gradingscale2.entities.examples.ExampleRubric
import de.felixlf.gradingscale2.entities.examples.ExampleRubricId
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.usecases.rubric.SaveEditedRubricUseCase
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.first
import org.koin.core.Koin
import org.koin.dsl.module

/** The preinstalled example (#395) as new installs in two languages store it, each on another scale of [SetupDevice.SHIPPED]. */
internal object ExampleData {
    const val ID = ExampleRubricId.PREINSTALLED
    const val ROW = "rubrics~$ID"

    val GERMAN = example("builtin-1", "Präsentation", levels = listOf("Gut", "Schwach"), criteria = listOf("Inhalt", "Sprache"))
    val ENGLISH = example("builtin-2", "Presentation", levels = listOf("Good", "Weak"), criteria = listOf("Content", "Speaking"))
    val SHIPPED_EXAMPLES: ImmutableList<BundledExample> = persistentListOf(ENGLISH, GERMAN)

    val BundledExample.installed: Rubric get() = checkNotNull(rubric.toRubric(ID, gradeScaleId).getOrNull())

    /** The rows of a new install: the shipped scales and [example]. [sortKey] is the time of the first start. */
    suspend fun SyncWorld.installApp(example: BundledExample, sortKey: Long) {
        scaleDao.createBuiltInGradeScales(SetupDevice.SHIPPED).assertWritten()
        daos.rubricDao.upsertRubric(example.installed).assertWritten()
        driver.sql("UPDATE rubric SET sort_key = $sortKey WHERE id = '$ID'")
    }

    /** This device is a new install in the language of [example], and its app is not open yet. */
    suspend fun SetupDevice.installApp(example: BundledExample, sortKey: Long = 77) {
        shippedExamples = SHIPPED_EXAMPLES
        world.installApp(example, sortKey)
    }

    /** An evaluation of the example with both pupils of a class graded on each criterion; every id begins with [prefix]. */
    suspend fun SyncWorld.useExample(prefix: String) {
        val students = listOf("a", "b").map { Student("$prefix-$it", "Pupil $prefix $it") }
        daos.seedClass("$prefix-class", "9 $prefix", *students.toTypedArray()).assertWritten()
        daos.evaluationDao.upsertEvaluation(Evaluation("$prefix-e", ID, "Talk $prefix", classId = "$prefix-class")).assertWritten()
        val cells = students.flatMap { student -> listOf("$ID-c1" to "$ID-l1", "$ID-c2" to "$ID-l2").map { student to it } }
        cells.forEach { (student, cell) ->
            daos.gradeDao.upsertCriterionGrade(CriterionGrade("$prefix-e", student.id, cell.first, cell.second)).assertWritten()
        }
    }

    suspend fun SyncWorld.storedExample(): Rubric? = daos.rubricDao.getRubricById(ID).first()

    /** The teacher changes the stored example. */
    suspend fun SyncWorld.editExample(change: Rubric.() -> Rubric) =
        daos.rubricDao.upsertRubric(checkNotNull(storedExample()).change()).assertWritten()

    suspend fun SyncWorld.gradedCriteria(evaluationId: String): Set<String> =
        driver.rows("SELECT DISTINCT criterion_id AS c FROM criterion_grade WHERE evaluation_id = '$evaluationId'")
            .map { it.getValue("c")!! }.toSet()

    /** The editor of the app, which opened on [base], saves [draft] through its own use case. */
    suspend fun SetupDevice.saveFromEditor(base: Rubric, draft: Rubric) {
        val parts = module {
            single<RubricDao> { world.daos.rubricDao }
            single<CriterionGradeDao> { world.daos.gradeDao }
            single<GradeScaleDao> { world.scaleDao }
            single<DispatcherProvider> { dispatchers }
        }
        val koin = Koin().apply { loadModules(listOf(usecasesModule, parts)) }
        try {
            check(koin.get<SaveEditedRubricUseCase>()(base = base, rubric = draft, restoreGrades = persistentListOf()).isSome())
        } finally {
            // The module keeps its singletons, so the next device would get the use cases of this one
            koin.close()
        }
    }

    private fun example(gradeScaleId: String, name: String, levels: List<String>, criteria: List<String>) = BundledExample(
        gradeScaleId = gradeScaleId,
        rubric = ExampleRubric(
            order = 1,
            name = name,
            levels = levels.zip(listOf(50, 0)) { level, start -> ExampleRubric.Level(level, start) }.toPersistentList(),
            criteria = criteria.map { criterion ->
                ExampleRubric.Criterion(criterion, 50, levels.map { "$criterion: $it" }.toPersistentList())
            }.toPersistentList(),
        ),
    )
}
