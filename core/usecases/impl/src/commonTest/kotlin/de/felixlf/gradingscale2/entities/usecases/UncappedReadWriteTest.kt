package de.felixlf.gradingscale2.entities.usecases

import arrow.core.Either
import arrow.core.None
import de.felixlf.gradingscale2.entities.daos.CriterionGradeDao
import de.felixlf.gradingscale2.entities.daos.GradeScaleDao
import de.felixlf.gradingscale2.entities.daos.RubricDao
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.remote.GradeDTO
import de.felixlf.gradingscale2.entities.models.remote.GradeScaleDTO
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.repositories.CriterionGradeRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.FakeCriterionGradeDao
import de.felixlf.gradingscale2.entities.repositories.FakeRubricDao
import de.felixlf.gradingscale2.entities.repositories.FakeRubricSnapshot
import de.felixlf.gradingscale2.entities.repositories.FakeRubricStateHolder
import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.GradesRepositoryImpl
import de.felixlf.gradingscale2.entities.repositories.MockGradeScaleDao
import de.felixlf.gradingscale2.entities.repositories.MockGradesDao
import de.felixlf.gradingscale2.entities.repositories.ReadCap
import de.felixlf.gradingscale2.entities.repositories.RepositoryScopeFactory
import de.felixlf.gradingscale2.entities.repositories.RubricRepositoryImpl
import de.felixlf.gradingscale2.entities.usecases.rubric.DuplicateRubricUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.rubric.SaveEditedRubricUseCaseImpl
import de.felixlf.gradingscale2.entities.usecases.rubric.UpsertRubricUseCaseImpl
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Repositories retry a failing read for ever, so every write that is based on a read has to give up by itself (#152).
 * The reads fail at the DAO, behind the real repositories, so that the retry is part of what is tested.
 */
class UncappedReadWriteTest {

    private val storedScale = GradeScale(
        id = "scale",
        gradeScaleName = "Scale",
        totalPoints = 10.0,
        grades = persistentListOf(
            Grade(namedGrade = "A", percentage = 0.9, idOfGradeScale = "scale", nameOfScale = "Scale", uuid = "a"),
        ),
    )
    private val scaleDao = MockGradeScaleDao(persistentListOf(storedScale))
    private val gradesDao = MockGradesDao()

    private val unreadableScaleDao = object : GradeScaleDao by scaleDao {
        override fun getGradeScales(): Flow<ImmutableList<GradeScale>> = failingRead()
    }

    private val rubric = Rubric(
        id = "r-1",
        name = "Oral exam",
        gradeScaleId = "scale",
        criteria = persistentListOf(Criterion("c1", "Speaking", 0.5), Criterion("c2", "Listening", 0.5)),
    )
    private val storedGrade = CriterionGrade("ev-1", "s1", "c2", levelKey = "a")
    private val storedSnapshot = FakeRubricSnapshot(rubrics = persistentListOf(rubric), grades = persistentListOf(storedGrade))
    private val rubricState = FakeRubricStateHolder().apply { snapshot.value = storedSnapshot }

    private val unreadableRubricDao = object : RubricDao by FakeRubricDao(rubricState) {
        override fun getRubricById(id: String): Flow<Rubric?> = failingRead()
    }

    private val unreadableGradeDao = object : CriterionGradeDao by FakeCriterionGradeDao(rubricState) {
        override fun getGradesForCriteria(criterionIds: Collection<String>): Flow<ImmutableList<CriterionGrade>> = failingRead()
    }

    private fun <T> failingRead(): Flow<T> = flow { error("database is broken") }

    private fun TestScope.scaleRepository(dao: GradeScaleDao) = GradeScaleRepositoryImpl(dao, backgroundScope)

    private fun TestScope.rubricRepository(dao: RubricDao) = RubricRepositoryImpl(dao, RepositoryScopeFactory { backgroundScope })

    private fun TestScope.insertGrade(dao: GradeScaleDao) = InsertGradeUseCaseImpl(GradesRepositoryImpl(gradesDao), scaleRepository(dao))

    private fun TestScope.saveEditedRubric(
        rubricDao: RubricDao = FakeRubricDao(rubricState),
        gradeDao: CriterionGradeDao = FakeCriterionGradeDao(rubricState),
        scales: GradeScaleDao = scaleDao,
    ): SaveEditedRubricUseCaseImpl {
        val repository = rubricRepository(rubricDao)
        val upsertRubric = UpsertRubricUseCaseImpl(repository) { "new" }
        return SaveEditedRubricUseCaseImpl(repository, CriterionGradeRepositoryImpl(gradeDao), upsertRubric, scaleRepository(scales))
    }

    private fun TestScope.assertGaveUpAfterOneCap() = assertEquals(ReadCap.TIMEOUT_MILLIS, testScheduler.currentTime)

    @Test
    fun insertGrade_answers_whenReadsFail() = runTest {
        val result = insertGrade(unreadableScaleDao)("scale", 0.5, "B")

        assertEquals(Either.Left(InsertGradeUseCaseError.ErrorInsertingGrade), result)
        assertGaveUpAfterOneCap()
        assertNull(gradesDao.lastUpsertedGrade)
    }

    @Test
    fun insertGrade_waitsUpToTheCap() = runTest {
        val slowDao = object : GradeScaleDao by scaleDao {
            override fun getGradeScales(): Flow<ImmutableList<GradeScale>> = flow {
                delay(ReadCap.TIMEOUT_MILLIS - 1)
                emit(persistentListOf(storedScale))
            }
        }

        val result = insertGrade(slowDao)("scale", 0.5, "B")

        assertEquals(Either.Right(Unit), result)
        assertEquals("B", gradesDao.lastUpsertedGrade?.namedGrade)
    }

    @Test
    fun updateGradeScale_answers_whenReadsFail() = runTest {
        val result = UpdateGradeScaleUseCaseImpl(scaleRepository(unreadableScaleDao))("Renamed", "scale", "A")

        assertEquals(None, result)
        assertGaveUpAfterOneCap()
        assertEquals(listOf(storedScale), scaleDao.gradeScales.value)
    }

    /** An unreadable list read as "no names" would store a second "Scale". */
    @Test
    fun importGradeScale_answers_whenReadsFail() = runTest {
        val remote = GradeScaleDTO(gradeScaleName = "Scale", country = "Germany", grades = listOf(GradeDTO("A", 0.9)))

        val result = ImportRemoteGradeScaleIntoDbUseCaseImpl(scaleRepository(unreadableScaleDao))(remote)

        assertEquals(None, result)
        assertGaveUpAfterOneCap()
        assertEquals(listOf(storedScale), scaleDao.gradeScales.value)
    }

    @Test
    fun duplicateRubric_answers_whenReadsFail() = runTest {
        val duplicate = DuplicateRubricUseCaseImpl(rubricRepository(unreadableRubricDao)) { "new" }

        val result = duplicate("r-1", "Copy")

        assertEquals(None, result)
        assertGaveUpAfterOneCap()
        assertEquals(storedSnapshot, rubricState.snapshot.value)
    }

    @Test
    fun saveEditedRubric_writesNothing_whenTheRubricCannotBeRead() = runTest {
        val result = saveEditedRubric(rubricDao = unreadableRubricDao)(rubric, withoutListening(), persistentListOf())

        assertEquals(None, result)
        assertGaveUpAfterOneCap()
        assertEquals(storedSnapshot, rubricState.snapshot.value)
    }

    @Test
    fun saveEditedRubric_prunesNothing_whenTheGradesCannotBeRead() = runTest {
        val result = saveEditedRubric(gradeDao = unreadableGradeDao)(rubric, withoutListening(), persistentListOf())

        assertEquals(None, result)
        assertGaveUpAfterOneCap()
        assertEquals(storedSnapshot, rubricState.snapshot.value)
    }

    @Test
    fun saveEditedRubric_saves_whenTheUnreadableGradesAreNotNeeded() = runTest {
        val renamed = rubric.copy(name = "Renamed")

        val result = saveEditedRubric(gradeDao = unreadableGradeDao)(rubric, renamed, persistentListOf())

        assertTrue(result.isSome())
        assertEquals(0L, testScheduler.currentTime)
        assertEquals(listOf(renamed), rubricState.snapshot.value.rubrics)
        assertEquals(listOf(storedGrade), rubricState.snapshot.value.grades)
    }

    /** The scales only tell which texts are old, so a save does not depend on them. */
    @Test
    fun saveEditedRubric_savesAndKeepsAChangeFromElsewhere_whenTheScalesCannotBeRead() = runTest {
        rubricState.snapshot.value = storedSnapshot.copy(rubrics = persistentListOf(rubric.copy(subject = "Added elsewhere")))

        val result = saveEditedRubric(scales = unreadableScaleDao)(rubric, rubric.copy(name = "Renamed"), persistentListOf())

        assertTrue(result.isSome())
        assertGaveUpAfterOneCap()
        assertEquals(listOf(rubric.copy(name = "Renamed", subject = "Added elsewhere")), rubricState.snapshot.value.rubrics)
    }

    private fun withoutListening() = rubric.copy(criteria = persistentListOf(Criterion("c1", "Speaking", 1.0)))
}
