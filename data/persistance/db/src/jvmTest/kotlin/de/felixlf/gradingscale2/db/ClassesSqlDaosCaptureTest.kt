package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.testfixtures.ClassesDaos
import de.felixlf.gradingscale2.testfixtures.ClassesDaosContract

/** The same contract while changes are recorded: the triggers must not alter what a DAO writes, returns or tells observers. */
internal class ClassesSqlDaosCaptureTest : ClassesDaosContract() {
    override suspend fun createDaos(): ClassesDaos {
        val driver = SqlClassesDaosFactory.inMemoryDriver()
        return SqlClassesDaosFactory.create(driver).also { driver.sql("UPDATE sync_state SET capture = 1") }
    }
}
