package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.Database
import de.felixlf.gradingscale2.entities.sync.store.SqlStoredRelations
import de.felixlf.gradingscale2.testfixtures.ClassesDaos
import de.felixlf.gradingscale2.testfixtures.ClassesDaosContract
import kotlinx.coroutines.runBlocking
import kotlin.test.assertEquals

/**
 * The shared classes contract against the SQLDelight backend (in-memory SQLite, foreign keys on). After each test the rosters
 * fit their classes as the sync engine understands it, or it would "repair" what the teacher's own changes have left.
 */
internal class ClassesSqlDaosTest : ClassesDaosContract() {
    override suspend fun createDaos(): ClassesDaos {
        val driver = SqlClassesDaosFactory.inMemoryDriver()
        val daos = SqlClassesDaosFactory.create(driver)
        val relations = SqlStoredRelations(Database(driver).syncReconcileQueries)
        return ClassesDaos(
            rubricDao = daos.rubricDao,
            evaluationDao = daos.evaluationDao,
            gradeDao = daos.gradeDao,
            studentDao = daos.studentDao,
            classDao = daos.classDao,
            onClose = {
                val differences = runBlocking { relations.rosterDifferences() }
                daos.close()
                assertEquals(emptyList(), differences)
            },
            foreignKeyViolations = daos.foreignKeyViolations,
        )
    }
}
