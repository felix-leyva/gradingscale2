package de.felixlf.gradingscale2.account

import androidx.compose.material3.Text
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import arrow.core.Either
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountIdToken
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.feature.account.di.accountFeatureModule
import de.felixlf.gradingscale2.feature.export.api.ExportWindowEntry
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld
import de.felixlf.gradingscale2.navigation.NavTestApp
import kotlinx.coroutines.flow.MutableStateFlow
import org.koin.dsl.module
import kotlin.test.Test

/** The real account screens in the whole app; only the server is missing. */
@OptIn(ExperimentalTestApi::class)
class AccountInAppTest {
    private val teacher = Account("uid", "ana@example.com", AccountProvider.Password, isEmailConfirmed = true)

    private inner class SignedInService : AccountService {
        override val session = MutableStateFlow<AccountSession>(AccountSession.SignedIn(teacher, survivesRestart = true))

        override suspend fun signOut(): Either<AccountError, Unit> = Unit.right().onRight { session.value = AccountSession.SignedOut }

        override suspend fun createAccount(email: String, password: String): Either<AccountError, Account> = error("not used")
        override suspend fun signIn(email: String, password: String): Either<AccountError, Account> = error("not used")
        override suspend fun sendConfirmationEmail(): Either<AccountError, Unit> = error("not used")
        override suspend fun reload(): Either<AccountError, Account> = error("not used")
        override suspend fun sendPasswordReset(email: String): Either<AccountError, Unit> = error("not used")
        override suspend fun idToken(forceRefresh: Boolean): Either<AccountError, AccountIdToken> = error("not used")
    }

    private val service = SignedInService()
    private val app = NavTestApp(
        EvaluationTestWorld("Ana").modules + accountFeatureModule + AccountProbes().switchedOn +
            module {
                single<AccountService> { service }
                single { ExportWindowEntry { Text("Export window") } }
            },
    )

    @Test
    fun signingOut_closesTheWindowAndLeavesTheData() = app.run {
        with(app) { navigate { selectTab(Destinations.RubricsAndClasses) } }
        onNodeWithContentDescription("Account").performClick()
        waitForIdle()
        onNodeWithText("Signed in as ana@example.com").assertExists()

        onNodeWithText("Sign out").performClick()
        waitForIdle()

        onNode(isDialog()).assertDoesNotExist()
        onNodeWithContentDescription("Sign in").assertExists()
        onNodeWithText(EvaluationTestWorld.EVALUATION_NAME).assertExists()
    }

    @Test
    fun anExpiredSignIn_isToldAndLeadsToTheEmailForm() = app.run {
        service.session.value = AccountSession.SignInExpired(teacher)
        with(app) { navigate { selectTab(Destinations.RubricsAndClasses) } }
        onNodeWithContentDescription("Account, sign-in expired").assertExists()

        onNodeWithText("Sign in again").performClick()
        waitForIdle()

        onNodeWithText("Forgot password?").assertExists()
        onNodeWithText("ana@example.com").assertExists()
    }

    @Test
    fun exportMyData_replacesTheAccountWindow() = app.run {
        with(app) { navigate { selectTab(Destinations.RubricsAndClasses) } }
        onNodeWithContentDescription("Account").performClick()
        waitForIdle()

        onNodeWithText("Export my data").performClick()
        waitForIdle()

        onNodeWithText("Export window").assertExists()
        onNode(isDialog()).assertDoesNotExist()
        onNodeWithText("Signed in as ana@example.com").assertDoesNotExist()
    }
}
