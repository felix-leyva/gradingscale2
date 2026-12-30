package de.felixlf.gradingscale2.entities.features.sharing

import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.report_already
import de.felixlf.gradingscale2.core.ui.resources.report_failed
import de.felixlf.gradingscale2.core.ui.resources.report_sent
import de.felixlf.gradingscale2.entities.sharing.ReportReason
import de.felixlf.gradingscale2.entities.sharing.ReportReceipt
import de.felixlf.gradingscale2.entities.sharing.SharerCode
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.entities.usecases.ShowTextSnackbarUseCase
import de.felixlf.gradingscale2.uicomponents.uitext.ComposeUiText
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.jetbrains.compose.resources.StringResource
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class ReportUIModelTest {
    private val catalog = FakeSharedCatalog()
    private val snackbars = mutableListOf<Any>()
    private val id = OwnShares.first.id
    private val by = checkNotNull(SharerCode.parseOrNull("CCCCCCCCCCCCCCCCCCCCCC"))
    private val item = ReportSubject.Item(id)

    private fun TestScope.window() = ReportUIModelImpl(
        scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        calls = SharingCalls(
            catalog = catalog,
            showSnackbar = ShowTextSnackbarUseCase { message, _ -> snackbars += message },
            scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        ),
    )

    private fun ReportUIModelImpl.send(reason: ReportReason, subject: ReportSubject = item) {
        sendCommand(ReportCommand.Select(reason))
        sendCommand(ReportCommand.Send(subject))
    }

    private fun texts(message: StringResource): List<Any> = listOf(ComposeUiText(message, persistentListOf()))

    @Test
    fun withoutAReason_nothingIsSent() = runTest {
        val sut = window()
        sut.sendCommand(ReportCommand.Send(item))

        assertEquals(emptyList(), catalog.reports)
        assertEquals(false, sut.uiState.value.canSend)
    }

    @Test
    fun theLastChosenReasonIsSent_once_andConfirmed() = runTest {
        val sut = window()
        sut.sendCommand(ReportCommand.Select(ReportReason.Other))
        sut.send(ReportReason.Person)
        sut.sendCommand(ReportCommand.Send(item))

        assertEquals(listOf(id to ReportReason.Person), catalog.reports)
        assertEquals(true, sut.uiState.value.isSent)
        assertEquals(texts(Res.string.report_sent), snackbars)
    }

    @Test
    fun aSecondReportIsNotCalledSent() = runTest {
        catalog.receipt = ReportReceipt.AlreadyReported
        window().send(ReportReason.Other)

        assertEquals(texts(Res.string.report_already), snackbars)
    }

    @Test
    fun aFailureStaysInTheWindow_andAnotherReasonClearsIt() = runTest {
        catalog.failure = SharingError.Unreachable
        val sut = window()
        sut.send(ReportReason.Other)

        assertEquals(ReportUIState(ReportReason.Other, error = SharingError.Unreachable), sut.uiState.value)
        assertEquals(emptyList(), snackbars)
        sut.sendCommand(ReportCommand.Select(ReportReason.Offensive))
        assertEquals(ReportUIState(ReportReason.Offensive), sut.uiState.value)
    }

    @Test
    fun aReportWhoseWindowIsClosed_saysThatItArrivedOrNot() = runTest {
        val gate = CompletableDeferred<Unit>()
        catalog.gate = gate
        val arrives = window()
        arrives.send(ReportReason.Other)
        arrives.sendCommand(ReportCommand.Leave)
        gate.complete(Unit)
        assertEquals(texts(Res.string.report_sent), snackbars)

        snackbars.clear()
        val failing = CompletableDeferred<Unit>()
        catalog.gate = failing
        catalog.failure = SharingError.Unreachable
        val fails = window()
        fails.send(ReportReason.Other)
        fails.sendCommand(ReportCommand.Leave)
        failing.complete(Unit)

        assertEquals(texts(Res.string.report_failed), snackbars)
    }

    @Test
    fun aPersonIsReportedWithTheirCode_andNotTheItem_withTheSameReceipts() = runTest {
        val person = ReportSubject.Person(id, by)
        window().send(ReportReason.Person, person)
        catalog.receipt = ReportReceipt.AlreadyReported
        window().send(ReportReason.Other, person)

        assertEquals(listOf(Triple(id, by, ReportReason.Person), Triple(id, by, ReportReason.Other)), catalog.personReports)
        assertEquals(emptyList(), catalog.reports)
        assertEquals(texts(Res.string.report_sent) + texts(Res.string.report_already), snackbars)
    }

    @Test
    fun aFailedReportOfAPersonStaysInTheWindow() = runTest {
        catalog.failure = SharingError.Unreachable
        val sut = window()

        sut.send(ReportReason.Person, ReportSubject.Person(id, by))

        assertEquals(ReportUIState(ReportReason.Person, error = SharingError.Unreachable), sut.uiState.value)
        assertEquals(emptyList(), snackbars)
    }
}
