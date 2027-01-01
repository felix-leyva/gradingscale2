package de.felixlf.gradingscale2.entities.sync.transport

import arrow.core.left
import arrow.core.right
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlin.test.Test
import kotlin.test.assertEquals

class ServerAnswersTest {
    private fun json(text: String) = Json.parseToJsonElement(text)

    @Test
    fun metaIsReadForThisDeviceOnly() {
        val meta = json(
            """{"epoch":2,"lastWrite":1800000000009,"acks":{
              "laptop":{"seq":9,"batch":"l","at":5,"epoch":2},
              "phone":{"seq":4,"batch":"p","at":7,"epoch":1}},"terms":{"v":3,"at":8}}""",
        )

        assertEquals(
            ServerMeta(
                epoch = 2,
                lastWrite = 1_800_000_000_009,
                ack = SyncAck(seq = 4, batch = "p", at = 7, epoch = 1),
                devices = persistentListOf(),
                acceptedTerms = 3,
            ).right(),
            ServerAnswers.meta(meta, "phone"),
        )
        assertEquals(null, ServerAnswers.meta(meta, "tablet").getOrNull()?.ack)
    }

    @Test
    fun anAccountWithoutWritesHasNoMetaAndAnAckCanBeWithoutABatch() {
        assertEquals(ServerMeta(null, null, null, persistentListOf(), null).right(), ServerAnswers.meta(JsonNull, "phone"))
        assertEquals(
            SyncAck(seq = 2, batch = null, at = 7, epoch = null),
            ServerAnswers.meta(json("""{"acks":{"phone":{"seq":2,"at":7}}}"""), "phone").getOrNull()?.ack,
        )
    }

    /** The teacher is asked again then, and what else `meta` says still counts. */
    @Test
    fun aDamagedAcceptanceOfTheTermsIsNoneAndSpoilsNothing() {
        val noVersion = listOf("1", "\"1\"", "[1]", "{}", "null", """{"at":5}""")
        val badVersions = listOf("\"1\"", "1.5", "true", """{"a":1}""").map { """{"v":$it}""" }
        (noVersion + badVersions).forEach { terms ->
            val meta = ServerAnswers.meta(json("""{"epoch":2,"terms":$terms}"""), "phone").getOrNull()

            assertEquals(2, meta?.epoch, terms)
            assertEquals(null, meta?.acceptedTerms, terms)
        }
        assertEquals(1, ServerAnswers.meta(json("""{"terms":{"v":1}}"""), "phone").getOrNull()?.acceptedTerms)
    }

    @Test
    fun pushingIsOnUnlessTheConfigSaysFalse() {
        val open = ServerSyncConfig(pushEnabled = true, minWriteSchema = null, minReadSchema = null)

        assertEquals(open.right(), ServerAnswers.config(JsonNull))
        assertEquals(open.right(), ServerAnswers.config(json("""{"pushEnabled":true}""")))
        assertEquals(
            ServerSyncConfig(pushEnabled = false, minWriteSchema = 2, minReadSchema = 1).right(),
            ServerAnswers.config(json("""{"pushEnabled":false,"minWriteSchema":2,"minReadSchema":1}""")),
        )
    }

    @Test
    fun theDeletionMarkerIsItsTime() {
        assertEquals(false.right(), ServerAnswers.isAccountDeleting(JsonNull))
        assertEquals(false.right(), ServerAnswers.isAccountDeleting(json("{}")))
        assertEquals(true.right(), ServerAnswers.isAccountDeleting(json("""{"deleting":1}""")))
    }

    @Test
    fun aWrongShapeIsABadAnswer() {
        val bad = TransportError.BadAnswer.left()

        assertEquals(bad, ServerAnswers.meta(json("[1]"), "phone"))
        assertEquals(bad, ServerAnswers.meta(json("""{"epoch":"one"}"""), "phone"))
        assertEquals(bad, ServerAnswers.meta(json("""{"acks":{"phone":{"at":7}}}"""), "phone"))
        assertEquals(bad, ServerAnswers.config(json("1")))
        assertEquals(bad, ServerAnswers.isAccountDeleting(json("true")))
    }
}
