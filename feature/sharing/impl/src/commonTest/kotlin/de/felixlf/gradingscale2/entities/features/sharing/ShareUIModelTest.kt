package de.felixlf.gradingscale2.entities.features.sharing

import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.share_snackbar_failed
import de.felixlf.gradingscale2.core.ui.resources.share_snackbar_online
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.sharing.NewShare
import de.felixlf.gradingscale2.entities.sharing.ShareMeta
import de.felixlf.gradingscale2.entities.sharing.SharedContent
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.feature.sharing.api.ShareTarget
import de.felixlf.gradingscale2.uicomponents.uitext.ComposeUiText
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ShareUIModelTest {
    private val rubricForm = ShareDetails(name = ShareFixtures.rubric.name, country = "DE", subject = "Spanish with Anna")

    @Test
    fun form_isPreFilledFromTheItem_andTheAuthorIsNot() = runTest {
        val form = ShareTestRun(this).openWindow().form

        assertEquals(rubricForm, form.details)
        assertEquals("", form.details.sharedBy)
        assertTrue(form.details.includeDescriptors)
        assertTrue(form.canSubmit)
    }

    @Test
    fun form_withoutACountryOrAName_cannotBeSent() = runTest {
        val run = ShareTestRun(this)
        val sut = run.openWindow(defaultCountry = null)

        assertFalse(sut.form.canSubmit)
        sut.submit()
        sut.edit { it.copy(country = "AT", name = "  ") }

        assertFalse(sut.form.canSubmit)
        sut.submit()
        assertEquals(emptyList(), run.catalog.published)
    }

    @Test
    fun submit_sendsExactlyWhatTheFormSays() = runTest {
        val run = ShareTestRun(this)
        val sut = run.openWindow()
        sut.edit { it.copy(name = " Oral exam ", city = " Berlin ", subject = "Spanish", country = "AT") }

        sut.submit()
        advanceUntilIdle()

        val sent = run.catalog.published.single()
        val expectedContent = ShareContentRule.of(ShareFixtures.item, sut.formDetails("Oral exam", "Spanish")).getOrNull()!!
        assertEquals(
            NewShare(sent.id, ShareMeta(country = "AT", name = "Oral exam", city = "Berlin", subject = "Spanish"), expectedContent),
            sent,
        )
        assertEquals(ShareUIState.Done("Oral exam", "AT", isRubric = true, waitsForReview = false), sut.uiState.value)
    }

    private fun ShareUIModelImpl.formDetails(name: String, subject: String) = ShareDetails(name = name, subject = subject)

    @Test
    fun submit_ofAGradeScale_hasNoSubject_andNamesTheAuthorOnlyIfWritten() = runTest {
        val run = ShareTestRun(this)
        run.catalog.waitsForReview = true
        val sut = run.openWindow(ShareTarget.GradeScale("scale"))
        sut.edit { it.copy(sharedBy = " F. L. ", subject = "typed nowhere") }

        sut.submit()
        advanceUntilIdle()

        val sent = run.catalog.published.single()
        assertEquals(ShareMeta(country = "DE", name = "Class 9b grades", sharedBy = "F. L."), sent.meta)
        assertEquals(SharedContent.Scale(ShareFixtures.scale), sent.content)
        assertEquals(ShareUIState.Done("Class 9b grades", "DE", isRubric = false, waitsForReview = true), sut.uiState.value)
    }

    @Test
    fun failure_keepsTheForm_andATrySecondTimeReusesTheId() = runTest {
        val run = ShareTestRun(this)
        run.catalog.failure = SharingError.Unreachable
        val sut = run.openWindow()

        sut.submit()
        advanceUntilIdle()

        assertEquals(SharingError.Unreachable, sut.form.error)
        assertFalse(sut.form.isSending)
        sut.submit()
        advanceUntilIdle()
        val (first, second) = run.catalog.published
        assertEquals(first.id, second.id)
    }

    @Test
    fun tryingAgain_afterTheWindowWasClosed_reusesTheId() = runTest {
        val run = ShareTestRun(this)
        run.catalog.failure = SharingError.Unreachable
        run.openWindow().submit()
        advanceUntilIdle()

        run.catalog.failure = null
        run.openWindow().submit()
        advanceUntilIdle()
        run.openWindow().submit()
        advanceUntilIdle()

        val (lost, repeated, afterSuccess) = run.catalog.published
        assertEquals(lost.id, repeated.id)
        assertNotEquals(repeated.id, afterSuccess.id)
    }

    @Test
    fun editingAfterAFailure_makesANewShare() = runTest {
        val run = ShareTestRun(this)
        run.catalog.failure = SharingError.Unreachable
        val sut = run.openWindow()
        sut.submit()
        advanceUntilIdle()

        sut.edit { it.copy(includeDescriptors = false) }
        assertNull(sut.form.error)
        sut.submit()
        advanceUntilIdle()

        val (first, second) = run.catalog.published
        assertNotEquals(first.id, second.id)
    }

    @Test
    fun whileSending_theFormTakesNoInput_andIsSentOnce() = runTest {
        val run = ShareTestRun(this)
        run.catalog.gate = CompletableDeferred()
        val sut = run.openWindow()

        sut.submit()
        sut.edit { it.copy(name = "changed") }
        sut.submit()

        assertTrue(sut.form.isSending)
        assertEquals(ShareFixtures.rubric.name, sut.form.details.name)
        assertEquals(1, run.catalog.published.size)
    }

    @Test
    fun leavingWhileSending_stillPublishes_andSaysHowItEnded() = runTest {
        val run = ShareTestRun(this)
        val gate = CompletableDeferred<Unit>().also { run.catalog.gate = it }
        val sut = run.openWindow()
        sut.submit()

        sut.sendCommand(ShareCommand.Leave)
        sut.scope.cancel()
        gate.complete(Unit)
        advanceUntilIdle()

        val name = persistentListOf<Any>(ShareFixtures.rubric.name)
        assertEquals(listOf(ComposeUiText(Res.string.share_snackbar_online, name)), run.snackbars.toList())
    }

    @Test
    fun leavingWhileTheItemIsStillRead_publishesAllTheSame() = runTest {
        val run = ShareTestRun(this)
        val sut = run.openWindow()
        val gate = CompletableDeferred<Unit>().also { run.readGate = it }
        sut.submit()
        assertEquals(0, run.catalog.published.size)

        sut.sendCommand(ShareCommand.Leave)
        sut.scope.cancel()
        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, run.catalog.published.size)
        val name = persistentListOf<Any>(ShareFixtures.rubric.name)
        assertEquals(listOf(ComposeUiText(Res.string.share_snackbar_online, name)), run.snackbars.toList())
    }

    @Test
    fun leavingBeforeTheItemTurnsOutBlocked_saysThatItFailed() = runTest {
        val run = ShareTestRun(this)
        val sut = run.openWindow()
        val gate = CompletableDeferred<Unit>().also { run.readGate = it }
        sut.submit()

        sut.sendCommand(ShareCommand.Leave)
        sut.scope.cancel()
        run.rubric.value = ShareFixtures.rubric.copy(isDraft = true)
        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(0, run.catalog.published.size)
        val name = persistentListOf<Any>(ShareFixtures.rubric.name)
        assertEquals(listOf(ComposeUiText(Res.string.share_snackbar_failed, name)), run.snackbars.toList())
    }

    @Test
    fun anEarlierShareWhichSucceeds_leavesTheIdOfALaterOneInPlace() = runTest {
        val run = ShareTestRun(this)
        val first = CompletableDeferred<Unit>().also { run.catalog.gate = it }
        val one = run.openWindow()
        one.submit()
        one.sendCommand(ShareCommand.Leave)
        val second = CompletableDeferred<Unit>().also { run.catalog.gate = it }
        val two = run.openWindow()
        two.edit { it.copy(name = "Edited") }
        two.submit()

        first.complete(Unit)
        advanceUntilIdle()
        run.catalog.failure = SharingError.Unreachable
        second.complete(Unit)
        advanceUntilIdle()
        two.submit()
        advanceUntilIdle()

        val (_, lost, retried) = run.catalog.published
        assertEquals(lost.id, retried.id)
    }

    @Test
    fun aRefusedShare_getsANewIdOnTheNextTry() = runTest {
        val run = ShareTestRun(this)
        run.catalog.failure = SharingError.Rejected
        val sut = run.openWindow()

        sut.submit()
        advanceUntilIdle()
        sut.submit()
        advanceUntilIdle()

        val (refused, retried) = run.catalog.published
        assertNotEquals(refused.id, retried.id)
    }

    @Test
    fun rubricForm_namesTheScaleWhichGoesAlong_andOffersDescriptorsOnlyWhenThereAreSome() = runTest {
        val run = ShareTestRun(this)
        val withTexts = run.openWindow().form
        run.rubric.value = ShareFixtures.rubric.copy(descriptors = persistentListOf())
        val withoutTexts = run.openWindow().form

        assertEquals(ShareFixtures.scale.gradeScaleName, withTexts.scaleName)
        assertTrue(withTexts.hasDescriptors)
        assertFalse(withoutTexts.hasDescriptors)
    }

    @Test
    fun leavingWhileAFailingCallRuns_saysSo_andTheSameShareIsNotSentTwiceAtOnce() = runTest {
        val run = ShareTestRun(this)
        val gate = CompletableDeferred<Unit>().also { run.catalog.gate = it }
        run.catalog.failure = SharingError.Unreachable
        val first = run.openWindow()
        first.submit()
        first.sendCommand(ShareCommand.Leave)

        val second = run.openWindow()
        second.submit()
        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, run.catalog.published.size)
        assertEquals(SharingError.Unreachable, second.form.error)
        val name = persistentListOf<Any>(ShareFixtures.rubric.name)
        assertEquals(listOf(ComposeUiText(Res.string.share_snackbar_failed, name)), run.snackbars.toList())
    }

    @Test
    fun leavingAfterTheAnswer_showsNoSnackbar() = runTest {
        val run = ShareTestRun(this)
        val sut = run.openWindow()
        sut.submit()
        advanceUntilIdle()

        sut.sendCommand(ShareCommand.Leave)
        advanceUntilIdle()

        assertEquals(emptyList(), run.snackbars.toList())
    }

    @Test
    fun notice_followsTheSession() = runTest {
        val run = ShareTestRun(this)
        val sut = run.openWindow()
        val account = Account("uid", "a@b.invalid", AccountProvider.Password, isEmailConfirmed = false)

        assertEquals(ShareNotice.SignedOut, sut.form.notice)
        run.accounts.session.value = AccountSession.SignedIn(account, survivesRestart = true)
        assertEquals(ShareNotice.Unconfirmed, sut.form.notice)
        run.accounts.session.value = AccountSession.SignedIn(account.copy(isEmailConfirmed = true), survivesRestart = true)
        assertEquals(ShareNotice.None, sut.form.notice)
        run.accounts.session.value = AccountSession.SignInExpired(account)
        assertEquals(ShareNotice.SignInExpired, sut.form.notice)
        run.accounts.session.value = AccountSession.Restoring
        assertEquals(ShareNotice.None, sut.form.notice)
    }

    @Test
    fun draft_showsWhyInsteadOfAForm() = runTest {
        val run = ShareTestRun(this)
        run.rubric.value = ShareFixtures.rubric.copy(isDraft = true)

        assertEquals(ShareUIState.Blocked(ShareBlocker.Draft), run.openWindow().uiState.value)
    }

    @Test
    fun rubricWhichBecameUnshareableMeanwhile_isNotSent() = runTest {
        val run = ShareTestRun(this)
        val sut = run.openWindow()
        run.scale.value = null

        sut.submit()
        advanceUntilIdle()

        assertEquals(ShareUIState.Blocked(ShareBlocker.NoScale), sut.uiState.value)
        assertEquals(emptyList(), run.catalog.published)
    }

    @Test
    fun missingItem_isSaid() = runTest {
        val run = ShareTestRun(this)
        run.rubric.value = null

        assertEquals(ShareUIState.Blocked(ShareBlocker.Missing), run.openWindow().uiState.value)
    }

    @Test
    fun databaseWhichNeverAnswers_isGivenUp() = runTest {
        val run = ShareTestRun(this)
        run.isDatabaseStuck = true
        val sut = run.openWindow()
        assertEquals(ShareUIState.Loading, sut.uiState.value)

        advanceUntilIdle()

        assertEquals(ShareUIState.Blocked(ShareBlocker.Unreadable), sut.uiState.value)
    }
}
