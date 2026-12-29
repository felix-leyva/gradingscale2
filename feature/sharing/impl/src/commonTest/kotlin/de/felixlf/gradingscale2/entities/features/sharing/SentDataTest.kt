package de.felixlf.gradingscale2.entities.features.sharing

import de.felixlf.gradingscale2.entities.sharing.SharedRequests
import de.felixlf.gradingscale2.entities.sharing.Sharer
import de.felixlf.gradingscale2.entities.sharing.SharerCode
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The acceptance criterion on the bytes which leave the device, not on the objects they are made from. */
class SentDataTest {
    private val sharer = SharerCode.random()

    private suspend fun ShareTestRun.sentRequest(edit: (ShareDetails) -> ShareDetails): JsonObject {
        val sut = openWindow()
        sut.edit(edit)
        sut.submit()
        val prepared = SharedRequests.prepare(catalog.published.single()).getOrNull()!!
        return SharedRequests.publish(prepared, uid = "uid", waitsForReview = false, Sharer(sharer, isNew = true), rulesVersion = 1)
    }

    private fun JsonObject.item(): JsonObject = entries.single { it.key.startsWith("items/") }.value.jsonObject

    private fun JsonElement.strings(): List<String> = when (this) {
        is JsonObject -> values.flatMap { it.strings() }
        is JsonPrimitive -> listOf(content)
        is JsonArray -> flatMap { it.strings() }
    }

    private fun JsonObject.everyString(): String {
        val payload = Json.parseToJsonElement(item().getValue("payload").jsonPrimitive.content)
        return (strings() + payload.strings()).joinToString("\n")
    }

    @Test
    fun request_hasNoAuthor_andNothingLocalWhichWasReplaced() = runTest {
        val run = ShareTestRun(this)
        val request = run.sentRequest { it.copy(name = "Oral exam", subject = "Spanish") }
        advanceUntilIdle()

        val meta = request.item().getValue("meta").jsonObject
        assertEquals(setOf("country", "name", "by", "subject", "criteriaCount", "levelCount"), meta.keys)
        assertEquals(sharer.value, meta.getValue("by").jsonPrimitive.content)
        assertEquals(setOf("v", "at"), request.getValue("terms/uid").jsonObject.keys)
        val sent = request.everyString()
        assertFalse("9b, Ms Muster" in sent, sent)
        assertFalse("Anna" in sent, sent)
        assertFalse("old text" in sent, sent)
        assertTrue("Rich vocabulary" in sent)
        // The scale goes with the rubric under its own name; the form says so.
        assertTrue("Class 9b grades" in sent)
    }

    @Test
    fun request_hasNoDescriptorText_whenTurnedOff() = runTest {
        val run = ShareTestRun(this)
        val request = run.sentRequest { it.copy(name = "Oral exam", includeDescriptors = false) }
        advanceUntilIdle()

        assertFalse("Rich vocabulary" in request.everyString())
    }

    @Test
    fun payload_holdsTheRubricAndItsScaleAndNothingElse() = runTest {
        val run = ShareTestRun(this)
        val request = run.sentRequest { it }
        advanceUntilIdle()

        val payload = Json.parseToJsonElement(request.item().getValue("payload").jsonPrimitive.content).jsonObject
        assertEquals(setOf("rubricId", "rubric", "gradeScale", "gradeScaleShareId"), payload.keys)
        assertEquals(JsonNull, payload["gradeScaleShareId"])
        assertEquals(
            setOf("name", "subject", "gradeScaleId", "levelMode", "levels", "criteria", "descriptors", "isDraft"),
            payload.getValue("rubric").jsonObject.keys,
        )
        assertEquals(setOf("id", "name", "totalPoints", "grades"), payload.getValue("gradeScale").jsonObject.keys)
    }
}
