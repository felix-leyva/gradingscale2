package de.felixlf.gradingscale2.entities.sync.store

import arrow.core.raise.catch
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

internal object NoticeBodyJson {
    private val json = Json { ignoreUnknownKeys = true }

    fun write(body: NoticeBody): String = json.encodeToString(NoticeBody.serializer(), body)

    /** Null if the text is damaged. */
    fun read(text: String): NoticeBody? =
        catch({ json.decodeFromString(NoticeBody.serializer(), text) }) { _: SerializationException -> null }
}
