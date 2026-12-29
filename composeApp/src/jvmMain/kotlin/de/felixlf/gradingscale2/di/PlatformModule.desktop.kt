package de.felixlf.gradingscale2.di

import de.felixlf.gradingscale2.device.AppVisibilityState
import de.felixlf.gradingscale2.device.DesktopOwnDevice
import de.felixlf.gradingscale2.device.PlainBackgroundTime
import de.felixlf.gradingscale2.entities.features.export.ExportFileSaver
import de.felixlf.gradingscale2.entities.features.export.TableClipboardExporter
import de.felixlf.gradingscale2.entities.sync.device.AppVisibility
import de.felixlf.gradingscale2.entities.sync.device.BackgroundTime
import de.felixlf.gradingscale2.entities.sync.device.OwnDevice
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.export.AppWindow
import de.felixlf.gradingscale2.export.AwtSaveFileDialog
import de.felixlf.gradingscale2.export.JvmExportFileSaver
import de.felixlf.gradingscale2.export.JvmTableClipboardExporter
import de.felixlf.gradingscale2.export.SaveFileDialog
import de.felixlf.gradingscale2.utils.DesktopDispatcherProvider
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single

private fun provideAppVisibilityState() = AppVisibilityState(runsWhileHidden = true)

actual fun getApplicationModule() =
    module {
        single<DesktopDispatcherProvider>() bind DispatcherProvider::class
        single<JvmTableClipboardExporter>() bind TableClipboardExporter::class
        single<AppWindow>()
        single<AwtSaveFileDialog>() bind SaveFileDialog::class
        single<JvmExportFileSaver>() bind ExportFileSaver::class
        single { create(::provideAppVisibilityState) } bind AppVisibility::class
        single<PlainBackgroundTime>() bind BackgroundTime::class
        single<DesktopOwnDevice>() bind OwnDevice::class
    }
