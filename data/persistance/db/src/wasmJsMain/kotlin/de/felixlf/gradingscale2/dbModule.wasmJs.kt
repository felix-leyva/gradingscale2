@file:Suppress("ktlint:standard:filename")

package de.felixlf.gradingscale2

import de.felixlf.gradingscale2.db.DriverFactory
import de.felixlf.gradingscale2.db.WasmJsDriverFactory
import de.felixlf.gradingscale2.db.WebDatabaseOpener
import de.felixlf.gradingscale2.db.WebDatabaseOpenerImpl
import de.felixlf.gradingscale2.webmigration.LegacyWebMigration
import de.felixlf.gradingscale2.webmigration.LegacyWebReader
import de.felixlf.gradingscale2.webmigration.LegacyWebWriter
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single

/** A lambda instead of a builder function makes the Koin compiler plugin report every DAO as missing. */
private fun provideDriverFactory(): DriverFactory = WasmJsDriverFactory()

internal actual fun getDbPlatformModule(): Module =
    module {
        single { create(::provideDriverFactory) }
        includes(sqlDaoModule)
        single<LegacyWebReader>()
        single<LegacyWebWriter>()
        single<LegacyWebMigration>()
        single<WebDatabaseOpenerImpl>() bind WebDatabaseOpener::class
    }
