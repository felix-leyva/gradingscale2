package de.felixlf.gradingscale2.features.account

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import de.felixlf.gradingscale2.entities.features.account.common.FakeSyncNotices
import de.felixlf.gradingscale2.entities.features.account.common.FakeSyncService
import de.felixlf.gradingscale2.entities.features.account.common.setAsideGrade
import de.felixlf.gradingscale2.entities.features.account.syncchanges.SyncChangesUIModelImpl
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.sync.store.SetAsideGrade
import de.felixlf.gradingscale2.features.account.syncchanges.SyncChangesViewModel
import de.felixlf.gradingscale2.features.account.syncchanges.SyncChangesWindow
import de.felixlf.gradingscale2.features.account.syncchanges.previewRowKey
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** From "See the grades" in the list to the grades, their deletion and back. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class SetAsideWindowTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private val ada = setAsideGrade(studentId = "ada", studentName = "Ada Secret")
    private val ben = setAsideGrade(studentId = "ben", studentName = "Ben Secret")

    private fun listOfGrades(id: Long, vararg grades: SetAsideGrade, isSeen: Boolean = false) = SyncNotice.GradesSetAside(
        id = id,
        subject = previewRowKey(SyncCollectionType.Rubrics, "r"),
        device = null,
        rubricName = "Oral exam",
        grades = grades.toList().toImmutableList(),
        isSeen = isSeen,
    )

    private val notices = FakeSyncNotices(listOfGrades(1, ada, ben))
    private var dismissals = 0
    private val openedRubrics = mutableListOf<String>()

    private var isShown by mutableStateOf(true)
    private var registry = SaveableStateRegistry(restoredValues = null, canBeSaved = { true })

    private val backKey = DirectNavigationEventInput()
    private val system = object : NavigationEventDispatcherOwner {
        override val navigationEventDispatcher = NavigationEventDispatcher().apply { addInput(backKey) }
    }

    private fun viewModel() = SyncChangesViewModel(
        SyncChangesUIModelImpl(CoroutineScope(Dispatchers.Unconfined + SupervisorJob()), notices, FakeSyncService()),
    )

    private fun ComposeUiTest.show(railWidth: Dp? = null) {
        setContent {
            if (isShown) {
                CompositionLocalProvider(
                    LocalSaveableStateRegistry provides registry,
                    LocalNavigationEventDispatcherOwner provides system,
                ) {
                    AppTheme {
                        Box(Modifier.fillMaxSize()) {
                            SyncChangesWindow(
                                railWidth = railWidth,
                                onDismiss = { dismissals++ },
                                onOpenRubric = { openedRubrics += it },
                                onOpenClass = {},
                                viewModel = viewModel(),
                            )
                        }
                    }
                }
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.tap(text: String) {
        onNodeWithText(text).performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.arrives(vararg list: SyncNotice) {
        notices.notices.value = persistentListOf(*list)
        waitForIdle()
    }

    private fun ComposeUiTest.assertShown(vararg texts: String) = texts.forEach { onNodeWithText(it).assertExists() }

    private fun ComposeUiTest.assertGone(vararg texts: String) = texts.forEach { onAllNodesWithText(it).assertCountEquals(0) }

    @Test
    fun theLineLeadsToTheGrades_alsoAfterOk() = runComposeUiTest {
        notices.notices.value = persistentListOf<SyncNotice>(listOfGrades(1, ada, ben, isSeen = true))
        show()

        tap("See the 2 grades")

        assertShown("2 grades set aside", "Ada Secret", "Ben Secret")
        assertGone("What sync changed", "OK")
        onNode(isDialog()).assertExists()
    }

    @Test
    fun aLineWithOneGradeSaysSo() = runComposeUiTest {
        notices.notices.value = persistentListOf<SyncNotice>(listOfGrades(1, ada))
        show()

        tap("See the grade")

        assertShown("1 grade set aside")
    }

    @Test
    fun besideARail_thePanelIsAnnouncedAsTheGrades_andBackClosesIt() = runComposeUiTest {
        show(railWidth = 80.dp)
        tap("See the 2 grades")

        onNode(isPopup()).assertExists()
        onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "2 grades set aside")).assertExists()

        runOnUiThread { backKey.backCompleted() }
        waitForIdle()

        assertEquals(1, dismissals)
        assertTrue(notices.deleted.isEmpty())
    }

    @Test
    fun keepForLaterClosesAndChangesNothing() = runComposeUiTest {
        show()
        tap("See the 2 grades")

        tap("Keep for later")

        assertEquals(1, dismissals)
        assertTrue(notices.deleted.isEmpty() && notices.confirmed.isEmpty() && openedRubrics.isEmpty())
    }

    @Test
    fun openRubricNamesTheRubric() = runComposeUiTest {
        show()
        tap("See the 2 grades")

        tap("Open rubric")

        assertEquals(listOf("r"), openedRubrics)
    }

    @Test
    fun deletingIsAskedFirst_andNamesTheGradesWhichWereShown() = runComposeUiTest {
        show()
        tap("See the 2 grades")

        tap("Delete these 2 grades…")
        assertShown("Delete these 2 grades?", "Deleted grades cannot be brought back.")
        assertTrue(notices.deleted.isEmpty())
        tap("Delete")

        assertEquals(listOf(1L to setOf(ada.grade.key, ben.grade.key)), notices.deleted)
        assertShown("What sync changed", "There is nothing to look at.")
    }

    @Test
    fun cancelGoesBackToTheGrades() = runComposeUiTest {
        show()
        tap("See the 2 grades")
        tap("Delete these 2 grades…")

        tap("Cancel")

        assertShown("2 grades set aside")
        assertTrue(notices.deleted.isEmpty())
    }

    /** A new grade gives the list a new id: the question counted the old one, so it is taken back. */
    @Test
    fun aGradeWhichArrivesWhileAsked_redrawsTheList_andAsksAgain() = runComposeUiTest {
        show()
        tap("See the 2 grades")
        tap("Delete these 2 grades…")
        val cem = setAsideGrade(studentId = "cem", studentName = "Cem Secret")

        arrives(listOfGrades(2, ada, ben, cem))

        assertShown("3 grades set aside", "Cem Secret")
        assertGone("Delete these 2 grades?")
        tap("Delete these 3 grades…")
        tap("Delete")
        assertEquals(listOf(2L to setOf(ada.grade.key, ben.grade.key, cem.grade.key)), notices.deleted)
    }

    @Test
    fun aDeletionWhichWritesNothing_leavesTheGradesAndCanBeAskedAgain() = runComposeUiTest {
        notices.fails = true
        show()
        tap("See the 2 grades")
        tap("Delete these 2 grades…")

        tap("Delete")

        assertShown("2 grades set aside", "Delete these 2 grades…")
    }

    @Test
    fun whenTheListIsGone_theNextOneOfTheRubricDoesNotOpenItself() = runComposeUiTest {
        show()
        tap("See the 2 grades")

        arrives()
        arrives(listOfGrades(2, ada))

        assertShown("What sync changed", "See the grade")
        assertGone("1 grade set aside")
    }

    /** A rotation or a restart: the window comes back where it was, and nothing but ids was saved. */
    @Test
    fun theOpenQuestionComesBack_andOnlyIdsAreSaved() = runComposeUiTest {
        show()
        tap("See the 2 grades")
        tap("Delete these 2 grades…")

        val saved = runOnIdle { registry.performSave() }
        isShown = false
        waitForIdle()
        registry = SaveableStateRegistry(restoredValues = saved, canBeSaved = { true })
        isShown = true
        waitForIdle()

        assertShown("Delete these 2 grades?")
        val written = saved.values.flatten().joinToString()
        listOf("Secret", "Ada", "Oral exam", "Style").forEach { assertTrue(it !in written, "$it in $written") }
    }
}
