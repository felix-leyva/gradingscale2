package de.felixlf.gradingscale2.network.sync

import arrow.core.right
import de.felixlf.gradingscale2.sync.fake.FakeAccountService
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

/** The rules allow no deleting in pieces, so one request has to take the largest account. */
class LargeAccountDeletionEmulatorTest {
    @Test
    fun tenThousandRowsGoInOneRequest() = syncContract({ EmulatorSyncTestServer.create() }) {
        server.write(path("rows"), JsonObject((1..ROWS).associate { "students~s$it" to studentRow("s$it") }))
        assertEquals(ROWS, server.read(path("rows")).jsonObject.size)
        val deletion = server.deletion(FakeAccountService.signedIn(UID))
        assertEquals(Unit.right(), deletion.mark(UID))
        val requestsBefore = server.requestCount

        assertEquals(Unit.right(), deletion.deleteData(UID))

        assertEquals(1, server.requestCount - requestsBefore)
        assertEquals(JsonNull, server.read(path("")))
    }

    private fun studentRow(id: String) = buildJsonObject {
        put("c", "students")
        put("s", 1)
        put("rev", 1)
        put("updatedAt", 1)
        put("by", "phone")
        putJsonObject("v") {
            put("id", id)
            put("name", PUPIL_NAME)
            put("sortKey", 1)
        }
    }

    private companion object {
        const val ROWS = 10_000
    }
}
