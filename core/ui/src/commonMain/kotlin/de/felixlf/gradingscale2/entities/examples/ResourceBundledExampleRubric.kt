package de.felixlf.gradingscale2.entities.examples

import arrow.core.Option
import arrow.core.flatMap
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.entities.util.AppLanguage
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.ExperimentalResourceApi

/** Reads the file that holds the example in every language of the app, in the shape it also has on the server. */
class ResourceBundledExampleRubric(
    private val appLanguage: AppLanguage,
    private val dispatcherProvider: DispatcherProvider,
) : BundledExampleRubric {
    override suspend fun load(): Option<BundledExample> = Option.catch {
        withContext(dispatcherProvider.io) { examplesByLanguage()[appLanguage()] }
    }.flatMap { Option.fromNullable(it) }

    @OptIn(ExperimentalResourceApi::class)
    private suspend fun examplesByLanguage(): Map<String, BundledExample> =
        Json.decodeFromString(Res.readBytes("files/example_rubric.json").decodeToString())
}
