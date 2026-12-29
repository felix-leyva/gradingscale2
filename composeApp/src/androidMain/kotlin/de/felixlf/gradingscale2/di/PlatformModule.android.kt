package de.felixlf.gradingscale2.di

import de.felixlf.gradingscale2.device.AndroidOwnDevice
import de.felixlf.gradingscale2.device.AppVisibilityState
import de.felixlf.gradingscale2.device.PlainBackgroundTime
import de.felixlf.gradingscale2.entities.features.export.ExportFileSaver
import de.felixlf.gradingscale2.entities.features.export.TableClipboardExporter
import de.felixlf.gradingscale2.entities.sync.device.AppVisibility
import de.felixlf.gradingscale2.entities.sync.device.BackgroundTime
import de.felixlf.gradingscale2.entities.sync.device.OwnDevice
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.export.AndroidExportFileSaver
import de.felixlf.gradingscale2.export.AndroidTableClipboardExporter
import de.felixlf.gradingscale2.export.DocumentPicker
import de.felixlf.gradingscale2.export.Documents
import de.felixlf.gradingscale2.util.AndroidDispatcherProvider
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single

private fun provideAppVisibilityState() = AppVisibilityState(runsWhileHidden = false)

actual fun getApplicationModule() =
    module {
        single<AndroidDispatcherProvider>() bind DispatcherProvider::class
        single<AndroidTableClipboardExporter>() bind TableClipboardExporter::class
        single<Documents>()
        single<DocumentPicker>()
        single<AndroidExportFileSaver>() bind ExportFileSaver::class
        single { create(::provideAppVisibilityState) } bind AppVisibility::class
        single<PlainBackgroundTime>() bind BackgroundTime::class
        single<AndroidOwnDevice>() bind OwnDevice::class
    }
