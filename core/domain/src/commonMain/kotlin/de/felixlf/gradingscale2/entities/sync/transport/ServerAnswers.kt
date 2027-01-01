package de.felixlf.gradingscale2.entities.sync.transport

import arrow.core.Either
import arrow.core.raise.catch
import arrow.core.raise.either
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

/** Reads the server's JSON answers, the same way for every transport. A missing node is `null`. */
object ServerAnswers {
    fun meta(answer: JsonElement, deviceId: String): Either<TransportError, ServerMeta> = read(answer) { meta ->
        ServerMeta(
            epoch = meta?.value("epoch")?.let(::number),
            lastWrite = meta?.value("lastWrite")?.let(::number),
            ack = meta?.value("acks")?.jsonObject?.value(deviceId)?.jsonObject?.let(::ack),
            devices = AccountDeviceAnswers.of(meta),
            acceptedTerms = acceptedTerms(meta),
        )
    }

    /** `pushEnabled` is on unless it says `false`, as the server rule reads it. */
    fun config(answer: JsonElement): Either<TransportError, ServerSyncConfig> = read(answer) { config ->
        ServerSyncConfig(
            pushEnabled = config?.value("pushEnabled")?.jsonPrimitive?.booleanOrNull != false,
            minWriteSchema = config?.value("minWriteSchema")?.jsonPrimitive?.intOrNull,
            minReadSchema = config?.value("minReadSchema")?.jsonPrimitive?.intOrNull,
        )
    }

    fun isAccountDeleting(answer: JsonElement): Either<TransportError, Boolean> = read(answer) { state ->
        state?.value("deleting") != null
    }

    private fun ack(ack: JsonObject) = SyncAck(
        seq = number(ack.getValue("seq")),
        batch = ack.value("batch")?.jsonPrimitive?.content,
        at = number(ack.getValue("at")),
        epoch = ack.value("epoch")?.let(::number),
    )

    /** Never a [TransportError.BadAnswer]: a damaged record only means that the teacher is asked again. */
    private fun acceptedTerms(meta: JsonObject?): Int? {
        val version = (meta?.get("terms") as? JsonObject)?.get("v") as? JsonPrimitive
        return version?.takeUnless { it.isString }?.intOrNull
    }

    private fun number(value: JsonElement): Long = value.jsonPrimitive.long

    private fun JsonObject.value(name: String): JsonElement? = get(name)?.takeUnless { it is JsonNull }

    /** The accessors throw for a wrong shape. */
    private fun <T> read(answer: JsonElement, value: (JsonObject?) -> T): Either<TransportError, T> = either {
        catch({ value(if (answer is JsonNull) null else answer.jsonObject) }) { e: Throwable ->
            if (e !is IllegalArgumentException && e !is NoSuchElementException) throw e
            raise(TransportError.BadAnswer)
        }
    }
}
