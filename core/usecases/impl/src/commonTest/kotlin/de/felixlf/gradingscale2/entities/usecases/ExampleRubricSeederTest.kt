package de.felixlf.gradingscale2.entities.usecases

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.examples.BundledExample
import de.felixlf.gradingscale2.entities.examples.BundledExampleRubric
import de.felixlf.gradingscale2.entities.examples.ExampleRubricId
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.repositories.FakeGradeScaleRepository
import de.felixlf.gradingscale2.entities.repositories.FakeRubricStateHolder
import de.felixlf.gradingscale2.entities.repositories.RubricRepository
import de.felixlf.gradingscale2.entities.usecases.account.FakeLocalDataDao
import de.felixlf.gradingscale2.entities.util.GradeScaleGenerator
import de.felixlf.gradingscale2.entities.util.MockGradeScalesGenerator
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Through [BuiltInGradeScaleSeederImpl], because "a new install" is its knowledge. */
class ExampleRubricSeederTest {
    private val rubricState = FakeRubricStateHolder()
    private val scales = FakeGradeScaleRepository()
    private val localData = FakeLocalDataDao()
    private val shipped = MockGradeScalesGenerator(size = 2)
    private var bundled: Option<BundledExample> = Some(BundledExample(gradeScaleId = "1", rubric = ExampleRubricFixtures.example))

    private val storedRubrics get() = rubricState.snapshot.value.rubrics
    private val storedScaleIds get() = scales.gradeScales.replayCache.single().map { it.id }

    private fun TestScope.seeder(
        rubrics: RubricRepository = ExampleRubricFixtures.rubricRepository(rubricState, backgroundScope),
        generator: GradeScaleGenerator = shipped,
    ) = BuiltInGradeScaleSeederImpl(
        gradeScaleRepository = scales,
        generator = generator,
        exampleRubricSeeder = ExampleRubricSeeder(BundledExampleRubric { bundled }, localData, rubrics),
    )

    @Test
    fun `a new install gets the example on its scale and the scales`() = runTest {
        assertTrue(seeder().createOnce())

        val expected = ExampleRubricFixtures.example.toRubric(ExampleRubricId.PREINSTALLED, "1").getOrNull()
        assertEquals(listOf(expected), storedRubrics.toList<Rubric?>())
        assertEquals(shipped.gradeScales.map { it.id }, storedScaleIds)
    }

    @Test
    fun `an existing install gets nothing`() = runTest {
        scales.builtInScalesCreated = true

        assertTrue(seeder().createOnce())

        assertTrue(storedRubrics.isEmpty())
        assertTrue(scales.createCalls.isEmpty())
    }

    @Test
    fun `a teacher with data of the replaced app gets the scales only`() = runTest {
        localData.isOldDataUnimported = true

        assertTrue(seeder().createOnce())

        assertTrue(storedRubrics.isEmpty())
        assertEquals(3, storedScaleIds.size)
    }

    @Test
    fun `it is no new install while nobody can tell whether there is old data`() = runTest {
        localData.oldDataFails = true

        assertTrue(seeder().createOnce())

        assertTrue(storedRubrics.isEmpty())
        assertEquals(3, storedScaleIds.size)
    }

    @Test
    fun `a stored rubric keeps the example away`() = runTest {
        val rubrics = ExampleRubricFixtures.rubricRepository(rubricState, backgroundScope)
        val own = ExampleRubricFixtures.example.toRubric("own", "1").getOrNull()!!
        rubrics.upsertRubric(own)

        assertTrue(seeder(rubrics).createOnce())

        assertEquals(listOf("own"), storedRubrics.map { it.id })
    }

    @Test
    fun `rubrics that cannot be read keep the example away and not the scales`() = runTest {
        val readable = ExampleRubricFixtures.rubricRepository(rubricState, backgroundScope)
        val silent = object : RubricRepository by readable {
            override val rubrics = MutableSharedFlow<ImmutableList<Rubric>>()
        }

        assertTrue(seeder(silent).createOnce())

        assertTrue(storedRubrics.isEmpty())
        assertEquals(3, storedScaleIds.size)
    }

    @Test
    fun `without the wanted scale the example is on the first one`() = runTest {
        bundled = Some(BundledExample(gradeScaleId = "gone", rubric = ExampleRubricFixtures.example))

        seeder().createOnce()

        assertEquals(listOf("0"), storedRubrics.map { it.gradeScaleId })
    }

    @Test
    fun `without any scale there is no example`() = runTest {
        val noScales = object : GradeScaleGenerator {
            override suspend fun getGradeScales() = persistentListOf<Nothing>()
        }

        assertTrue(seeder(generator = noScales).createOnce())

        assertTrue(storedRubrics.isEmpty())
    }

    @Test
    fun `an app without a readable example gets the scales`() = runTest {
        bundled = None

        assertTrue(seeder().createOnce())

        assertTrue(storedRubrics.isEmpty())
        assertEquals(3, storedScaleIds.size)
    }

    @Test
    fun `an example that cannot be stored does not hold the scales back`() = runTest {
        rubricState.shouldFail = true

        assertTrue(seeder().createOnce())

        assertTrue(storedRubrics.isEmpty())
        assertEquals(3, storedScaleIds.size)
    }

    @Test
    fun `a stop between both writes gives one example`() = runTest {
        scales.createFails = true
        assertFalse(seeder().createOnce())
        assertEquals(1, storedRubrics.size)

        scales.createFails = false
        assertTrue(seeder().createOnce())

        assertEquals(listOf(ExampleRubricId.PREINSTALLED), storedRubrics.map { it.id })
        assertEquals(3, storedScaleIds.size)
    }

    /** Accepted (#350): the scales are what says that the install is no longer new. */
    @Test
    fun `an example deleted before the scales could be stored comes back once`() = runTest {
        val rubrics = ExampleRubricFixtures.rubricRepository(rubricState, backgroundScope)
        scales.createFails = true
        seeder(rubrics).createOnce()
        rubrics.deleteRubric(ExampleRubricId.PREINSTALLED)
        scales.createFails = false

        seeder(rubrics).createOnce()
        assertEquals(1, storedRubrics.size)

        rubrics.deleteRubric(ExampleRubricId.PREINSTALLED)
        seeder(rubrics).createOnce()
        assertTrue(storedRubrics.isEmpty())
    }

    @Test
    fun `a deleted example stays deleted`() = runTest {
        val rubrics = ExampleRubricFixtures.rubricRepository(rubricState, backgroundScope)
        seeder(rubrics).createOnce()
        rubrics.deleteRubric(ExampleRubricId.PREINSTALLED)

        assertTrue(seeder(rubrics).createOnce())

        assertTrue(storedRubrics.isEmpty())
    }

    @Test
    fun `two collectors at once get one example`() = runTest {
        val seeder = seeder()

        val results = List(2) { async { seeder.createOnce() } }.awaitAll()

        assertEquals(listOf(true, true), results)
        assertEquals(1, storedRubrics.size)
        assertEquals(1, scales.createCalls.size)
    }
}
