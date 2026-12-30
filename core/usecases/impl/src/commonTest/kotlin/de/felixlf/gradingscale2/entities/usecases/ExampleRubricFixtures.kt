package de.felixlf.gradingscale2.entities.usecases

import arrow.core.None
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.examples.BundledExampleRubric
import de.felixlf.gradingscale2.entities.examples.ExampleRubric
import de.felixlf.gradingscale2.entities.repositories.FakeRubricDao
import de.felixlf.gradingscale2.entities.repositories.FakeRubricStateHolder
import de.felixlf.gradingscale2.entities.repositories.RepositoryScopeFactory
import de.felixlf.gradingscale2.entities.repositories.RubricRepository
import de.felixlf.gradingscale2.entities.repositories.RubricRepositoryImpl
import de.felixlf.gradingscale2.entities.usecases.account.FakeLocalDataDao
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

internal object ExampleRubricFixtures {
    val example = ExampleRubric(
        order = 1,
        name = "Oral presentation",
        levels = persistentListOf(ExampleRubric.Level("Good", 50), ExampleRubric.Level("Not yet", 0)),
        criteria = persistentListOf(ExampleRubric.Criterion("Speaking", 100, persistentListOf("Clear", "Hard to hear"))),
    )

    fun rubricRepository(
        state: FakeRubricStateHolder,
        scope: CoroutineScope = CoroutineScope(Dispatchers.Unconfined),
    ): RubricRepository = RubricRepositoryImpl(FakeRubricDao(state), RepositoryScopeFactory { scope })

    /** For tests of the scales alone: an app without an example. */
    fun noExample(localData: LocalDataDao = FakeLocalDataDao()): ExampleRubricSeeder = ExampleRubricSeeder(
        bundledExampleRubric = BundledExampleRubric { None },
        localDataDao = localData,
        rubricRepository = rubricRepository(FakeRubricStateHolder()),
    )
}
