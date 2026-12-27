package de.felixlf.gradingscale2.entities.sharing

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * `sharing/v1/` holds what the payloads of version 1 look like, formatted for reading. Shares stay on the server, so a
 * released version's files never change. A new version gets a new folder.
 */
class SharedGoldenFilesTest {

    private fun golden(name: String): String = assertNotNull(javaClass.getResource("/sharing/v1/$name.json"), name).readText()

    private fun check(name: String, content: SharedContent) {
        val file = golden(name)

        assertEquals(Json.parseToJsonElement(file), Json.parseToJsonElement(SharedPayloadCodec.encode(content)), name)
        assertEquals(content, SharedPayloadCodec.decode(content.type, file), name)
    }

    @Test
    fun each_payload_reads_and_writes_as_its_file() {
        check("gradeScales", SharingFixtures.scaleContent)
        check("rubrics", SharingFixtures.rubricContent)
        check("rubrics-one-per-grade", SharingFixtures.onePerGradeContent)
    }
}
