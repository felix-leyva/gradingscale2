package de.felixlf.gradingscale2.spike.s0

import app.cash.sqldelight.db.SqlDriver
import de.felixlf.gradingscale2.Database
import kotlinx.coroutines.CancellationException

/** Immediate foreign-key errors and `SAVEPOINT` inside the driver's own transaction. */
suspend fun transactionChecks(driver: SqlDriver): List<CheckResult> =
    listOf(foreignKeyError(driver)) +
        // API 16-27 may take `ROLLBACK TO` for a full rollback; a leading `;` is the known way around it.
        listOf("ROLLBACK TO", ";ROLLBACK TO").flatMap { listOf(rollbackTo(driver, it), outerRollback(driver, it)) }

private suspend fun foreignKeyError(driver: SqlDriver): CheckResult {
    var thrown: String? = null
    Database(driver).transaction {
        driver.insertClass("fk-before")
        try {
            driver.run("INSERT INTO class_student VALUES ('fk-before', 'no-such-student', 0)")
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (refused: Throwable) {
            thrown = "${refused::class.simpleName}: ${refused.message?.take(80)}"
        }
        driver.insertClass("fk-after")
    }
    val kept = driver.classes("fk-")
    return CheckResult(
        "a bad foreign key throws at once and the work around it commits",
        thrown != null && kept == listOf("fk-after", "fk-before"),
        "threw $thrown; committed $kept",
    )
}

private suspend fun rollbackTo(driver: SqlDriver, statement: String): CheckResult {
    val prefix = "sp${statement.length}-"
    val failure = failureOf {
        Database(driver).transaction {
            driver.insertClass("${prefix}before")
            driver.run("SAVEPOINT unit")
            driver.insertClass("${prefix}inner")
            driver.run("$statement unit")
            driver.run("RELEASE unit")
            driver.insertClass("${prefix}after")
        }
    }
    val kept = driver.classes(prefix)
    return CheckResult(
        "'$statement' drops only the inner work",
        failure == null && kept == listOf("${prefix}after", "${prefix}before"),
        "committed $kept${failure?.let { "; threw $it" }.orEmpty()}",
    )
}

private suspend fun outerRollback(driver: SqlDriver, statement: String): CheckResult {
    val prefix = "out${statement.length}-"
    val failure = failureOf {
        Database(driver).transaction {
            driver.insertClass("${prefix}before")
            driver.run("SAVEPOINT unit")
            driver.insertClass("${prefix}inner")
            driver.run("$statement unit")
            driver.insertClass("${prefix}later")
            rollback()
        }
    }
    val kept = driver.classes(prefix)
    return CheckResult(
        "an outer rollback after '$statement' still removes the later work",
        failure == null && kept.isEmpty(),
        "left $kept${failure?.let { "; threw $it" }.orEmpty()}",
    )
}

private suspend fun failureOf(block: suspend () -> Unit): String? = try {
    block()
    null
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (failed: Throwable) {
    "${failed::class.simpleName}: ${failed.message?.take(120)}"
}

private suspend fun SqlDriver.insertClass(id: String) = run("INSERT INTO school_class VALUES ('$id', 'n', 0)")

private suspend fun SqlDriver.classes(prefix: String) =
    strings("SELECT id FROM school_class WHERE id LIKE '$prefix%' ORDER BY id")
