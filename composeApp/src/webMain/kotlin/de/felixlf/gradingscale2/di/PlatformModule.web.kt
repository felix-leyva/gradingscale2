package de.felixlf.gradingscale2.di

import de.felixlf.gradingscale2.device.AppVisibilityState
import de.felixlf.gradingscale2.device.PlainBackgroundTime
import de.felixlf.gradingscale2.device.WebOwnDevice
import de.felixlf.gradingscale2.entities.features.export.ExportFileSaver
import de.felixlf.gradingscale2.entities.features.export.TableClipboardExporter
import de.felixlf.gradingscale2.entities.sync.device.AppVisibility
import de.felixlf.gradingscale2.entities.sync.device.BackgroundTime
import de.felixlf.gradingscale2.entities.sync.device.OwnDevice
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.export.WebExportFileSaver
import de.felixlf.gradingscale2.export.WebTableClipboardExporter
import de.felixlf.gradingscale2.utils.DefaultDispatcherProvider
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single

private fun provideAppVisibilityState() = AppVisibilityState(runsWhileHidden = true)

/**
 * Used to provide platform specific dependencies
 * @return The platform specific module
 */
actual fun getApplicationModule() =
    module {
        single<DefaultDispatcherProvider>() bind DispatcherProvider::class
        single<WebTableClipboardExporter>() bind TableClipboardExporter::class
        single<WebExportFileSaver>() bind ExportFileSaver::class
        single { create(::provideAppVisibilityState) } bind AppVisibility::class
        single<PlainBackgroundTime>() bind BackgroundTime::class
        single<WebOwnDevice>() bind OwnDevice::class
    }
