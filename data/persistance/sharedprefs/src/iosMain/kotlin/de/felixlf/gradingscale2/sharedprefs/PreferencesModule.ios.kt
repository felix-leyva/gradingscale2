package de.felixlf.gradingscale2.sharedprefs

import de.felixlf.gradingscale2.entities.sync.device.InstallationId
import io.github.xxfast.kstore.file.FileCodec
import io.github.xxfast.kstore.storeOf
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.io.files.Path
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSLog
import platform.Foundation.NSNumber
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSUserDomainMask

@OptIn(ExperimentalForeignApi::class)
private fun providePreferenceStore(): PreferenceStore {
    val fileManager: NSFileManager = NSFileManager.defaultManager
    val documentsUrl: NSURL = fileManager.URLForDirectory(
        directory = NSDocumentDirectory,
        appropriateForURL = null,
        create = false,
        inDomain = NSUserDomainMask,
        error = null,
    )!!

    val filePath = "${documentsUrl.path}/preferences.json"
    val fileCodec = FileCodec<AppPreferences>(file = Path(filePath), json = preferencesJson)
    // Files written by earlier versions are not excluded yet, so mark them before the first save.
    excludeFromBackup(filePath)
    return storeOf(
        codec = ResilientCodec(AfterWriteCodec(fileCodec) { excludeFromBackup(filePath) }),
        default = AppPreferences.default,
    )
}

/** Keeps the settings out of the iCloud and computer backups of the device. */
@OptIn(ExperimentalForeignApi::class)
private fun excludeFromBackup(filePath: String) {
    if (!NSFileManager.defaultManager.fileExistsAtPath(filePath)) return
    val excluded = NSURL.fileURLWithPath(filePath).setResourceValue(
        value = NSNumber(bool = true),
        forKey = NSURLIsExcludedFromBackupKey,
        error = null,
    )
    if (!excluded) NSLog("GradingScale: could not exclude the settings from backup")
}

private fun provideInstallationId(): InstallationId = StoredInstallationId(KeychainInstallationIdPlace())

actual fun getPlatformPreferencesModule(): Module = module {
    single { create(::providePreferenceStore) }
    single { create(::provideInstallationId) }
}
