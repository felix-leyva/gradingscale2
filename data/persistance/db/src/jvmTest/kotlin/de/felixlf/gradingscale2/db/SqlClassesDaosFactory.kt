package de.felixlf.gradingscale2.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import de.felixlf.gradingscale2.Database
import de.felixlf.gradingscale2.DatabaseSchemaInitializer
import de.felixlf.gradingscale2.entities.daos.rubric.CriterionGradeDaoImpl
import de.felixlf.gradingscale2.entities.daos.rubric.EvaluationDaoImpl
import de.felixlf.gradingscale2.entities.daos.rubric.EvaluationDbMapper
import de.felixlf.gradingscale2.entities.daos.rubric.RosterSyncSql
import de.felixlf.gradingscale2.entities.daos.rubric.RubricCriteriaSync
import de.felixlf.gradingscale2.entities.daos.rubric.RubricDaoImpl
import de.felixlf.gradingscale2.entities.daos.rubric.RubricDbMapper
import de.felixlf.gradingscale2.entities.daos.rubric.RubricSqlReferenceValidator
import de.felixlf.gradingscale2.entities.daos.rubric.RubricSyncExecutor
import de.felixlf.gradingscale2.entities.daos.rubric.SchoolClassDaoImpl
import de.felixlf.gradingscale2.entities.daos.rubric.SchoolClassDbMapper
import de.felixlf.gradingscale2.entities.daos.rubric.SchoolClassSyncExecutor
import de.felixlf.gradingscale2.entities.daos.rubric.StudentDaoImpl
import de.felixlf.gradingscale2.entities.daos.rubric.StudentRestoreSql
import de.felixlf.gradingscale2.entities.daos.rubric.StudentSnapshotSql
import de.felixlf.gradingscale2.entities.daos.rubric.TransitionalEvaluationClassDaoImpl
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.testfixtures.ClassesDaos
import java.util.Properties

/** Wires the SQL DAOs exactly like sqlDaoModule, over an in-memory database (foreign keys on unless told otherwise). */
internal object SqlClassesDaosFactory {
    fun inMemoryDriver(foreignKeys: Boolean = true): JdbcSqliteDriver =
        JdbcSqliteDriver(
            JdbcSqliteDriver.IN_MEMORY,
            Properties().apply { if (foreignKeys) put("foreign_keys", "true") },
        )

    suspend fun create(
        driver: JdbcSqliteDriver = inMemoryDriver(),
        initializeSchema: Boolean = true,
        dispatcherProvider: DispatcherProvider = SqlTestDispatchers,
    ): ClassesDaos {
        if (initializeSchema) DatabaseSchemaInitializer(driver).initSchema()
        val db = Database(driver)
        val rubricMapper = RubricDbMapper()
        val referenceValidator = RubricSqlReferenceValidator(db.rubricQueries)
        val syncExecutor = RubricSyncExecutor(db.rubricQueries, rubricMapper, RubricCriteriaSync(db.rubricQueries))
        val rosterSync = RosterSyncSql(db.rubricQueries, db.classesQueries)
        val classSync = SchoolClassSyncExecutor(db.classesQueries, rosterSync)
        return ClassesDaos(
            rubricDao = RubricDaoImpl(db.rubricQueries, dispatcherProvider, rubricMapper, syncExecutor, referenceValidator),
            evaluationDao = EvaluationDaoImpl(db.rubricQueries, rosterSync, dispatcherProvider, EvaluationDbMapper()),
            gradeDao = CriterionGradeDaoImpl(db.rubricQueries, dispatcherProvider, rubricMapper, referenceValidator),
            studentDao = StudentDaoImpl(
                db.classesQueries,
                dispatcherProvider,
                StudentSnapshotSql(db.classesQueries),
                StudentRestoreSql(db.classesQueries, db.rubricQueries, referenceValidator, rosterSync),
            ),
            classDao = SchoolClassDaoImpl(db.classesQueries, dispatcherProvider, SchoolClassDbMapper(), classSync),
            transitionalDao = TransitionalEvaluationClassDaoImpl(
                db.rubricQueries,
                db.classesQueries,
                dispatcherProvider,
                classSync,
                rosterSync,
            ),
            onClose = driver::close,
            foreignKeyViolations = { driver.foreignKeyViolations() },
        )
    }

    private suspend fun JdbcSqliteDriver.foreignKeyViolations(): Int = executeQuery(
        identifier = null,
        sql = "PRAGMA foreign_key_check",
        // The JDBC driver is synchronous, so cursor.next() is always an immediate QueryResult.Value.
        mapper = { cursor -> QueryResult.Value(generateSequence { if (cursor.next().value) Unit else null }.count()) },
        parameters = 0,
    ).await()
}
