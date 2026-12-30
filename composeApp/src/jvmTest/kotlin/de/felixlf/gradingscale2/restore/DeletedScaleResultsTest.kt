package de.felixlf.gradingscale2.restore

import app.cash.sqldelight.db.SqlDriver
import arrow.core.None
import arrow.core.Option
import de.felixlf.gradingscale2.DatabaseSchemaInitializer
import de.felixlf.gradingscale2.core.usecases.di.usecasesModule
import de.felixlf.gradingscale2.dbModule
import de.felixlf.gradingscale2.entities.daos.CriterionGradeDao
import de.felixlf.gradingscale2.entities.daos.EvaluationDao
import de.felixlf.gradingscale2.entities.daos.GradeScaleDao
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.daos.RubricDao
import de.felixlf.gradingscale2.entities.daos.SchoolClassDao
import de.felixlf.gradingscale2.entities.examples.BundledExampleRubric
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.rubric.RestorableScale
import de.felixlf.gradingscale2.entities.usecases.DeleteGradeScaleUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.CanRestoreDeletedScaleUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.EvaluationResults
import de.felixlf.gradingscale2.entities.usecases.rubric.GetEvaluationResultsUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricsUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.RestoreDeletedScaleUseCase
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.entities.util.GradeScaleGenerator
import de.felixlf.gradingscale2.entities.util.ResourceGradeScaleGenerator
import de.felixlf.gradingscale2.entities.util.RetiredGradeScales
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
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
import kotlin.math.roundToInt
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Deleting and restoring a scale with the real use cases on the real database (#328): the evaluations that were hidden
 * come back with the same percentages and the same grades.
 */
class DeletedScaleResultsTest {
    private val directory = Files.createTempDirectory("deleted-scale").toFile()
    private val previousDirectory: String? = System.getProperty(DIRECTORY)
    private lateinit var stored: Koin
    private lateinit var koin: Koin
    private var failsToWriteRubrics = false

    private object TestDispatchers : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Default
        override val immediate: CoroutineDispatcher = Dispatchers.Default
        override val io: CoroutineDispatcher = Dispatchers.IO
    }

    @BeforeTest
    fun openDatabase() {
        System.setProperty(DIRECTORY, directory.absolutePath)
        val platform = module {
            single<DispatcherProvider> { TestDispatchers }
            single<GradeScaleGenerator> { ResourceGradeScaleGenerator(get()) }
            single<RetiredGradeScales> { ResourceGradeScaleGenerator(get()) }
        }
        stored = koinApplication { modules(dbModule, platform) }.koin
        val rubricDao = stored.get<RubricDao>()
        val failingWrites = object : RubricDao by rubricDao {
            override suspend fun upsertRubric(rubric: Rubric): Option<Unit> =
                if (failsToWriteRubrics) None else rubricDao.upsertRubric(rubric)
        }
        // One database for both: the second application takes the DAOs of the first.
        koin = koinApplication {
            modules(
                usecasesModule,
                platform,
                module {
                    single<GradeScaleDao> { stored.get() }
                    single<RubricDao> { failingWrites }
                    single<EvaluationDao> { stored.get() }
                    single<CriterionGradeDao> { stored.get() }
                    single<SchoolClassDao> { stored.get() }
                    single<LocalDataDao> { stored.get() }
                    // The tests count the rubrics they store.
                    single<BundledExampleRubric> { BundledExampleRubric { None } }
                },
            )
        }.koin
        runBlocking { stored.get<DatabaseSchemaInitializer>().initSchema() }
    }

    @AfterTest
    fun closeDatabase() {
        koin.close()
        stored.get<SqlDriver>().close()
        // Its modules are the app's own and would keep their instances for the next test.
        stored.close()
        previousDirectory?.let { System.setProperty(DIRECTORY, it) } ?: System.clearProperty(DIRECTORY)
        directory.deleteRecursively()
    }

    private val limits = listOf(0.875, 0.75, 0.625, 0.5, 0.25, 0.01)
    private val ownScale = GradeScale(
        id = "own",
        gradeScaleName = "Own",
        totalPoints = 30.0,
        grades = limits.mapIndexed { index, limit -> Grade("${index + 1}", limit, "own", "Own", "g$index") }.toPersistentList(),
    )

    private fun rubricOn(scale: GradeScale, id: String, levelMode: LevelMode = LevelMode.OnePerGrade) = Rubric(
        id = id,
        name = "Rubric $id",
        gradeScaleId = scale.id,
        levelMode = levelMode,
        criteria = persistentListOf(Criterion("$id-c", "Content", 1.0)),
        descriptors = persistentListOf(),
    )

    /** "edge" has 62.7 %: a "3" from the exact limit of 62.5 %, but a "4" from a limit rounded to 63 %. */
    private suspend fun store(scale: GradeScale, vararg rubrics: Pair<Rubric, List<String>>) {
        assertTrue(koin.get<GradeScaleDao>().upsertGradeScale(scale).isSome())
        val students = listOf("mid", "edge", "low").map { Student(it, it) }
        val schoolClass = SchoolClass("k", "9b", studentIds = students.map { it.id }.toPersistentList())
        assertTrue(koin.get<SchoolClassDao>().upsertClass(schoolClass, students).isSome())
        rubrics.forEach { (rubric, levels) ->
            assertTrue(koin.get<RubricDao>().upsertRubric(rubric).isSome())
            assertTrue(koin.get<EvaluationDao>().upsertEvaluation(Evaluation("e-${rubric.id}", rubric.id, "Oral", "k")).isSome())
            students.zip(levels).forEach { (student, level) ->
                val exact = 0.627.takeIf { student.id == "edge" }
                val grade = CriterionGrade("e-${rubric.id}", student.id, "${rubric.id}-c", level, exactPercent = exact)
                assertTrue(koin.get<CriterionGradeDao>().upsertCriterionGrade(grade).isSome())
            }
        }
    }

    /**
     * The flow is shared and replays its last value, so right after a write it can still hold the results from before: wait for
     * the state that is expected.
     */
    private suspend fun results(rubricId: String): EvaluationResults = withTimeout(TIMEOUT_MILLIS) {
        koin.get<GetEvaluationResultsUseCase>()("e-$rubricId").filterNotNull().first()
    }

    private suspend fun awaitNoResults(rubricId: String) {
        withTimeout(TIMEOUT_MILLIS) { koin.get<GetEvaluationResultsUseCase>()("e-$rubricId").first { it == null } }
    }

    /** All that a teacher sees of a result: the name of the scale is not kept. */
    private data class Shown(val studentId: String, val percentage: Double?, val gradeId: String?, val gradeName: String?)

    private suspend fun shown(rubricId: String): List<Shown> = results(rubricId).studentResults.map {
        Shown(it.student.id, it.result.finalPercentage, it.result.finalGrade?.uuid, it.result.finalGrade?.namedGrade)
    }

    private suspend fun gradesOf(rubricId: String): Map<String, String?> =
        results(rubricId).studentResults.associate { it.student.id to it.result.finalGrade?.namedGrade }

    private suspend fun delete(scale: GradeScale) = koin.get<DeleteGradeScaleUseCase>()(scale.id)

    /** Deletes and waits until the results of [rubricIds] are gone. */
    private suspend fun deleteLosing(scale: GradeScale, vararg rubricIds: String) {
        assertTrue(delete(scale).isSome())
        rubricIds.forEach { awaitNoResults(it) }
    }

    /** As in the editor: the button is there first. */
    private suspend fun restore(rubricId: String): RestorableScale {
        koin.get<CanRestoreDeletedScaleUseCase>()(rubricId).first { it }
        return assertNotNull(koin.get<RestoreDeletedScaleUseCase>()(rubricId, "Restored scale").getOrNull(), "restored")
    }

    private suspend fun storedRubric(id: String): Rubric = assertNotNull(koin.get<RubricDao>().getRubricById(id).first())

    @Test
    fun `Every rubric on the scale gets back exactly the results it had`() = runBlocking {
        val custom = LevelMode.Custom(persistentListOf(CustomLevel("good", "Good", 0.6), CustomLevel("weak", "Weak", 0.0)))
        store(
            ownScale,
            rubricOn(ownScale, "r2", custom) to listOf("good", "good", "weak"),
            rubricOn(ownScale, "r1") to listOf("g1", "g2", "g4"),
            rubricOn(ownScale, "r3") to listOf("g0", "g2", "g5"),
        )
        val before = listOf("r1", "r2", "r3").associateWith { shown(it) }
        assertEquals("3", gradesOf("r1")["edge"])

        deleteLosing(ownScale, "r1", "r2", "r3")
        assertTrue(restore("r2").isExact, "its neighbours know the scale")

        before.forEach { (rubricId, expected) -> assertEquals(expected, shown(rubricId), rubricId) }
        assertEquals("3", gradesOf("r1")["edge"])
        assertTrue(storedRubric("r1").deletedScaleLevels.isEmpty(), "the next deletion makes a fresh copy")
        assertFalse(koin.get<CanRestoreDeletedScaleUseCase>()("r1").first { !it })
    }

    @Test
    fun `A scale can be deleted and restored again and again`() = runBlocking {
        store(ownScale, rubricOn(ownScale, "r1") to listOf("g1", "g2", "g4"))
        val before = shown("r1")
        repeat(3) {
            deleteLosing(ownScale, "r1")
            assertTrue(restore("r1").isExact)
            assertEquals(before, shown("r1"))
        }
    }

    /** What versions before this one kept: whole percents. The app cannot know better and says so. */
    @Test
    fun `A rounded copy of an older version comes back marked as rounded`() = runBlocking {
        store(ownScale, rubricOn(ownScale, "r1") to listOf("g1", "g2", "g4"))
        deleteLosing(ownScale, "r1")
        roundTheCopyOf("r1")

        assertFalse(restore("r1").isExact)

        assertEquals(mapOf("mid" to "2", "edge" to "4", "low" to "5"), gradesOf("r1"))
    }

    @Test
    fun `A built-in scale comes back with its own limits also from a rounded copy`() = runBlocking {
        // "builtin-3" and "builtin-2" are retired (#391), but older installs still have them.
        val shipped = retiredScale("builtin-3")
        val keys = shipped.sortedGrades.map { it.uuid }
        store(shipped, rubricOn(shipped, "r1") to listOf(keys[1], keys[2], keys.last()))
        val before = shown("r1")
        deleteLosing(shipped, "r1")
        roundTheCopyOf("r1")

        val restored = restore("r1").scale

        assertSameLimits(shipped, restored)
        assertEquals(before, shown("r1"))
    }

    private suspend fun retiredScale(id: String): GradeScale =
        koin.get<RetiredGradeScales>().getRetiredGradeScales().first { it.id == id }

    /** "low" has 25.5 %: a 5,6 on this scale, and a 5,5 on the IHK scale that is shipped now. */
    @Test
    fun `The old IHK scale comes back with its old limits from a rounded copy`() = runBlocking {
        val old = retiredScale("builtin-2")
        store(old, rubricOn(old, "r1") to listOf("builtin-2-21", "builtin-2-27", "builtin-2-46"))
        val before = shown("r1")
        assertEquals(mapOf("mid" to "3,1", "edge" to "3,7", "low" to "5,6"), gradesOf("r1"))
        deleteLosing(old, "r1")
        roundTheCopyOf("r1")

        assertSameLimits(old, restore("r1").scale)

        assertEquals(before, shown("r1"))
    }

    /** Such a rubric keeps no copy of the scale: only the id says which limits it had. */
    @Test
    fun `The old IHK scale comes back with its old limits for a rubric with own levels`() = runBlocking {
        val old = retiredScale("builtin-2")
        val custom = LevelMode.Custom(persistentListOf(CustomLevel("good", "Good", 0.5), CustomLevel("weak", "Weak", 0.0)))
        store(old, rubricOn(old, "r1", custom) to listOf("good", "good", "weak"))
        val before = shown("r1")
        assertEquals("2,9", gradesOf("r1")["mid"], "75 % is a 2,8 on the IHK scale that is shipped now")
        deleteLosing(old, "r1")
        assertTrue(storedRubric("r1").deletedScaleLevels.isEmpty())

        assertSameLimits(old, restore("r1").scale)

        assertEquals(before, shown("r1"))
    }

    private fun assertSameLimits(expected: GradeScale, actual: GradeScale) {
        assertEquals(expected.id, actual.id)
        assertEquals(expected.gradeScaleName, actual.gradeScaleName)
        assertEquals(expected.sortedGrades.map { it.uuid to it.percentage }, actual.sortedGrades.map { it.uuid to it.percentage })
    }

    @Test
    fun `A scale whose copy cannot be written stays, with all results`() = runBlocking {
        store(ownScale, rubricOn(ownScale, "r1") to listOf("g1", "g2", "g4"))
        val before = results("r1")
        failsToWriteRubrics = true

        assertTrue(delete(ownScale).isNone())

        assertEquals(before, results("r1"))
    }

    /** As versions before this one wrote it: whole percents, the lowest level from 0 %. */
    private suspend fun roundTheCopyOf(rubricId: String) {
        val rubric = storedRubric(rubricId)
        val lowest = rubric.deletedScaleLevels.last()
        val rounded = rubric.deletedScaleLevels
            .map { it.copy(startPercent = if (it == lowest) 0.0 else (it.startPercent * 100).roundToInt() / 100.0) }
            .toPersistentList()
        assertTrue(rounded.isNotEmpty())
        assertTrue(koin.get<RubricDao>().upsertRubric(rubric.copy(deletedScaleLevels = rounded)).isSome())
        koin.get<GetRubricsUseCase>()().first { rubrics -> rubrics.any { it.id == rubricId && it.deletedScaleLevels == rounded } }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val DIRECTORY = "gradingscale.db.dir"
    }
}
