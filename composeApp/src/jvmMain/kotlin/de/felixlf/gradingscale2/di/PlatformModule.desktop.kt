package de.felixlf.gradingscale2.di

import de.felixlf.gradingscale2.entities.features.export.TableClipboardExporter
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.export.JvmTableClipboardExporter
import de.felixlf.gradingscale2.utils.DesktopDispatcherProvider
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single

actual fun getApplicationModule() =
    module {
        single<DesktopDispatcherProvider>() bind DispatcherProvider::class
        single<JvmTableClipboardExporter>() bind TableClipboardExporter::class
    }
