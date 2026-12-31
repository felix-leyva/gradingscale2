package de.felixlf.gradingscale2.calculation

import app.cash.sqldelight.db.SqlDriver
import de.felixlf.gradingscale2.DatabaseSchemaInitializer
import de.felixlf.gradingscale2.core.usecases.di.usecasesModule
import de.felixlf.gradingscale2.dbModule
import de.felixlf.gradingscale2.entities.daos.CriterionGradeDao
import de.felixlf.gradingscale2.entities.daos.EvaluationDao
import de.felixlf.gradingscale2.entities.daos.GradeScaleDao
import de.felixlf.gradingscale2.entities.daos.PreferencesDao
import de.felixlf.gradingscale2.entities.daos.RubricDao
import de.felixlf.gradingscale2.entities.daos.SchoolClassDao
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.settings.ChosenGradePercentage
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import de.felixlf.gradingscale2.entities.usecases.GetChosenGradeStrategyUseCase
import de.felixlf.gradingscale2.entities.usecases.GetEvaluationGradesUseCase
import de.felixlf.gradingscale2.entities.usecases.GetResultRoundingUseCase
import de.felixlf.gradingscale2.entities.usecases.SetChosenGradePercentageUseCase
import de.felixlf.gradingscale2.entities.usecases.SetShownDecimalsUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationResultsUseCase
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.sharedprefs.AppPreferences
import de.felixlf.gradingscale2.sharedprefs.PreferencesDaoImpl
import io.github.xxfast.kstore.Codec
import io.github.xxfast.kstore.storeOf
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.koin.core.Koin
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The option for a chosen grade is about the calculators only (#397): a rubric stores the level, so another rule there would
 * change results that were already given. With the real use cases on the real database.
 */
class RubricResultsKeepTheMiddleTest {
    private val directory = Files.createTempDirectory("rubric-middle").toFile()
    private val previousDirectory: String? = System.getProperty(DIRECTORY)
    private lateinit var koin: Koin

    private object TestDispatchers : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Default
        override val immediate: CoroutineDispatcher = Dispatchers.Default
        override val io: CoroutineDispatcher = Dispatchers.IO
    }

    private class MemoryCodec : Codec<AppPreferences> {
        private var stored: AppPreferences? = null

        override suspend fun encode(value: AppPreferences?) {
            stored = value
        }

        override suspend fun decode(): AppPreferences? = stored
    }

    private val scale = GradeScale(
        id = "own",
        gradeScaleName = "Own",
        totalPoints = 10.0,
        grades = persistentListOf(
            Grade("1", 0.92, "own", "Own", "g1"),
            Grade("2", 0.81, "own", "Own", "g2"),
            Grade("3", 0.0, "own", "Own", "g3"),
        ),
    )

    @BeforeTest
    fun openDatabase() {
        System.setProperty(DIRECTORY, directory.absolutePath)
        koin = koinApplication {
            modules(
                dbModule,
                usecasesModule,
                module {
                    single<DispatcherProvider> { TestDispatchers }
                    single<PreferencesDao> { PreferencesDaoImpl(storeOf(default = AppPreferences.default, codec = MemoryCodec())) }
                },
            )
        }.koin
        runBlocking {
            koin.get<DatabaseSchemaInitializer>().initSchema()
            storeTwoStudents()
        }
    }

    @AfterTest
    fun closeDatabase() {
        koin.get<SqlDriver>().close()
        // Its modules are the app's own and would keep their instances for the next test.
        koin.close()
        previousDirectory?.let { System.setProperty(DIRECTORY, it) } ?: System.clearProperty(DIRECTORY)
        directory.deleteRecursively()
    }

    private suspend fun storeTwoStudents() {
        val rubric = Rubric(
            id = "r",
            name = "Rubric",
            gradeScaleId = scale.id,
            levelMode = LevelMode.OnePerGrade,
            criteria = persistentListOf(Criterion("c", "Content", 1.0)),
            descriptors = persistentListOf(),
        )
        val schoolClass = SchoolClass("k", "9b", studentIds = persistentListOf("s", "t"))
        val writes = listOf(
            koin.get<GradeScaleDao>().upsertGradeScale(scale),
            koin.get<SchoolClassDao>().upsertClass(schoolClass, listOf(Student("s", "Ada"), Student("t", "Ben"))),
            koin.get<RubricDao>().upsertRubric(rubric),
            koin.get<EvaluationDao>().upsertEvaluation(Evaluation("e", rubric.id, "Oral", "k")),
            koin.get<CriterionGradeDao>().upsertCriterionGrade(CriterionGrade("e", "s", "c", "g2")),
            // Whole numbers would round it to the threshold of the 2.
            koin.get<CriterionGradeDao>().upsertCriterionGrade(CriterionGrade("e", "t", "c", "g3", exactPercent = 0.806)),
        )
        assertTrue(writes.all { it.isSome() })
    }

    private suspend fun calculatorPercentage(): Double? =
        koin.get<GetChosenGradeStrategyUseCase>()().first().percentageOrNull(scale, "2")

    private suspend fun rubricResult() = withTimeout(TIMEOUT_MILLIS) {
        koin.get<GetEvaluationResultsUseCase>()("e").filterNotNull().first().studentResults.first { it.student.id == "s" }.result
    }

    @Test
    fun `A rubric result is the same with every option`() = runBlocking {
        val calculator = ChosenGradePercentage.entries.associateWith { option ->
            assertTrue(koin.get<SetChosenGradePercentageUseCase>()(option).isSome())

            val result = rubricResult()
            assertEquals(0.86, assertNotNull(result.finalPercentage), TOLERANCE, "$option")
            assertEquals("2", result.finalGrade?.namedGrade, "$option")

            calculatorPercentage()
        }

        assertEquals(listOf(0.81, 0.86, 0.9199), calculator.values.toList(), "the option does count in the calculators")
    }

    /** Everything that is said or stored about the grades of the students. */
    private suspend fun allGrades() = withTimeout(TIMEOUT_MILLIS) {
        listOf(
            koin.get<GetEvaluationResultsUseCase>()("e").filterNotNull().first().studentResults,
            koin.get<GetEvaluationGradesUseCase>()(persistentListOf("e")).getOrNull(),
            koin.get<CriterionGradeDao>().getGradesForEvaluation("e").first().toSet(),
        )
    }

    /** Neither the chosen grade nor the decimals (#398) change a percentage by a single bit, or a grade. */
    @Test
    fun `All nine combinations of the settings give the same results, exported grades and stored rows`() = runBlocking {
        val before = allGrades()
        val exported = assertNotNull(koin.get<GetEvaluationGradesUseCase>()(persistentListOf("e")).getOrNull()).single()
        assertEquals(listOf("2" to 0.86, "3" to 0.806), exported.students.map { it.gradeName to it.percentage })

        val shown = ChosenGradePercentage.entries.flatMap { chosenGrade ->
            ShownDecimals.entries.map { decimals ->
                assertTrue(koin.get<SetChosenGradePercentageUseCase>()(chosenGrade).isSome())
                assertTrue(koin.get<SetShownDecimalsUseCase>()(decimals).isSome())

                assertEquals(before, allGrades(), "$chosenGrade, $decimals")

                koin.get<GetResultRoundingUseCase>()().first().percentText(0.8567, scale)
            }
        }

        assertEquals(listOf("86", "85.7", "85.67"), shown.distinct(), "the option does count in the texts")
    }

    private companion object {
        const val DIRECTORY = "gradingscale.db.dir"
        const val TIMEOUT_MILLIS = 10_000L
        const val TOLERANCE = 1e-9
    }
}
