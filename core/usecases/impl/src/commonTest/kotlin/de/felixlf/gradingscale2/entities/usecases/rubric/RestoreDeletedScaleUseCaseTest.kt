package de.felixlf.gradingscale2.entities.usecases.rubric

import app.cash.turbine.test
import arrow.core.Either
import arrow.core.left
import de.felixlf.gradingscale2.entities.daos.CriterionGradeDao
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.repositories.CriterionGradeRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.FakeCriterionGradeDao
import de.felixlf.gradingscale2.entities.repositories.FakeGradeScaleRepository
import de.felixlf.gradingscale2.entities.repositories.FakeRubricDao
import de.felixlf.gradingscale2.entities.repositories.FakeRubricSnapshot
import de.felixlf.gradingscale2.entities.repositories.FakeRubricStateHolder
import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepository
import de.felixlf.gradingscale2.entities.repositories.RepositoryScopeFactory
import de.felixlf.gradingscale2.entities.repositories.RubricRepositoryImpl
import de.felixlf.gradingscale2.entities.rubric.RestorableScale
import de.felixlf.gradingscale2.entities.util.GradeScaleGenerator
import de.felixlf.gradingscale2.entities.util.RetiredGradeScales
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Restoring a scale, and whether it is offered: both read the same. */
class RestoreDeletedScaleUseCaseTest {
    private val scaleRepository = FakeGradeScaleRepository()
    private val rubricState = FakeRubricStateHolder()
    private var generator = GradeScaleGenerator {
        listOf(scale("builtin-1", "Other", "o" to 0.5), scale("builtin-3", "NDS", "n1" to 0.625, "n2" to 0.0))
    }

    private var retiredScales = RetiredGradeScales {
        listOf(scale("builtin-0", "Primary", "p1" to 0.4), scale("builtin-2", "Old", "e1" to 0.625, "e2" to 0.05))
    }

    private val copy = persistentListOf(CustomLevel("g1", "1", 0.625), CustomLevel("g2", "2", 0.0))
    private val rubric = rubric("r", "own").copy(deletedScaleLevels = copy)

    private fun GradeScaleGenerator(read: suspend () -> List<GradeScale>) = object : GradeScaleGenerator {
        override suspend fun getGradeScales(): List<GradeScale> = read()
    }

    private fun scale(id: String, name: String, vararg grades: Pair<String, Double>) = GradeScale(
        id = id,
        gradeScaleName = name,
        totalPoints = 10.0,
        grades = persistentListOf<Grade>().addAll(grades.map { (uuid, percentage) -> Grade(uuid, percentage, id, name, uuid) }),
    )

    private fun rubric(id: String, scaleId: String) = Rubric(
        id = id,
        name = "Rubric $id",
        gradeScaleId = scaleId,
        criteria = persistentListOf(Criterion("c-$id", "Content", 1.0)),
    )

    private fun store(vararg rubrics: Rubric, grades: ImmutableList<CriterionGrade> = persistentListOf()) {
        rubricState.snapshot.value = FakeRubricSnapshot(
            rubrics = persistentListOf<Rubric>().addAll(rubrics.toList()),
            evaluations = persistentListOf<Evaluation>(),
            grades = grades,
        )
    }

    private fun TestScope.reader(gradeDao: CriterionGradeDao = FakeCriterionGradeDao(rubricState)) = DeletedScaleSourcesReader(
        RubricRepositoryImpl(FakeRubricDao(rubricState), RepositoryScopeFactory { backgroundScope }),
        CriterionGradeRepositoryImpl(gradeDao),
        generator,
        retiredScales,
    )

    private suspend fun TestScope.restore(
        rubricId: String = "r",
        repository: GradeScaleRepository = scaleRepository,
        reader: DeletedScaleSourcesReader = reader(),
    ): Either<RestoreScaleError, RestorableScale> = RestoreDeletedScaleUseCaseImpl(reader, repository)(rubricId, "Restored (Essay)")

    private fun TestScope.canRestore(rubricId: String = "r"): Flow<Boolean> =
        CanRestoreDeletedScaleUseCaseImpl(reader(), scaleRepository)(rubricId)

    private suspend fun storedScales(): List<GradeScale> = scaleRepository.gradeScales.first()

    @Test
    fun `the scale is stored again with its old ids`() = runTest {
        val other = scale("other", "Other", "x" to 0.5)
        scaleRepository.addGradeScale(other)
        store(rubric("first", "other"), rubric)

        val restored = assertNotNull(restore().getOrNull())

        assertEquals(true, restored.isExact)
        assertEquals("own", restored.scale.id)
        assertEquals("Restored (Essay)", restored.scale.gradeScaleName)
        assertEquals(copy.toList(), restored.scale.grades.map { CustomLevel(it.uuid, it.namedGrade, it.percentage) })
        assertEquals(listOf(other, restored.scale), storedScales())
    }

    @Test
    fun `a taken name gets the next free number`() = runTest {
        scaleRepository.addGradeScale(scale("a", "Restored (Essay) (2)"))
        scaleRepository.addGradeScale(scale("b", "Restored (Essay)"))
        store(rubric)

        val restored = assertNotNull(restore().getOrNull()).scale

        assertEquals("Restored (Essay) (3)", restored.gradeScaleName)
        assertEquals(setOf("Restored (Essay) (3)"), restored.grades.map { it.nameOfScale }.toSet())
    }

    @Test
    fun `a shipped scale keeps its name and values`() = runTest {
        store(rubric("r", "builtin-3"))

        assertEquals(RestorableScale(scale("builtin-3", "NDS", "n1" to 0.625, "n2" to 0.0), isExact = false), restore().getOrNull())
    }

    @Test
    fun `a scale that is not shipped any more comes back like a shipped one`() = runTest {
        val old = scale("builtin-2", "Old", "e1" to 0.625, "e2" to 0.05)
        store(rubric("r", "builtin-2"))
        assertEquals(true, canRestore().first())
        assertEquals(RestorableScale(old, isExact = false), restore().getOrNull())

        scaleRepository.reset()
        val roundedCopy = persistentListOf(CustomLevel("e1", "e1", 0.63), CustomLevel("e2", "e2", 0.0))
        store(rubric("r", "builtin-2").copy(deletedScaleLevels = roundedCopy))
        assertEquals(RestorableScale(old, isExact = false), restore().getOrNull())
    }

    @Test
    fun `nothing is overwritten`() = runTest {
        store(rubric)
        val stored = scale("own", "Mine", "g1" to 0.9)
        scaleRepository.addGradeScale(stored)
        assertEquals(RestoreScaleError.ScaleExists.left(), restore())
        assertEquals(listOf(stored), storedScales())

        scaleRepository.reset()
        val withTakenGrade = scale("other", "Other", "g2" to 0.9)
        scaleRepository.addGradeScale(withTakenGrade)
        assertEquals(RestoreScaleError.ScaleExists.left(), restore())
        assertEquals(listOf(withTakenGrade), storedScales())

        scaleRepository.reset()
        scaleRepository.damagedIds = setOf("own")
        assertEquals(RestoreScaleError.ScaleExists.left(), restore())
        assertEquals(emptyList(), storedScales())
    }

    @Test
    fun `without a rubric or a source there is nothing to restore`() = runTest {
        store(rubric("r", "own"), rubric("s", "other").copy(deletedScaleLevels = copy))
        assertEquals(RestoreScaleError.NothingToRestore.left(), restore())
        assertEquals(RestoreScaleError.NothingToRestore.left(), restore(rubricId = "gone"))
        assertEquals(emptyList(), storedScales())
    }

    /** The copy of another rubric is of an earlier scale with the same id: with it these grades would mean something else. */
    @Test
    fun `the levels of the given grades count`() = runTest {
        val sibling = rubric("s", "own").copy(deletedScaleLevels = copy)
        val gradesOfOthers = persistentListOf(CriterionGrade("e", "ana", "c-s", "g9"))
        store(rubric("r", "own"), sibling, grades = gradesOfOthers.add(CriterionGrade("e", "ana", "c-r", "g2")))
        assertEquals(true, canRestore().first())

        store(rubric("r", "own"), sibling, grades = gradesOfOthers.add(CriterionGrade("e", "ana", "c-r", "g9")))
        assertEquals(false, canRestore().first())
        assertEquals(RestoreScaleError.NothingToRestore.left(), restore())
    }

    @Test
    fun `a rubric with own levels gets the scale from another rubric`() = runTest {
        val custom = rubric("r", "own").copy(levelMode = LevelMode.Custom(persistentListOf(CustomLevel("L1", "All", 0.0))))
        val grades = persistentListOf(CriterionGrade("e", "ana", "c-r", "L1"))
        store(custom, rubric("s", "own").copy(deletedScaleLevels = copy), grades = grades)

        assertEquals("own", restore().getOrNull()?.scale?.id)
    }

    @Test
    fun `a failed write is told apart`() = runTest {
        store(rubric)
        scaleRepository.shouldFail = true
        assertEquals(RestoreScaleError.WriteFailed.left(), restore())
    }

    @Test
    fun `nothing is written when something cannot be read`() = runTest {
        store(rubric)
        val silentGrades = object : CriterionGradeDao by FakeCriterionGradeDao(rubricState) {
            override fun getGradesForCriteria(criterionIds: Collection<String>): Flow<ImmutableList<CriterionGrade>> = MutableSharedFlow()
        }
        assertEquals(RestoreScaleError.ReadFailed.left(), restore(reader = reader(silentGrades)))

        val silentScales = object : GradeScaleRepository by scaleRepository {
            override val gradeScales: SharedFlow<ImmutableList<GradeScale>> = MutableSharedFlow()
        }
        assertEquals(RestoreScaleError.ReadFailed.left(), restore(repository = silentScales))

        generator = GradeScaleGenerator { error("No resources") }
        assertEquals(RestoreScaleError.ReadFailed.left(), restore())

        generator = GradeScaleGenerator { emptyList() }
        retiredScales = RetiredGradeScales { error("No resources") }
        assertEquals(RestoreScaleError.ReadFailed.left(), restore())
        assertEquals(emptyList(), storedScales())
    }

    @Test
    fun `it is offered only while the scale is gone`() = runTest {
        store(rubric("a", "other"), rubric)
        val stored = scale("own", "Mine", "g1" to 0.9)
        scaleRepository.addGradeScale(scale("other", "Other"))
        scaleRepository.addGradeScale(stored)

        canRestore().test {
            assertEquals(false, awaitItem())
            scaleRepository.deleteGradeScale("own")
            assertEquals(true, awaitItem())
            restore()
            assertEquals(false, awaitItem())
        }
        assertEquals(false, canRestore("a").first())
        assertEquals(false, canRestore("gone").first())
    }

    /** The resources may come back; until then nothing is offered. */
    @Test
    fun `shipped scales are read again after a failure`() = runTest {
        var reads = 0
        generator = GradeScaleGenerator { if (reads++ == 0) error("Not yet") else emptyList() }
        store(rubric)

        assertEquals(true, flow { emit(canRestore().first()) }.first())
        assertEquals(2, reads)
    }

    @Test
    fun `retired scales are read again after a failure`() = runTest {
        var reads = 0
        retiredScales = RetiredGradeScales { if (reads++ == 0) error("Not yet") else listOf(scale("builtin-2", "Old", "e1" to 0.625)) }
        store(rubric("r", "builtin-2"))

        assertEquals("Old", restore().getOrNull()?.scale?.gradeScaleName)
        assertEquals(2, reads)
    }
}
