package de.felixlf.gradingscale2.examples

import app.cash.sqldelight.db.SqlDriver
import de.felixlf.gradingscale2.DatabaseSchemaInitializer
import de.felixlf.gradingscale2.core.usecases.di.usecasesModule
import de.felixlf.gradingscale2.dbModule
import de.felixlf.gradingscale2.entities.daos.RubricDao
import de.felixlf.gradingscale2.entities.examples.BundledExampleRubric
import de.felixlf.gradingscale2.entities.examples.ExampleRubricId
import de.felixlf.gradingscale2.entities.examples.ResourceBundledExampleRubric
import de.felixlf.gradingscale2.entities.examples.ShippedExamples
import de.felixlf.gradingscale2.entities.examples.UntouchedExample
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.sync.SyncBase
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.usecases.GetAllGradeScalesUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.HasOnlyUntouchedExampleUseCase
import de.felixlf.gradingscale2.entities.util.AppLanguage
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.entities.util.GradeScaleGenerator
import de.felixlf.gradingscale2.entities.util.ResourceGradeScaleGenerator
import de.felixlf.gradingscale2.entities.util.RetiredGradeScales
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.koin.core.Koin
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The example (#395) is compared as a whole, so what the database or the sync format makes of the shipped file must be equal
 * to it: else each new device would count it as work of the teacher.
 */
class StoredExampleTest {
    private object TestDispatchers : DispatcherProvider {
        override val main: CoroutineDispatcher = Dispatchers.Default
        override val immediate: CoroutineDispatcher = Dispatchers.Default
        override val io: CoroutineDispatcher = Dispatchers.IO
    }

    /** A new install in [language], with the real files, seeding and database. */
    private fun newInstall(language: String, block: suspend Koin.() -> Unit) {
        val directory = Files.createTempDirectory("stored-example").toFile()
        val previousDirectory: String? = System.getProperty(DIRECTORY)
        System.setProperty(DIRECTORY, directory.absolutePath)
        val examples = ResourceBundledExampleRubric({ language }, TestDispatchers)
        val platform = module {
            single<DispatcherProvider> { TestDispatchers }
            single<GradeScaleGenerator> { ResourceGradeScaleGenerator(get()) }
            single<RetiredGradeScales> { ResourceGradeScaleGenerator(get()) }
            single<BundledExampleRubric> { examples }
            single<ShippedExamples> { examples }
        }
        val koin = koinApplication { modules(dbModule, usecasesModule, platform) }.koin
        try {
            runBlocking {
                koin.get<DatabaseSchemaInitializer>().initSchema()
                // The first look at the scales is what seeds.
                koin.get<GetAllGradeScalesUseCase>()().first { it.isNotEmpty() }
                koin.block()
            }
        } finally {
            koin.get<SqlDriver>().close()
            // Its modules are the app's own and would keep their instances for the next test.
            koin.close()
            previousDirectory?.let { System.setProperty(DIRECTORY, it) } ?: System.clearProperty(DIRECTORY)
            directory.deleteRecursively()
        }
    }

    private suspend fun Koin.storedExample(): Rubric = get<RubricDao>().getRubrics().first().single()

    private suspend fun Koin.untouched() = UntouchedExample(get<ShippedExamples>().all())

    @Test
    fun `the example of each language is untouched when it is read back`() {
        val names = listOf("de", "en", "es").map { language ->
            var name = ""
            newInstall(language) {
                val stored = storedExample()
                assertEquals(ExampleRubricId.PREINSTALLED, stored.id)
                assertTrue(untouched().isUntouched(stored), language)
                assertTrue(get<HasOnlyUntouchedExampleUseCase>()(), language)
                name = stored.name
            }
            name
        }
        assertEquals(3, names.toSet().size, "each install has its own language: $names")
    }

    @Test
    fun `it is untouched after a way through the account`() = listOf("de", "en", "es").forEach { language ->
        newInstall(language) {
            val sent = SyncItem.Rubric(storedExample(), sortKey = 1)
            val received = assertIs<SyncItem.Rubric>(SyncBase.read(sent.key, assertNotNull(SyncBase.of(sent))).getOrNull())

            assertNull(received.sourceShareId)
            assertTrue(untouched().isUntouched(received.rubric), language)
        }
    }

    @Test
    fun `a stored change of one text is the teacher's`() = newInstall("de") {
        val stored = storedExample()
        val first = stored.descriptors.first()
        val changed = stored.copy(descriptors = stored.descriptors.set(0, first.copy(text = first.text + ".")))

        assertTrue(get<RubricDao>().upsertRubric(changed).isSome())

        assertFalse(untouched().isUntouched(storedExample()))
    }

    private companion object {
        const val DIRECTORY = "gradingscale.db.dir"
    }
}
