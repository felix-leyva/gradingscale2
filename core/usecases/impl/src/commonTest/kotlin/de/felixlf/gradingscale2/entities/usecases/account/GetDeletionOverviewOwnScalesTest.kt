package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.None
import arrow.core.Some
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.repositories.FakeGradeScaleRepository
import de.felixlf.gradingscale2.entities.repositories.GradeScaleRepository
import de.felixlf.gradingscale2.entities.util.GradeScaleGenerator
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** Which grade scales a removal names: those that do not come back with the next installation. */
@OptIn(ExperimentalCoroutinesApi::class)
class GetDeletionOverviewOwnScalesTest {
    private val germany = scale("builtin-0", "Germany")
    private val austria = scale("builtin-1", "Austria")
    private val shipped = listOf(germany, austria)

    private val repository = FakeGradeScaleRepository()
    private val generator = object : GradeScaleGenerator {
        var fails = false

        override suspend fun getGradeScales(): List<GradeScale> = if (fails) error("No resources") else shipped
    }

    private suspend fun ownScales(source: GradeScaleRepository = repository) =
        GetDeletionOverviewUseCaseImpl(FakeLocalDataDao(), OwnScalesCounter(source, generator))("teacher").map { it.ownScales }

    private fun store(vararg scales: GradeScale) = scales.forEach(repository::addGradeScale)

    @Test
    fun `untouched shipped scales are not the teacher's own, in whatever order`() = runTest {
        store(austria, germany.copy(grades = germany.grades.reversed().toPersistentList()))

        assertEquals(Some(0), ownScales())
    }

    @Test
    fun `a change of the name, the points or a grade makes a shipped scale the teacher's own`() = runTest {
        val first = germany.grades.first()
        val changed = listOf(
            germany.copy(gradeScaleName = "My Germany"),
            germany.copy(totalPoints = 20.0),
            germany.withGrades(first.copy(namedGrade = "1+")),
            germany.withGrades(first.copy(percentage = 0.95)),
            germany.withGrades(first.copy(uuid = "another")),
            germany.copy(grades = germany.grades.removingAt(1)),
            germany.copy(grades = germany.grades.adding(first.copy(uuid = "added", percentage = 0.1))),
        )

        val counts = changed.map { scale ->
            repository.reset()
            store(scale, austria)
            ownScales()
        }

        assertEquals(List(changed.size) { Some(1) }, counts)
    }

    @Test
    fun `made, changed and damaged scales count, a deleted shipped scale does not`() = runTest {
        // The copy has the content of a shipped scale, but not its id.
        store(scale("own", "Mine"), germany.copy(id = "copy"), austria.copy(totalPoints = 30.0))
        repository.damagedIds = setOf("damaged")

        assertEquals(Some(4), ownScales())
        store(germany)
        assertEquals(Some(4), ownScales())
    }

    @Test
    fun `a shipped scale which cannot be read counts`() = runTest {
        store(austria)
        repository.damagedIds = setOf(germany.id)

        assertEquals(Some(1), ownScales())
    }

    @Test
    fun `nothing is offered if the stored or the shipped scales cannot be read`() = runTest {
        store(scale("own", "Mine"))
        repository.storedIdsReadFails = true
        assertEquals(None, ownScales())

        repository.storedIdsReadFails = false
        generator.fails = true
        assertEquals(None, ownScales())
    }

    @Test
    fun `a database which does not answer is given up after three seconds`() = runTest {
        store(germany)

        assertEquals(None, ownScales(answering(MutableSharedFlow())))
        assertEquals(3.seconds.inWholeMilliseconds, currentTime)
    }

    @Test
    fun `an answer just in time is counted`() = runTest {
        store(germany)

        assertEquals(Some(0), ownScales(answering(late(persistentListOf(germany)))))
    }

    private fun TestScope.late(scales: ImmutableList<GradeScale>): SharedFlow<ImmutableList<GradeScale>> = flow {
        delay(3.seconds - 1.milliseconds)
        emit(scales)
    }.shareIn(backgroundScope, SharingStarted.WhileSubscribed())

    private fun answering(flow: SharedFlow<ImmutableList<GradeScale>>): GradeScaleRepository =
        object : GradeScaleRepository by repository {
            override val gradeScales: SharedFlow<ImmutableList<GradeScale>> = flow
        }

    private fun scale(id: String, name: String) = GradeScale(
        id = id,
        gradeScaleName = name,
        totalPoints = 10.0,
        grades = persistentListOf("1" to 0.9, "2" to 0.5, "3" to 0.0).map { (grade, percentage) ->
            Grade(grade, percentage, idOfGradeScale = id, nameOfScale = name, uuid = "$id-$grade")
        }.toPersistentList(),
    )

    private fun GradeScale.withGrades(first: Grade) = copy(grades = grades.replacingAt(0, first))
}
