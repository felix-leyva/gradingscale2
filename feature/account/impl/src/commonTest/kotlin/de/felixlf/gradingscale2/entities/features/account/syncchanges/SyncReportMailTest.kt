package de.felixlf.gradingscale2.entities.features.account.syncchanges

import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import kotlin.test.Test
import kotlin.test.assertEquals

class SyncReportMailTest {
    @Test
    fun theMailSaysTheKindOfDataTheCodeAndTheVersion_andNothingElse() {
        val uri = SyncReportMail.uri("app@example.com", SyncCollectionType.CriterionGrades, "RULES_DENIED", "42")

        assertEquals(
            "mailto:app@example.com?subject=Grading%20Scale%3A%20a%20change%20was%20not%20uploaded" +
                "&body=Kind%20of%20data%3A%20criterionGrades%0D%0AError%3A%20RULES_DENIED%0D%0AApp%20version%3A%2042",
            uri,
        )
    }

    @Test
    fun anythingThatCouldEndTheAddressOrAParameterIsEncoded() {
        val uri = SyncReportMail.uri("app@example.com", SyncCollectionType.Rubrics, "a&b=c d?#é", "1")

        assertEquals("a%26b%3Dc%20d%3F%23%C3%A9", uri.substringAfter("Error%3A%20").substringBefore("%0D%0A"))
    }
}
