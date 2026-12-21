package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.testfixtures.ClassesDaos
import de.felixlf.gradingscale2.testfixtures.ClassesDaosContract

/** The shared classes contract against the SQLDelight backend (in-memory SQLite, foreign keys on). */
internal class ClassesSqlDaosTest : ClassesDaosContract() {
    override suspend fun createDaos(): ClassesDaos = SqlClassesDaosFactory.create()
}
