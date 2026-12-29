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

    private suspend fun SharedContractSession.personReport(id: ShareId, field: String) =
        server.read("shared/v1/personReports/${id.value}/$VISITOR/$field")

    @Test
    fun aPersonIsReportedByTheCodeOfTheItem_besideAReportOfTheItem() = contract {
        val id = publishedByTeacher()
        val by = checkNotNull(codeOf(TEACHER))

        assertEquals(ReportReceipt.Sent.right(), visitor.report(id, ReportReason.Other))
        assertEquals(ReportReceipt.Sent.right(), visitor.reportPerson(id, by, ReportReason.Offensive))
        assertEquals(ReportReceipt.AlreadyReported.right(), visitor.reportPerson(id, by, ReportReason.Person))

        assertEquals(JsonPrimitive(by.value), personReport(id, "by"))
        assertEquals(JsonPrimitive("offensive"), personReport(id, "reason"))
        assertNotNull((personReport(id, "at") as? JsonPrimitive)?.longOrNull)
        assertEquals(JsonPrimitive("other"), reason(id))
    }

    @Test
    fun aPersonIsReportedAsTheAnonymousSession() = contract {
        val id = publishedByTeacher()
        val by = checkNotNull(codeOf(TEACHER))

        assertEquals(ReportReceipt.Sent.right(), device(SharingTestAccounts.expired()).reportPerson(id, by, ReportReason.Other))

        assertEquals(true, exists("personReports/${id.value}/$VISITOR"))
    }

    @Test
    fun thePersonBehindAnItemWhichIsGoneIsNotFound() = contract {
        val id = publishedByTeacher()
        teacher.remove(id)

        assertEquals(SharingError.NotFound.left(), visitor.reportPerson(id, checkNotNull(codeOf(TEACHER)), ReportReason.Other))
        assertEquals(false, exists("personReports/${id.value}"))
    }

    @Test
    fun theItemOfSomeoneElseUnderTheSameIdIsNotReported() = contract {
        val share = share()
        teacher.published(share)
        val seen = checkNotNull(codeOf(TEACHER))
        teacher.remove(share.id)
        colleague.published(share)

        assertEquals(SharingError.NotFound.left(), visitor.reportPerson(share.id, seen, ReportReason.Other))
        assertEquals(false, exists("personReports/${share.id.value}"))
        val present = checkNotNull(codeOf(COLLEAGUE))
        assertEquals(ReportReceipt.Sent.right(), visitor.reportPerson(share.id, present, ReportReason.Other))
    }

    @Test
    fun aReportOfAPersonWhoseAnswerIsLostCanBeSentAgain() = contract {
        val id = publishedByTeacher()
        val by = checkNotNull(codeOf(TEACHER))
        server.faults.losesNextPatchAnswer = true

        assertEquals(SharingError.Unreachable.left(), visitor.reportPerson(id, by, ReportReason.Other))
        server.faults.failsReadsOf = "meta/by"
        assertEquals(SharingError.Unreachable.left(), visitor.reportPerson(id, by, ReportReason.Other))
        server.faults.failsReadsOf = null
        assertEquals(ReportReceipt.AlreadyReported.right(), visitor.reportPerson(id, by, ReportReason.Other))
    }
}
