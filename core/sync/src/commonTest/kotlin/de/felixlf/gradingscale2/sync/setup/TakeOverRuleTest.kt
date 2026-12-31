package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.setup.DataCounts
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion
import de.felixlf.gradingscale2.entities.sync.store.SyncState
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.account
import de.felixlf.gradingscale2.sync.setup.AccountFixtures.unreadable
import de.felixlf.gradingscale2.sync.setup.ExampleFixtures.changed
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.builtIn
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.evaluation
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.key
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.local
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.schoolClass
import de.felixlf.gradingscale2.sync.setup.SetupFixtures.student
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** What a take-over may do, from what the teacher was shown and what is there when it writes. */
class TakeOverRuleTest {
    private val signedIn = Account("b", "b@school.test", AccountProvider.Password, isEmailConfirmed = true)
    private val ownClass = arrayOf<Any>(schoolClass("k"), student("s"))
    private val none = DataCounts(rubrics = 0, classes = 0, students = 0, evaluations = 0, ownScales = 0)
    private val oneClass = none.copy(classes = 1, students = 1)

    private fun moment(
        local: LocalContent = local(*ownClass),
        content: AccountContent = account(schoolClass("other"), student("t")),
        owner: String? = null,
        unsent: Int = 0,
    ) = TakeOverMoment(
        owner = SyncState(owner, owner?.let { "device" }, "a@school.test", null, 1, 0, owner != null, false, null, null),
        unsentChanges = unsent,
        local = local,
        snapshot = AccountSnapshot("b", content, lastWrite = 7, devices = persistentListOf()),
        shipped = ExampleFixtures.content,
        account = signedIn,
    )

    private fun shown(here: DataCounts = oneClass, inAccount: DataCounts = oneClass, accountUid: String = "b") =
        SyncSetupQuestion.BothHaveData(accountUid, here, inAccount, lastDevice = null, lastChange = 7)

    private fun otherData(unsent: Int, ownerUid: String = "a", accountUid: String = "b") =
        SyncSetupQuestion.DataOfOtherAccount(ownerUid, accountUid, "a@school.test", "b@school.test", unsent)

    private val combines = TakeOverVerdict.Proceed(removesLocal = false)
    private val usesAccount = TakeOverVerdict.Proceed(removesLocal = true, keepsCalculator = true)
    private val replaces = TakeOverVerdict.Proceed(removesLocal = true, keepsCalculator = false)

    private fun judge(choice: TakeOverChoice, moment: TakeOverMoment) = TakeOverRule.judge(choice, moment)

    private fun assertAsks(choice: TakeOverChoice, moment: TakeOverMoment) =
        assertIs<TakeOverVerdict.AskAgain>(judge(choice, moment), "$choice").question

    @Test
    fun without_an_answer_only_one_side_may_hold_data() {
        assertEquals(combines, judge(TakeOverChoice.Automatic, moment(local = local())))
        assertEquals(combines, judge(TakeOverChoice.Automatic, moment(local = local(builtIn()))))
        assertEquals(combines, judge(TakeOverChoice.Automatic, moment(content = account(builtIn()))))
        assertEquals(shown(), assertAsks(TakeOverChoice.Automatic, moment()))
        assertEquals(TakeOverVerdict.Stale, judge(TakeOverChoice.Automatic, moment(owner = "a")))
    }

    @Test
    fun an_answer_holds_for_the_counts_that_were_shown_and_for_fewer() {
        listOf(TakeOverChoice.Combine(shown()), TakeOverChoice.Combine(shown(here = oneClass.copy(students = 5)))).forEach {
            assertEquals(combines, judge(it, moment()), "$it")
        }
        assertEquals(usesAccount, judge(TakeOverChoice.UseAccountData(shown()), moment()))
    }

    @Test
    fun one_row_more_of_any_kind_asks_again() {
        val more = listOf(
            oneClass.copy(rubrics = -1),
            oneClass.copy(classes = 0),
            oneClass.copy(students = 0),
            oneClass.copy(evaluations = -1),
            oneClass.copy(ownScales = -1),
        )

        more.forEach {
            assertAsks(TakeOverChoice.Combine(shown(here = it)), moment())
            assertAsks(TakeOverChoice.Combine(shown(inAccount = it)), moment())
            assertAsks(TakeOverChoice.UseAccountData(shown(here = it)), moment())
        }
    }

    @Test
    fun using_the_account_needs_everything_that_was_shown_to_be_still_there() {
        val bigger = listOf(
            oneClass.copy(rubrics = 1),
            oneClass.copy(classes = 2),
            oneClass.copy(students = 2),
            oneClass.copy(evaluations = 1),
            oneClass.copy(ownScales = 1),
        )

        bigger.forEach { assertAsks(TakeOverChoice.UseAccountData(shown(inAccount = it)), moment()) }
        assertEquals(usesAccount, judge(TakeOverChoice.UseAccountData(shown(inAccount = none)), moment()))
    }

    /** Also an account of which nothing was shown and nothing is there: removing for it would remove for nothing. */
    @Test
    fun using_an_account_without_data_of_a_teacher_asks_again() {
        val empty = moment(content = account(builtIn()))

        assertAsks(TakeOverChoice.UseAccountData(shown(inAccount = none)), empty)
    }

    @Test
    fun rows_that_cannot_be_read_are_data_of_the_account() {
        val unread = moment(content = account(unreadable(key(SyncCollectionType.CriterionGrades, "e", "s", "c"))))

        assertEquals(usesAccount, judge(TakeOverChoice.UseAccountData(shown(inAccount = none)), unread))
    }

    @Test
    fun an_answer_for_another_account_or_an_owned_database_is_stale() {
        val choices = listOf(
            TakeOverChoice.Combine(shown(accountUid = "c")),
            TakeOverChoice.UseAccountData(shown(accountUid = "c")),
        )

        choices.forEach { assertEquals(TakeOverVerdict.Stale, judge(it, moment()), "$it") }
        assertEquals(TakeOverVerdict.Stale, judge(TakeOverChoice.Combine(shown()), moment(owner = "a")))
        assertEquals(TakeOverVerdict.Stale, judge(TakeOverChoice.UseAccountData(shown()), moment(owner = "b")))
    }

    @Test
    fun replacing_holds_for_the_owner_the_sign_in_and_the_unsent_changes_that_were_shown() {
        val choice = TakeOverChoice.ReplaceOtherData(otherData(unsent = 2))

        assertEquals(replaces, judge(choice, moment(owner = "a", unsent = 2)))
        assertEquals(replaces, judge(choice, moment(owner = "a", unsent = 0)))
        assertEquals(otherData(unsent = 3), assertAsks(choice, moment(owner = "a", unsent = 3)))
        assertEquals(TakeOverVerdict.Stale, judge(choice, moment(owner = "c")))
        assertEquals(TakeOverVerdict.Stale, judge(choice, moment(owner = null)))
    }

    @Test
    fun an_untouched_example_on_one_side_or_on_both_needs_no_answer() {
        val german = ExampleFixtures.german()
        val english = ExampleFixtures.english()

        assertEquals(combines, judge(TakeOverChoice.Automatic, moment(local = local(builtIn(), german))))
        assertEquals(combines, judge(TakeOverChoice.Automatic, moment(content = account(english))))
        assertEquals(combines, judge(TakeOverChoice.Automatic, moment(local = local(german), content = account(english))))
        assertEquals(shown(), assertAsks(TakeOverChoice.Automatic, moment(local = local(ownClass.toList(), german))))
    }

    @Test
    fun an_example_that_is_changed_or_used_while_the_question_is_open_asks_again() {
        val example = ExampleFixtures.german()
        val changed = local(ownClass.toList(), example.changed { copy(subject = "History") })
        val used = local(ownClass.toList(), example, evaluation("e", ExampleFixtures.ID))
        val choices = listOf(TakeOverChoice.Combine(shown()), TakeOverChoice.UseAccountData(shown()))

        choices.forEach { choice ->
            assertEquals(oneClass.copy(rubrics = 1), asBoth(assertAsks(choice, moment(local = changed))).here)
            assertEquals(oneClass.copy(rubrics = 1, evaluations = 1), asBoth(assertAsks(choice, moment(local = used))).here)
        }
    }

    private fun asBoth(question: SyncSetupQuestion) = assertIs<SyncSetupQuestion.BothHaveData>(question)

    @Test
    fun replacing_never_removes_the_data_of_the_signed_in_account() {
        val own = TakeOverChoice.ReplaceOtherData(otherData(unsent = 0, ownerUid = "b"))

        assertEquals(TakeOverVerdict.Stale, judge(own, moment(owner = "b")))
        assertEquals(TakeOverVerdict.Stale, judge(TakeOverChoice.ReplaceOtherData(otherData(0, accountUid = "c")), moment(owner = "a")))
    }
}
