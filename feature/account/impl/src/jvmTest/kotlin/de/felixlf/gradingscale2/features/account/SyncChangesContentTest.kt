package de.felixlf.gradingscale2.features.account

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.account.syncchanges.SyncChangesCommand
import de.felixlf.gradingscale2.entities.features.account.syncchanges.SyncChangesUIState
import de.felixlf.gradingscale2.entities.rubric.RubricPart
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.device.AccountDevice
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.sync.notice.toSyncChanges
import de.felixlf.gradingscale2.entities.sync.store.DeletedWhere
import de.felixlf.gradingscale2.features.account.syncchanges.SyncChangesContent
import de.felixlf.gradingscale2.features.account.syncchanges.previewRowKey
import de.felixlf.gradingscale2.features.account.syncchanges.previewSetAside
import de.felixlf.gradingscale2.features.account.syncchanges.previewSyncChanges
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

/** What the list says for every kind of entry, and what its actions send. */
@OptIn(ExperimentalTestApi::class)
class SyncChangesContentTest {
    private val windows = AccountDevice(id = "d", name = "Windows", kind = null, lastSeen = 0)
    private val commands = mutableListOf<SyncChangesCommand>()
    private val openedClasses = mutableListOf<String>()
    private val openedRubrics = mutableListOf<String>()
    private val seenGrades = mutableListOf<Long>()
    private val reports = mutableListOf<SyncNotice.NotAccepted>()

    private fun stateOf(vararg notices: SyncNotice, isAllElseSynced: Boolean = true) = SyncChangesUIState(
        isLoaded = true,
        changes = notices.toList().toImmutableList().toSyncChanges(),
        isAllElseSynced = isAllElseSynced,
    )

    private fun ComposeUiTest.show(state: SyncChangesUIState, widthDp: Int = 390, fontScale: Float = 1f) =
        show({ state }, Modifier.width(widthDp.dp), fontScale)

    private fun ComposeUiTest.show(state: () -> SyncChangesUIState, modifier: Modifier, fontScale: Float = 1f) = setContent {
        CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
            AppTheme {
                SyncChangesContent(
                    uiState = state(),
                    modifier = modifier,
                    onCommand = { commands += it },
                    onSeeGrades = { seenGrades += it.id },
                    onOpenClass = { openedClasses += it },
                    onOpenRubric = { openedRubrics += it },
                    onSendReport = { reports += it },
                )
            }
        }
    }

    private fun ComposeUiTest.assertTexts(vararg texts: String) = texts.forEach { onNodeWithText(it).assertExists() }

    /** Neither "OK" nor "OK to all"; the introduction, which has the word too, does not count. */
    private fun ComposeUiTest.assertNoOk() = listOf("OK", "OK to all").forEach { onAllNodesWithText(it).assertCountEquals(0) }

    private fun ComposeUiTest.assertButton(text: String) = onNodeWithText(text)
        .assertHasClickAction()
        .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))

    private fun deleted(
        collection: SyncCollectionType,
        name: String?,
        lostGrades: Int = 0,
        otherChanges: Int = 0,
        evaluationName: String? = null,
        device: AccountDevice? = windows,
        id: Long = 1,
    ) = SyncNotice.DeletedElsewhere(id, previewRowKey(collection, "x$id"), device, name, evaluationName, lostGrades, otherChanges)

    @Test
    fun theFourLinesOfTheDesign() = runComposeUiTest {
        show(previewSyncChanges())

        assertTexts(
            "What sync changed",
            "For your information. OK removes an entry. Grades set aside stay until you delete them.",
            "Lena Hoffmann was deleted",
            "Deleted on Windows. 3 grades you gave here were not used.",
            "“Oral exam” was changed on two devices",
            "The criteria of this device are used. 2 grades were set aside, each for a criterion that could no longer be graded.",
            "Class 7b is back",
            "It was deleted on Windows, but “Reading test” on this device uses it.",
            "“Presentation” could not be uploaded",
            "It is safe on this device. The other changes were synced.",
        )
        listOf("See the 2 grades", "Open class", "Try again", "Send report", "OK to all").forEach { assertButton(it) }
        // Not the refused change.
        onAllNodesWithText("OK").assertCountEquals(3)
        listOf("Deleted", "Rubric", "Class", "Problem").forEach { onNodeWithContentDescription(it).assertExists() }
    }

    @Test
    fun theActionsSendWhatTheirLineStandsFor() = runComposeUiTest {
        val state = previewSyncChanges()
        show(state)

        onAllNodesWithText("OK")[1].performClick()
        onNodeWithText("See the 2 grades").performClick()
        onNodeWithText("Open class").performClick()
        onNodeWithText("Try again").performClick()
        onNodeWithText("Send report").performClick()
        onNodeWithText("OK to all").performClick()

        val refused = state.changes.last().notice.subject
        assertEquals(
            listOf(
                SyncChangesCommand.Confirm(setOf(3L, 2L)),
                SyncChangesCommand.TryAgain(refused),
                SyncChangesCommand.Confirm(setOf(4L, 3L, 2L, 1L)),
            ),
            commands,
        )
        assertEquals(listOf(2L), seenGrades)
        assertEquals(listOf("k"), openedClasses)
        assertEquals(listOf(state.changes.last().notice), reports.toList<SyncNotice>())
    }

    /** Entries 8 to 1, newest first: more than a window of 400 dp shows. */
    private fun manyDeleted(vararg arrived: Long): SyncChangesUIState {
        val ids = arrived.toList() + (8L downTo 1L)
        return stateOf(*ids.map { deleted(SyncCollectionType.Rubrics, "Rubric $it", id = it) }.toTypedArray())
    }

    private var listState by mutableStateOf(SyncChangesUIState())

    private fun ComposeUiTest.scrollTo(text: String) {
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text))
        waitForIdle()
    }

    private fun ComposeUiTest.showShortAtItsButton(state: SyncChangesUIState) {
        listState = state
        show({ listState }, Modifier.width(390.dp).height(400.dp))
        waitForIdle()
        scrollTo("OK to all")
    }

    private fun ComposeUiTest.arrive(state: SyncChangesUIState) {
        listState = state
        waitForIdle()
    }

    @Test
    fun okToAll_leavesAnEntryWhichArrivedAboveTheTeacherAndWasNeverOnScreen() = runComposeUiTest {
        showShortAtItsButton(manyDeleted())

        arrive(manyDeleted(9))
        onNodeWithText("“Rubric 9” was deleted").assertDoesNotExist()
        onNodeWithText("OK to all").performClick()

        assertEquals(listOf<SyncChangesCommand>(SyncChangesCommand.Confirm((1L..8L).toSet())), commands)
    }

    @Test
    fun okToAll_takesALaterEntry_onceItWasOnScreen() = runComposeUiTest {
        showShortAtItsButton(manyDeleted())

        arrive(manyDeleted(9))
        scrollTo("“Rubric 9” was deleted")
        scrollTo("OK to all")
        onNodeWithText("OK to all").performClick()

        assertEquals(listOf<SyncChangesCommand>(SyncChangesCommand.Confirm((1L..9L).toSet())), commands)
    }

    @Test
    fun okToAll_takesWhatWasThereWhenTheListWasRead_evenIfNotYetScrolledPast() = runComposeUiTest {
        listState = SyncChangesUIState()
        show({ listState }, Modifier.width(390.dp).height(400.dp))
        waitForIdle()

        arrive(manyDeleted())
        scrollTo("OK to all")
        onNodeWithText("OK to all").performClick()

        assertEquals(listOf<SyncChangesCommand>(SyncChangesCommand.Confirm((1L..8L).toSet())), commands)
    }

    @Test
    fun blankNames_areSaidNeutrally_neverAsEmptyQuotes() = runComposeUiTest {
        fun classBack(id: Long, wasDeletedHere: Boolean) = SyncNotice.ClassIsBack(
            id = id,
            subject = previewRowKey(SyncCollectionType.Classes, "k$id"),
            device = windows,
            className = "7b",
            evaluationName = " ",
            wasDeletedHere = wasDeletedHere,
        )
        val setAside = SyncNotice.GradesSetAside(
            id = 4,
            subject = previewRowKey(SyncCollectionType.Rubrics, "s"),
            device = windows,
            rubricName = "",
            grades = previewSetAside(id = 4, isSeen = false).grades,
            isSeen = false,
        )
        val combined = combined(taken = setOf(RubricPart.Name), overruled = emptySet(), rubricName = "  ")
        show(stateOf(combined, classBack(2, wasDeletedHere = true), classBack(3, wasDeletedHere = false), setAside))

        assertTexts(
            "A rubric was changed on two devices",
            "It was deleted on this device, but an evaluation on Windows uses it.",
            "It was deleted on Windows, but an evaluation on this device uses it.",
            "They belong to a rubric, and each is for a criterion that could no longer be graded.",
        )
        onAllNodesWithText("“", substring = true).assertCountEquals(0)
    }

    @Test
    fun anEmptyList_hasOneSentenceAndNoButton() = runComposeUiTest {
        show(SyncChangesUIState(isLoaded = true))

        assertTexts("What sync changed", "There is nothing to look at.")
        onAllNodesWithText("For your information", substring = true).assertCountEquals(0)
        assertNoOk()
    }

    @Test
    fun beforeTheListIsRead_nothingIsSaidAboutIt() = runComposeUiTest {
        show(SyncChangesUIState())

        onNodeWithText("What sync changed").assertExists()
        onAllNodesWithText("There is nothing to look at.").assertCountEquals(0)
    }

    @Test
    fun seenSetAsideGrades_stayWithoutOk() = runComposeUiTest {
        show(stateOf(previewSetAside(id = 2, isSeen = true)))

        assertTexts(
            "2 grades were set aside",
            "They belong to “Oral exam”, and each is for a criterion that could no longer be graded.",
        )
        assertNoOk()
        // The only way to the grades, so it stays.
        assertButton("See the 2 grades")
    }

    @Test
    fun unseenSetAsideGrades_haveOk_andOneGradeIsSingular() = runComposeUiTest {
        show(stateOf(previewSetAside(id = 2, isSeen = false, count = 1)))

        assertTexts("1 grade was set aside", "It belongs to “Oral exam”, and its criterion could no longer be graded.")
        assertButton("OK")
        assertButton("See the grade")
    }

    @Test
    fun deletedElsewhere_saysWhatWasLost_andNeverZeroGrades() = runComposeUiTest {
        show(
            stateOf(
                deleted(SyncCollectionType.Rubrics, "Essay", otherChanges = 2, id = 1),
                deleted(SyncCollectionType.Classes, "7b", lostGrades = 1, otherChanges = 1, device = null, id = 2),
                deleted(SyncCollectionType.GradeScales, null, otherChanges = 1, id = 3),
            ),
        )

        assertTexts(
            "“Essay” was deleted",
            "Deleted on Windows. 2 changes you made here were not used.",
            "“7b” was deleted",
            "Deleted on another device. 1 grade and 1 other change you made here were not used.",
            "A grade scale was deleted",
            "Deleted on Windows. 1 change you made here was not used.",
        )
        onAllNodesWithText("0 grade", substring = true).assertCountEquals(0)
    }

    @Test
    fun deletedElsewhere_namesWhatBelongsToAPupilByWhatItIs() = runComposeUiTest {
        show(
            stateOf(
                deleted(SyncCollectionType.CriterionGrades, "Lena", lostGrades = 1, evaluationName = "Term 1 oral", id = 1),
                deleted(SyncCollectionType.RosterRows, "Ben", evaluationName = "Term 1 oral", id = 2),
                deleted(SyncCollectionType.ClassMembers, "Mia", id = 3),
                deleted(SyncCollectionType.Students, null, id = 4),
                deleted(SyncCollectionType.Grades, "IHK", id = 5),
            ),
        )

        assertTexts(
            "A grade of Lena in “Term 1 oral” was deleted",
            "The entry of Ben in “Term 1 oral” was deleted",
            "The class list entry of Mia was deleted",
            "A student was deleted",
            "A grade of the scale “IHK” was deleted",
        )
        onAllNodesWithText("Lena was deleted").assertCountEquals(0)
    }

    private fun refused(
        collection: SyncCollectionType,
        name: String?,
        isDeletion: Boolean = false,
        evaluationName: String? = null,
        id: String = "x",
    ) = SyncNotice.NotAccepted(previewRowKey(collection, id), name, evaluationName, isDeletion, code = "X")

    @Test
    fun aRefusedGradeOrEntry_isSaidByWhatWasRefused_neverByThePupilsNameAlone() = runComposeUiTest {
        show(
            stateOf(
                refused(SyncCollectionType.CriterionGrades, "Lena", evaluationName = "Term 1 oral", id = "a"),
                refused(SyncCollectionType.ClassMembers, "Ben", id = "b"),
                refused(SyncCollectionType.RosterRows, "Mia", id = "c"),
                refused(SyncCollectionType.GradeScales, null, id = "d"),
                isAllElseSynced = false,
            ),
        )

        assertTexts(
            "A grade of Lena in “Term 1 oral” could not be uploaded",
            "The class list entry of Ben could not be uploaded",
            "The evaluation entry of Mia could not be uploaded",
            "A grade scale could not be uploaded",
        )
        onAllNodesWithText("“Lena” could not be uploaded").assertCountEquals(0)
        onAllNodesWithText("It is safe on this device.").assertCountEquals(4)
        onAllNodesWithText("The other changes were synced.", substring = true).assertCountEquals(0)
        assertNoOk()
    }

    @Test
    fun aRefusedDeletion_isNotCalledSafeOnThisDevice() = runComposeUiTest {
        show(stateOf(refused(SyncCollectionType.Rubrics, "Essay", isDeletion = true)))

        assertTexts("The deletion of “Essay” could not be sent", "It is deleted here, but still in your account.")
        onAllNodesWithText("safe on this device", substring = true).assertCountEquals(0)
    }

    private fun combined(
        taken: Set<RubricPart>,
        overruled: Set<RubricPart>,
        device: AccountDevice? = windows,
        rubricName: String = "Essay",
    ) = SyncNotice.RubricCombined(
        id = 1,
        subject = previewRowKey(SyncCollectionType.Rubrics, "r"),
        device = device,
        rubricName = rubricName,
        taken = taken.toImmutableSet(),
        overruled = overruled.toImmutableSet(),
    )

    @Test
    fun aCombinedRubric_saysForEachPartWhichSideIsUsed() = runComposeUiTest {
        show(
            stateOf(
                combined(
                    taken = persistentSetOf(RubricPart.Descriptors, RubricPart.Criteria, RubricPart.Name),
                    overruled = persistentSetOf(RubricPart.Descriptors, RubricPart.Levels),
                ),
            ),
        )

        onNodeWithText(
            "The criteria from Windows are used. The levels of this device are used. The name from Windows is used. " +
                "Some descriptors come from Windows, some from this device.",
        ).assertExists()
    }

    @Test
    fun aPartCombinedTwiceWithDifferentEnds_asksToCheckIt_butDescriptorsAreSaidToBeMixed() = runComposeUiTest {
        val twice = setOf(RubricPart.Criteria, RubricPart.Levels, RubricPart.Name, RubricPart.Subject, RubricPart.Descriptors)
        show(stateOf(combined(taken = twice, overruled = twice)))

        onNodeWithText(
            "Check the criteria: they were combined more than once. Check the levels: they were combined more than once. " +
                "Check the name: it was combined more than once. Check the subject: it was combined more than once. " +
                "Some descriptors come from Windows, some from this device.",
        ).assertExists()
    }

    private fun levelsGone(
        gradeCount: Int,
        rubric: String = "r",
        rubricName: String = "Oral",
        device: AccountDevice? = windows,
        id: Long = 2,
    ) = SyncNotice.LevelsGone(id, previewRowKey(SyncCollectionType.Rubrics, rubric), device, rubricName, gradeCount)

    @Test
    fun levelsGone_saysWhereAndHowManyGrades_andOkSendsItsId() = runComposeUiTest {
        show(
            stateOf(
                levelsGone(gradeCount = 3, id = 7),
                levelsGone(gradeCount = 1, rubric = "p", rubricName = "  ", device = null, id = 8),
            ),
        )

        assertTexts(
            "The levels of “Oral” were changed on Windows",
            "3 grades have no level any more. Choose them again in grading.",
            "The levels of a rubric were changed on another device",
            "1 grade has no level any more. Choose it again in grading.",
        )
        onAllNodesWithText("OK").assertCountEquals(2)
        onAllNodesWithText("OK")[0].performClick()
        onNodeWithText("OK to all").performClick()

        assertEquals(
            listOf<SyncChangesCommand>(SyncChangesCommand.Confirm(setOf(7L)), SyncChangesCommand.Confirm(setOf(7L, 8L))),
            commands,
        )
    }

    @Test
    fun levelsGone_joinsTheCombinedRubric_inBothOrders_andLeavesTheOtherRubricAlone() = runComposeUiTest {
        val merge = combined(taken = setOf(RubricPart.Levels), overruled = emptySet())
        val other = levelsGone(gradeCount = 1, rubric = "p", rubricName = "Talk", id = 3)
        var state by mutableStateOf(stateOf(levelsGone(gradeCount = 3), other, merge))
        show({ state }, Modifier.width(390.dp))

        fun assertJoined() {
            assertTexts(
                "“Essay” was changed on two devices",
                "The levels from Windows are used. 3 grades have no level any more. Choose them again in grading.",
                "The levels of “Talk” were changed on Windows",
            )
            onAllNodesWithText("The levels of “Oral” were changed on Windows").assertCountEquals(0)
            onAllNodesWithText("OK").assertCountEquals(2)
        }

        assertJoined()
        // In both orders the joined line stands first, above the other rubric.
        onAllNodesWithText("OK")[0].performClick()
        state = stateOf(merge, other, levelsGone(gradeCount = 3))
        waitForIdle()
        assertJoined()
        onAllNodesWithText("OK")[0].performClick()

        assertEquals(List<SyncChangesCommand>(2) { SyncChangesCommand.Confirm(setOf(1L, 2L)) }, commands)
    }

    @Test
    fun aCombinedRubric_tellsSetAsideGradesBeforeThoseWithoutALevel() = runComposeUiTest {
        show(
            stateOf(
                levelsGone(gradeCount = 1),
                combined(taken = emptySet(), overruled = setOf(RubricPart.Criteria)),
                previewSetAside(id = 4, isSeen = false),
            ),
        )

        onNodeWithText(
            "The criteria of this device are used. 2 grades were set aside, each for a criterion that could no longer be graded. " +
                "1 grade has no level any more. Choose it again in grading.",
        ).assertExists()
    }

    private fun scaleGone(
        isScaleLocked: Boolean,
        rubric: String = "r",
        rubricName: String = "Oral",
        device: AccountDevice? = windows,
        id: Long = 5,
    ) = SyncNotice.ScaleGone(id, previewRowKey(SyncCollectionType.Rubrics, rubric), device, rubricName, isScaleLocked)

    @Test
    fun scaleGone_saysWhetherAnotherScaleCanBeChosen_andOkSendsItsId() = runComposeUiTest {
        show(
            stateOf(
                scaleGone(isScaleLocked = false, id = 7),
                scaleGone(isScaleLocked = true, rubric = "p", rubricName = "  ", device = null, id = 8),
            ),
        )

        assertTexts(
            "The grade scale of “Oral” was deleted on Windows",
            "Its evaluations show no results until you choose another scale for the rubric or, if the rubric offers it, " +
                "restore the old one.",
            "The grade scale of a rubric was deleted on another device",
            "Its evaluations show no results for now. Their grades are kept. Open the rubric to restore the scale, or " +
                "duplicate the rubric to use another one.",
        )
        onAllNodesWithText("OK").assertCountEquals(2)
        onAllNodesWithText("OK")[0].performClick()
        onNodeWithText("OK to all").performClick()

        assertEquals(
            listOf<SyncChangesCommand>(SyncChangesCommand.Confirm(setOf(7L)), SyncChangesCommand.Confirm(setOf(7L, 8L))),
            commands,
        )
    }

    @Test
    fun scaleGone_joinsNeitherTheCombinedRubricNorTheLevelsOfItsRubric() = runComposeUiTest {
        show(stateOf(levelsGone(gradeCount = 3), scaleGone(isScaleLocked = false), combined(setOf(RubricPart.Name), emptySet())))

        assertTexts(
            "“Essay” was changed on two devices",
            "The name from Windows is used. 3 grades have no level any more. Choose them again in grading.",
            "The grade scale of “Oral” was deleted on Windows",
            "Its evaluations show no results until you choose another scale for the rubric or, if the rubric offers it, " +
                "restore the old one.",
        )
        onAllNodesWithText("OK").assertCountEquals(2)
        onAllNodesWithText("OK")[1].performClick()

        assertEquals(listOf<SyncChangesCommand>(SyncChangesCommand.Confirm(setOf(5L))), commands)
    }

    @Test
    fun aClassDeletedHere_isSaidSo() = runComposeUiTest {
        val notice = SyncNotice.ClassIsBack(
            id = 1,
            subject = previewRowKey(SyncCollectionType.Classes, "k"),
            device = null,
            className = "Chemistry class",
            evaluationName = "Reading test",
            wasDeletedHere = true,
        )
        show(stateOf(notice))

        assertTexts("Chemistry class is back", "It was deleted on this device, but “Reading test” on another device uses it.")
    }

    private fun rubricBack(
        id: Long,
        deleted: DeletedWhere,
        rubricName: String = "Oral exam",
        evaluationName: String = "Reading test",
        device: AccountDevice? = windows,
    ) = SyncNotice.RubricIsBack(id, previewRowKey(SyncCollectionType.Rubrics, "r$id"), device, rubricName, evaluationName, deleted)

    @Test
    fun aRubricThatIsBack_saysWhereItWasDeleted_andOpensIt() = runComposeUiTest {
        show(stateOf(*DeletedWhere.entries.mapIndexed { index, deleted -> rubricBack(index + 1L, deleted) }.toTypedArray()))

        onAllNodesWithText("“Oral exam” is back").assertCountEquals(3)
        assertTexts(
            "It was deleted on this device, but “Reading test” on Windows uses it.",
            "It was deleted on Windows, but “Reading test” on this device uses it.",
            "It was deleted, but “Reading test” on Windows uses it.",
        )
        onAllNodesWithText("Open rubric")[1].performClick()
        assertEquals(listOf("r2"), openedRubrics)
        onAllNodesWithText("OK")[1].performClick()
        assertEquals(listOf<SyncChangesCommand>(SyncChangesCommand.Confirm(setOf(2L))), commands)
    }

    @Test
    fun aRubricThatIsBack_withoutNamesAndDevice() = runComposeUiTest {
        val nameless = DeletedWhere.entries.mapIndexed { index, deleted -> rubricBack(index + 1L, deleted, " ", "", device = null) }
        show(stateOf(*nameless.toTypedArray()))

        onAllNodesWithText("A rubric is back").assertCountEquals(3)
        assertTexts(
            "It was deleted on this device, but an evaluation on another device uses it.",
            "It was deleted on another device, but an evaluation on this device uses it.",
            "It was deleted, but an evaluation on another device uses it.",
        )
    }

    /** In German a rubric is neuter and a class feminine: the text of one is wrong for the other. */
    @Test
    fun aRubricThatIsBack_inGermanAndSpanish() {
        val texts = mapOf(
            "de" to listOf(
                "„Oral exam“ ist wieder da",
                "Es wurde auf diesem Gerät gelöscht, aber „Reading test“ auf Windows verwendet es.",
                "Es wurde auf Windows gelöscht, aber „Reading test“ auf diesem Gerät verwendet es.",
                "Es wurde gelöscht, aber „Reading test“ auf Windows verwendet es.",
                "Ein Raster ist wieder da",
            ),
            "es" to listOf(
                "“Oral exam” ha vuelto",
                "Se eliminó en este dispositivo, pero “Reading test” en Windows la usa.",
                "Se eliminó en Windows, pero “Reading test” en este dispositivo la usa.",
                "Se eliminó, pero “Reading test” en Windows la usa.",
                "Ha vuelto una rúbrica",
            ),
        )
        texts.forEach { (language, expected) ->
            inLanguage(language) {
                runComposeUiTest {
                    val named = DeletedWhere.entries.mapIndexed { index, deleted -> rubricBack(index + 1L, deleted) }
                    show(stateOf(*named.toTypedArray(), rubricBack(4, DeletedWhere.UNKNOWN, rubricName = "")))

                    onAllNodesWithText(expected.first()).assertCountEquals(3)
                    onAllNodesWithText(expected[3]).assertCountEquals(2)
                    expected.drop(1).filter { it != expected[3] }.forEach { onAllNodesWithText(it).assertCountEquals(1) }
                }
            }
        }
    }

    private fun inLanguage(language: String, block: () -> Unit) {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag(language))
            block()
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test
    fun aReportWithoutAMailApp_showsTheAddress() = runComposeUiTest {
        val notice = refused(SyncCollectionType.Rubrics, "Essay")
        show(SyncChangesUIState(isLoaded = true, changes = stateOf(notice).changes, reportNotOpened = notice.subject))

        onNodeWithText("No mail app could be opened. You can write to gradingscaleapp@gmail.com.").assertExists()
    }

    @Test
    fun inANarrowWindowWithLargeText_everyActionStaysInReach() = runComposeUiTest {
        show(previewSyncChanges(), widthDp = 320, fontScale = 2f)

        listOf("See the 2 grades", "Open class", "Try again", "Send report", "OK to all").forEach { action ->
            onNode(hasScrollToNodeAction()).performScrollToNode(hasText(action))
            val bounds = onNodeWithText(action).fetchSemanticsNode().boundsInRoot
            assertEquals(true, bounds.left >= 0f && bounds.right <= 320f && bounds.width > 0f, "$action: $bounds")
        }
    }
}
