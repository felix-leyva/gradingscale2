package de.felixlf.gradingscale2.account

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import arrow.core.Either
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountIdToken
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.RubricArrivals
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.device.AccountDevices
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotices
import de.felixlf.gradingscale2.entities.sync.store.DeletedWhere
import de.felixlf.gradingscale2.entities.sync.store.SetAsideGrade
import de.felixlf.gradingscale2.feature.account.di.accountFeatureModule
import de.felixlf.gradingscale2.feature.classes.api.ClassRoute
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricRoute
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld
import de.felixlf.gradingscale2.navigation.NavTestApp
import de.felixlf.gradingscale2.navigation.RubricPart
import de.felixlf.gradingscale2.synchost.RubricArrivalBus
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.MutableStateFlow
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals

/** The real way to "What sync changed" in the whole app: account button, card, list, class or rubric. */
@OptIn(ExperimentalTestApi::class)
class SyncChangesInAppTest {
    private val teacher = Account("uid", "ana@example.com", AccountProvider.Password, isEmailConfirmed = true)

    private val service = object : AccountService {
        override val session = MutableStateFlow<AccountSession>(AccountSession.SignedIn(teacher, survivesRestart = true))

        override suspend fun signOut(): Either<AccountError, Unit> = Unit.right()
        override suspend fun createAccount(email: String, password: String): Either<AccountError, Account> = error("not used")
        override suspend fun signIn(email: String, password: String): Either<AccountError, Account> = error("not used")
        override suspend fun sendConfirmationEmail(): Either<AccountError, Unit> = error("not used")
        override suspend fun reload(): Either<AccountError, Account> = error("not used")
        override suspend fun sendPasswordReset(email: String): Either<AccountError, Unit> = error("not used")
        override suspend fun idToken(forceRefresh: Boolean): Either<AccountError, AccountIdToken> = error("not used")
    }

    private val classIsBack = SyncNotice.ClassIsBack(
        id = 1,
        subject = RowKey(SyncCollectionType.Classes, persistentListOf(EvaluationTestWorld.CLASS_ID)),
        device = null,
        className = "9b",
        evaluationName = EvaluationTestWorld.EVALUATION_NAME,
        wasDeletedHere = false,
    )
    private val rubricIsBack = SyncNotice.RubricIsBack(
        id = 3,
        subject = RowKey(SyncCollectionType.Rubrics, persistentListOf(EvaluationTestWorld.RUBRIC_ID)),
        device = null,
        rubricName = "Oral exam",
        evaluationName = EvaluationTestWorld.EVALUATION_NAME,
        deleted = DeletedWhere.UNKNOWN,
    )
    private val setAside = SyncNotice.GradesSetAside(
        id = 2,
        subject = RowKey(SyncCollectionType.Rubrics, persistentListOf(EvaluationTestWorld.RUBRIC_ID)),
        device = null,
        rubricName = "Oral exam",
        grades = persistentListOf(
            SetAsideGrade(
                grade = SyncItem.CriterionGrade("e1", "s1", "gone", "l1"),
                rubricId = EvaluationTestWorld.RUBRIC_ID,
                rubricName = "Oral exam",
                evaluationName = EvaluationTestWorld.EVALUATION_NAME,
                studentName = "Ana",
                criterionName = "Pronunciation",
                levelName = "2",
                percent = 0.8,
                levelText = null,
            ),
        ),
        isSeen = false,
    )
    private val world = EvaluationTestWorld("Ana")
    private val app = NavTestApp(
        world.modules + accountFeatureModule + AccountProbes().switchedOn + DeletionInAppFakes(service).module +
            FirstSyncInAppFake().module +
            module {
                single<AccountService> { service }
                single<SyncNotices> { InAppSyncNotices(classIsBack, setAside, rubricIsBack) }
                single<RubricArrivals> { RubricArrivalBus() }
                single<AccountDevices> { InAppAccountDevices() }
            },
    )

    private fun ComposeUiTest.openList() {
        onNodeWithContentDescription("Account").performClick()
        waitForIdle()
        onNodeWithText("Look").performScrollTo().performClick()
        waitForIdle()
    }

    @Test
    fun onAPhone_itIsASheet_andOpenClassLeadsToTheClassFromAnyTab() = app.run {
        with(app) { navigate { selectTab(Destinations.RubricsAndClasses) } }
        openList()
        onNode(isDialog()).assertExists()
        onNodeWithText("Class 9b is back").assertExists()

        onNodeWithText("Open class").performClick()
        waitForIdle()

        onNode(isDialog()).assertDoesNotExist()
        assertEquals(Destinations.RubricsAndClasses, app.controller.state.tab)
        assertEquals(RubricPart.Classes, app.controller.state.part)
        assertEquals(listOf(ClassRoute(EvaluationTestWorld.CLASS_ID)), app.controller.state.classes.toList())
    }

    @Test
    fun openRubricOfTheSetAsideGrades_leadsToTheEditorFromAnyTab() = app.run(widthDp = 1280, heightDp = 800) {
        with(app) { navigate { selectTab(Destinations.GradeScaleCalculator) } }
        openList()
        onNodeWithText("See the grade").performClick()
        waitForIdle()
        onNodeWithText("1 grade set aside").assertExists()

        onNodeWithText("Open rubric").performClick()
        waitForIdle()

        onNode(isPopup()).assertDoesNotExist()
        assertEquals(Destinations.RubricsAndClasses, app.controller.state.tab)
        assertEquals(RubricPart.Rubrics, app.controller.state.part)
        assertEquals(listOf(EditRubricRoute(EvaluationTestWorld.RUBRIC_ID)), app.controller.state.rubrics.toList())
    }

    @Test
    fun openRubricOfARubricThatIsBack_leadsToTheEditor() = app.run {
        with(app) { navigate { selectTab(Destinations.RubricsAndClasses) } }
        openList()
        onNode(hasScrollToNodeAction() and hasAnyAncestor(isDialog())).performScrollToNode(hasText("Open rubric"))
        onNodeWithText("“Oral exam” is back").assertExists()
        onNodeWithText("Open rubric").performClick()
        waitForIdle()

        onNode(isDialog()).assertDoesNotExist()
        assertEquals(listOf(EditRubricRoute(EvaluationTestWorld.RUBRIC_ID)), app.controller.state.rubrics.toList())
    }

    @Test
    fun withARail_itIsAPanel_andEscClosesIt() = app.run(widthDp = 1280, heightDp = 800) {
        with(app) { navigate { selectTab(Destinations.GradeScaleCalculator) } }
        openList()
        onNode(isPopup()).assertExists()
        onNode(isDialog()).assertDoesNotExist()

        with(app.systemKeys) { pressBack() }

        onNode(isPopup()).assertDoesNotExist()
        assertEquals(Destinations.GradeScaleCalculator, app.controller.state.tab)
    }
}
