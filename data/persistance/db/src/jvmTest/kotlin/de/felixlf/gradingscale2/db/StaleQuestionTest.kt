package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.PushSupport.saveStudent
import de.felixlf.gradingscale2.db.PushSupport.storeTeacherData
import de.felixlf.gradingscale2.db.SetupData.catchUp
import de.felixlf.gradingscale2.db.SetupData.fill
import de.felixlf.gradingscale2.db.SetupData.names
import de.felixlf.gradingscale2.db.SetupData.serverData
import de.felixlf.gradingscale2.db.SetupData.storeOtherData
import de.felixlf.gradingscale2.db.SetupDevice.Companion.setupTest
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupAnswer
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** An answer only holds for what the teacher has seen: otherwise nothing is done and the state asks again. */
class StaleQuestionTest {
    private suspend fun SetupDevice.bothSides(): SyncSetupQuestion.BothHaveData {
        fill()
        world.storeOtherData()
        openApp()
        return question()
    }

    private suspend fun SetupDevice.assertRefused(answer: SyncSetupAnswer, before: Map<String, List<Map<String, String?>>>) {
        assertEquals(SyncSetupAnswer.AskedAgain, answer)
        assertEquals(before, dump())
        assertNull(ownerUid())
    }

    @Test
    fun a_class_more_here_asks_again_for_both_answers() = setupTest {
        val shown = bothSides()
        world.daos.seedClass("new", "9z").assertWritten()
        val before = dump()

        assertRefused(setup.combine(shown), before)
        assertEquals(2, question<SyncSetupQuestion.BothHaveData>().here.classes)
        assertRefused(setup.useAccountData(shown), before)
    }

    @Test
    fun fewer_data_here_than_shown_is_fine() = setupTest {
        val shown = bothSides()
        world.daos.studentDao.deleteStudent("pia").assertWritten()

        assertEquals(SyncSetupAnswer.Done, setup.useAccountData(shown))
        settle()
        assertEquals(listOf("Ada", "Ben"), names("student"))
    }

    @Test
    fun a_row_more_in_the_account_asks_again_before_combining() = setupTest {
        val laptop = fill()
        world.storeOtherData()
        openApp()
        val shown = question<SyncSetupQuestion.BothHaveData>()
        laptop.saveStudent("late", "Late")
        laptop.catchUp()
        val before = dump()

        assertRefused(setup.combine(shown), before)
        assertEquals(3, question<SyncSetupQuestion.BothHaveData>().inAccount.students)
        assertEquals(SyncSetupAnswer.Done, setup.combine(question()))
    }

    /** M3: "use my account" removes what is here, so the account must still hold what was shown. */
    @Test
    fun an_account_with_less_than_shown_never_replaces_the_data_here() = setupTest {
        val laptop = fill()
        world.storeOtherData()
        openApp()
        val shown = question<SyncSetupQuestion.BothHaveData>()
        laptop.daos.studentDao.deleteStudent("ben").assertWritten()
        laptop.catchUp()
        val before = dump()

        assertRefused(setup.useAccountData(shown), before)
        assertEquals(1, question<SyncSetupQuestion.BothHaveData>().inAccount.students)
    }

    @Test
    fun an_emptied_account_never_replaces_the_data_here() = setupTest {
        val laptop = fill()
        world.storeOtherData()
        openApp()
        val shown = question<SyncSetupQuestion.BothHaveData>()
        laptop.daos.deleteRubricWithEvaluations("r1").assertWritten()
        laptop.daos.classDao.deleteClass("k1").assertWritten()
        laptop.daos.studentDao.deleteStudent("ben").assertWritten()
        laptop.daos.studentDao.deleteStudent("e1/s0").assertWritten()
        laptop.scaleDao.deleteGradeScale("scale-a").assertWritten()
        laptop.catchUp()
        val before = dump()

        assertRefused(setup.useAccountData(shown), before)
        // Still asked, not combined by itself: the teacher wanted to drop what is here
        val again = question<SyncSetupQuestion.BothHaveData>()
        assertEquals(0, again.inAccount.rubrics + again.inAccount.students + again.inAccount.ownScales)
        assertRefused(setup.useAccountData(again), before)
    }

    @Test
    fun another_sign_in_between_question_and_answer_does_nothing() = setupTest {
        val shown = bothSides()
        fill("uid-2") { storeTeacherData() }
        accounts.signInAs("uid-2")
        pass()
        assertEquals("uid-2", question<SyncSetupQuestion.BothHaveData>().accountUid)
        val before = dump()

        assertRefused(setup.combine(shown), before)
        assertRefused(setup.useAccountData(shown), before)
    }

    @Test
    fun an_answer_after_the_sign_out_does_nothing() = setupTest {
        val shown = bothSides()
        accounts.signOut()
        pass()
        val before = dump()

        assertRefused(setup.combine(shown), before)
        assertEquals(SyncSetupState.Off, state)
    }

    @Test
    fun an_answer_twice_does_nothing_the_second_time() = setupTest {
        val shown = bothSides()
        assertEquals(SyncSetupAnswer.Done, setup.combine(shown))
        settle()
        val before = dump()

        assertEquals(SyncSetupAnswer.AskedAgain, setup.useAccountData(shown))
        assertEquals(before, dump())
    }

    private suspend fun SetupDevice.otherAccount(): SyncSetupQuestion.DataOfOtherAccount {
        world.storeOtherData()
        openApp()
        settle()
        accounts.signOut()
        pass()
        world.saveStudent("unsent", "Unsent")
        accounts.signInAs("uid-2")
        pass()
        return question()
    }

    @Test
    fun an_unsent_change_more_asks_again_before_replacing() = setupTest {
        val shown = otherAccount()
        world.saveStudent("later", "Later")
        val before = dump()

        assertEquals(SyncSetupAnswer.AskedAgain, setup.replaceOtherData(shown))

        assertEquals(before, dump())
        assertEquals("uid-1", ownerUid())
        assertEquals(2, question<SyncSetupQuestion.DataOfOtherAccount>().unsentChanges)
    }

    @Test
    fun a_grade_set_aside_since_the_question_asks_again_before_replacing() = setupTest {
        val shown = otherAccount()
        world.driver.sql("INSERT INTO sync_parked VALUES ('lost:criterionGrades~a~b~c', 0, 'x', 'LOST_CRITERION', '')")
        val before = dump()

        assertEquals(SyncSetupAnswer.AskedAgain, setup.replaceOtherData(shown))

        assertEquals(before, dump())
    }

    @Test
    fun another_owner_between_question_and_answer_does_nothing() = setupTest {
        val shown = otherAccount()
        world.driver.sql("UPDATE sync_state SET uid = 'uid-3'")
        val before = dump()

        assertEquals(SyncSetupAnswer.AskedAgain, setup.replaceOtherData(shown))

        assertEquals(before, dump())
    }

    @Test
    fun a_third_account_cannot_use_the_answer_of_the_second() = setupTest {
        val shown = otherAccount()
        accounts.signInAs("uid-3")
        pass()
        val before = dump()
        val server = serverData()

        assertEquals(SyncSetupAnswer.AskedAgain, setup.replaceOtherData(shown))

        assertEquals(before, dump())
        assertEquals(server, serverData())
    }
}
