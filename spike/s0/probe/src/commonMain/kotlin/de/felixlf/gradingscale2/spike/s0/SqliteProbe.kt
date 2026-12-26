package de.felixlf.gradingscale2.spike.s0

import app.cash.sqldelight.db.SqlDriver

/** Runs through the SQLDelight driver the app uses; the platform SQLite CLI would hide driver behaviour. */
suspend fun probeSqlite(driver: SqlDriver): List<CheckResult> {
    val foreignKeys = driver.single("PRAGMA foreign_keys")
    val version = driver.single("SELECT sqlite_version()")
    val header = listOf(
        CheckResult("foreign_keys on", foreignKeys == "1", "PRAGMA foreign_keys = $foreignKeys"),
        CheckResult("version", true, "sqlite_version() = $version"),
    )
    if (foreignKeys != "1") return header
    driver.createSyncTables()
    return header + cascadeChecks(driver) + captureChecks(driver) + transactionChecks(driver)
}
