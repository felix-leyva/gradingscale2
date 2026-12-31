package de.felixlf.gradingscale2.entities.usecases.rubric

import de.felixlf.gradingscale2.entities.examples.BundledExample
import de.felixlf.gradingscale2.entities.examples.ExampleRubricId
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.repositories.FakeRubricStateHolder
import de.felixlf.gradingscale2.entities.repositories.RubricRepository
import de.felixlf.gradingscale2.entities.usecases.ExampleRubricFixtures
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HasOnlyUntouchedExampleUseCaseTest {
    private val german = ExampleRubricFixtures.example.copy(name = "Präsentation")
    private var shipped = persistentListOf(BundledExample("1", ExampleRubricFixtures.example), BundledExample("2", german))
    private val installed = copyAs(ExampleRubricId.PREINSTALLED)

    private fun copyAs(id: String) = checkNotNull(german.toRubric(id, "2").getOrNull())

    private suspend fun TestScope.isOnlyExample(vararg stored: Rubric): Boolean {
        val rubrics = ExampleRubricFixtures.rubricRepository(FakeRubricStateHolder(), backgroundScope)
        stored.forEach { assertTrue(rubrics.upsertRubric(it).isSome()) }
        return isOnlyExample(rubrics)
    }

    private suspend fun isOnlyExample(rubrics: RubricRepository) = HasOnlyUntouchedExampleUseCaseImpl(rubrics) { shipped }()

    @Test
    fun `the example of a new install in any language`() = runTest {
        assertTrue(isOnlyExample(installed))
    }

    @Test
    fun `no readable rubric is not the example`() = runTest {
        assertFalse(isOnlyExample())
    }

    @Test
    fun `an edited example is the teacher's`() = runTest {
        assertFalse(isOnlyExample(installed.copy(name = "Referat")))
    }

    @Test
    fun `another rubric beside the example is the teacher's`() = runTest {
        assertFalse(isOnlyExample(copyAs("own"), installed))
        assertFalse(isOnlyExample(installed, copyAs("own")))
    }

    @Test
    fun `an imported copy is the teacher's`() = runTest {
        assertFalse(isOnlyExample(copyAs("example-1")))
    }

    @Test
    fun `nobody can tell without the file of the app`() = runTest {
        shipped = persistentListOf()

        assertFalse(isOnlyExample(installed))
    }

    @Test
    fun `nobody can tell while the rubrics cannot be read`() = runTest {
        val readable = ExampleRubricFixtures.rubricRepository(FakeRubricStateHolder(), backgroundScope)
        val silent = object : RubricRepository by readable {
            override val rubrics = MutableSharedFlow<ImmutableList<Rubric>>()
        }

        assertFalse(isOnlyExample(silent))
    }
}
