package de.felixlf.gradingscale2.network.sharing

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.sharing.ReportReason
import de.felixlf.gradingscale2.entities.sharing.ReportReceipt
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.network.sharing.SharedContractSession.Companion.share
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** "Report". Run against the fake and against the emulator with the real rules. */
abstract class SharedReportContract {
    protected abstract suspend fun newServer(): SharedTestServer

    private fun contract(test: suspend SharedContractSession.() -> Unit) = sharedContract(::newServer, test)

    private suspend fun SharedContractSession.publishedByTeacher(): ShareId = share().also { teacher.published(it) }.id

    private suspend fun SharedContractSession.reason(id: ShareId) = server.read("shared/v1/reports/${id.value}/$VISITOR/reason")

    @Test
    fun aReportIsStoredWithItsReasonAndTheServersTime() = contract {
        val id = publishedByTeacher()

        assertEquals(ReportReceipt.Sent.right(), visitor.report(id, ReportReason.Person))

        assertEquals(JsonPrimitive("person"), reason(id))
        val at = server.read("shared/v1/reports/${id.value}/$VISITOR/at") as? JsonPrimitive
        assertNotNull(at?.longOrNull)
    }

    @Test
    fun aSecondReportOfTheSameVersionIsNotStored() = contract {
        val id = publishedByTeacher()
        visitor.report(id, ReportReason.Other)

        assertEquals(ReportReceipt.AlreadyReported.right(), visitor.report(id, ReportReason.Person))
        assertEquals(JsonPrimitive("other"), reason(id))
    }

    @Test
    fun aNewerItemUnderTheSameIdCanBeReportedAgain() = contract {
        val id = publishedByTeacher()
        visitor.report(id, ReportReason.Other)
        // As if the report were older than the item.
        server.write("shared/v1/reports/${id.value}/$VISITOR/at", JsonPrimitive(1))

        assertEquals(ReportReceipt.Sent.right(), visitor.report(id, ReportReason.Offensive))
        assertEquals(JsonPrimitive("offensive"), reason(id))
    }

    @Test
    fun anyoneReportsAsTheAnonymousSession() = contract {
        val signedIn = publishedByTeacher()
        allowPublish(TEACHER)
        val expired = publishedByTeacher()

        assertEquals(ReportReceipt.Sent.right(), colleague.report(signedIn, ReportReason.Other))
        assertEquals(ReportReceipt.Sent.right(), device(SharingTestAccounts.expired()).report(expired, ReportReason.Other))

        assertEquals(true, exists("reports/${signedIn.value}/$VISITOR"))
        assertEquals(false, exists("reports/${signedIn.value}/$COLLEAGUE"))
        assertEquals(true, exists("reports/${expired.value}/$VISITOR"))
    }

    @Test
    fun reportsNeedNeitherSharingSwitchedOnNorAnEarlierSession() = contract {
        val id = publishedByTeacher()
        switch("enabled", on = false)
        switch("anonymousEnabled", on = false)
        val newInstallation = device(SharingTestAccounts.signedOut(), SharingTestTokens(VISITOR, hasToken = false))

        assertEquals(ReportReceipt.Sent.right(), newInstallation.report(id, ReportReason.Other))
    }

    @Test
    fun anItemWhichIsGoneIsNotFound() = contract {
        val id = publishedByTeacher()
        teacher.remove(id)

        assertEquals(SharingError.NotFound.left(), visitor.report(id, ReportReason.Other))
    }

    @Test
    fun aReportWhoseAnswerIsLostCanBeSentAgain() = contract {
        val id = publishedByTeacher()
        server.faults.losesNextPatchAnswer = true

        assertEquals(SharingError.Unreachable.left(), visitor.report(id, ReportReason.Other))
        assertEquals(ReportReceipt.AlreadyReported.right(), visitor.report(id, ReportReason.Other))
    }

    @Test
    fun aReportWhichNeverArrivesIsUnreachable() = contract {
        val id = publishedByTeacher()
        server.faults.dropsNextPatch = true

        assertEquals(SharingError.Unreachable.left(), visitor.report(id, ReportReason.Other))
        assertEquals(false, exists("reports/${id.value}/$VISITOR"))
        assertEquals(ReportReceipt.Sent.right(), visitor.report(id, ReportReason.Other))
    }
}
