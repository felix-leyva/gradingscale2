package de.felixlf.gradingscale2.entities.sync.transport

import arrow.core.getOrElse
import arrow.core.right
import de.felixlf.gradingscale2.entities.sync.device.AccountDevice
import de.felixlf.gradingscale2.entities.sync.device.DeviceKind
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class AccountDeviceAnswersTest {
    private val laptop = AccountDevice("laptop", "Mac", DeviceKind.Computer, lastSeen = 5)
    private val laptopEntry = """"laptop":{"name":"Mac","kind":"computer","lastSeen":5}"""

    private fun meta(text: String) = ServerAnswers.meta(Json.parseToJsonElement(text), "phone")

    private fun devices(entries: String, acks: String = "{}"): List<AccountDevice> =
        meta("""{"devices":$entries,"acks":$acks}""").getOrElse { error("$it") }.devices

    private fun assertReadBesideTheLaptop(expected: AccountDevice?, entry: String, acks: String = "{}") =
        assertEquals(listOfNotNull(expected, laptop), devices("""{"other":$entry,$laptopEntry}""", acks), entry)

    @Test
    fun allDevicesWithAnEntryAreReadAlsoTheOwn() {
        val phone = AccountDevice("phone", "Pixel 8", DeviceKind.Phone, lastSeen = 7)

        assertEquals(listOf(phone, laptop), devices("""{"phone":{"name":"Pixel 8","kind":"phone","lastSeen":7},$laptopEntry}"""))
    }

    @Test
    fun anAccountWithoutEntriesHasNoDevices() {
        assertEquals(true, ServerAnswers.meta(JsonNull, "phone").getOrNull()?.devices?.isEmpty())
        assertEquals(true, meta("""{"epoch":1}""").getOrNull()?.devices?.isEmpty())
        assertEquals(emptyList(), devices("null"))
    }

    @Test
    fun whatIsMissingOrUnknownInAnEntryIsNull() {
        val bare = AccountDevice("other", name = null, kind = null, lastSeen = 3)

        assertReadBesideTheLaptop(bare, """{"lastSeen":3}""")
        assertReadBesideTheLaptop(bare, """{"name":" ","kind":"watch","lastSeen":3}""")
        assertReadBesideTheLaptop(bare, """{"name":1,"kind":{},"lastSeen":3}""")
        assertReadBesideTheLaptop(bare.copy(kind = DeviceKind.Tablet), """{"kind":"tablet","lastSeen":3,"later":{"a":1}}""")
    }

    @Test
    fun anUnreadableEntryIsLeftOutAndStopsNothing() {
        listOf("\"text\"", "1", "[1]", "{}", """{"name":"A"}""", """{"name":"A","lastSeen":"soon"}""", """{"lastSeen":{}}""").forEach {
            assertReadBesideTheLaptop(null, it)
        }
        listOf("\"text\"", "[1]").forEach { devices ->
            val expected = ServerMeta(epoch = 1, lastWrite = 2, ack = null, devices = persistentListOf(), acceptedTerms = null)
            assertEquals(expected.right(), meta("""{"epoch":1,"lastWrite":2,"devices":$devices}"""))
        }
    }

    @Test
    fun aDeviceWasLastSeenAtItsEntryOrAtItsLaterUpload() {
        val other = AccountDevice("other", name = null, kind = null, lastSeen = 30)
        val entry = """{"lastSeen":30}"""

        assertReadBesideTheLaptop(other, entry, """{"other":{"seq":1,"at":29},"third":{"seq":1,"at":99}}""")
        assertReadBesideTheLaptop(other.copy(lastSeen = 31), entry, """{"other":{"seq":1,"at":31}}""")
        assertReadBesideTheLaptop(other.copy(lastSeen = 31), """{"lastSeen":"soon"}""", """{"other":{"seq":1,"at":31}}""")
        listOf("1", """{"at":"soon"}""", "{}").forEach { ack -> assertReadBesideTheLaptop(other, entry, """{"other":$ack}""") }
    }

    @Test
    fun anAckWithoutAnEntryIsNoDevice() {
        assertEquals(listOf(laptop), devices("{$laptopEntry}", """{"gone":{"seq":1,"at":99}}"""))
    }

    @Test
    fun theNameOfADeviceIsNotPrinted() {
        val meta = meta("{\"devices\":{$laptopEntry}}").getOrNull()

        assertEquals("Mac", meta?.devices?.single()?.name)
        assertFalse("Mac" in meta.toString())
    }
}
