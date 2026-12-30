package de.felixlf.gradingscale2.network.api

import arrow.core.Either
import arrow.core.raise.Raise
import arrow.core.raise.catch
import arrow.core.raise.either
import arrow.core.raise.ensure
import de.felixlf.gradingscale2.entities.examples.ExampleRubric
import de.felixlf.gradingscale2.entities.models.remote.RemoteError
import de.felixlf.gradingscale2.entities.network.BaseUrlProvider
import de.felixlf.gradingscale2.entities.network.ExampleRubricApi
import de.felixlf.gradingscale2.network.di.gradingScaleJson
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.appendPathSegments
import io.ktor.http.isSuccess
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/** Reads `/exampleRubrics/v1`. Another format gets a node beside `v1`, so that older apps keep theirs. */
internal class ExampleRubricApiImpl(
    private val httpClient: HttpClient,
    private val baseUrlProvider: BaseUrlProvider,
) : ExampleRubricApi {

    override suspend fun rubrics(language: String): Either<RemoteError, ImmutableList<ExampleRubric>> = either {
        val response = safeCall { requestExamples(language) }
        ensure(response.status.isSuccess()) { RemoteError(response.status.value, response.status.description) }

        when (val body = safeCall { gradingScaleJson.parseToJsonElement(response.bodyAsText()) }) {
            // What the server says about a node that nobody has written.
            JsonNull -> persistentListOf()
            else -> usableRubrics(safeCall { body.jsonObject })
        }
    }

    private suspend fun requestExamples(language: String): HttpResponse =
        httpClient.get(baseUrlProvider.baseApiUrl.trimEnd('/')) {
            url { appendPathSegments("exampleRubrics", "v1", "$language.json") }
        }

    /** An entry that this version cannot use is left out, so it never hides the others. */
    private fun usableRubrics(examples: JsonObject): ImmutableList<ExampleRubric> = examples.entries
        .sortedBy { (id, _) -> id }
        .mapNotNull { (id, entry) -> usableRubricOrNull(id, entry) }
        .sortedBy { it.order }
        .toImmutableList()

    private fun usableRubricOrNull(id: String, entry: JsonElement): ExampleRubric? =
        Either.catch { gradingScaleJson.decodeFromJsonElement(ExampleRubric.serializer(), entry) }
            .getOrNull()
            ?.takeIf { it.toRubric(id, gradeScaleId = "").isSome() }

    private inline fun <T> Raise<RemoteError>.safeCall(block: () -> T): T =
        catch({ block() }) { error -> raise(RemoteError(0, error.message ?: error::class.simpleName ?: "Unknown error")) }
}
