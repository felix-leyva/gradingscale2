# :data:persistance:sharedprefs — user preferences

## Purpose
Persists the few user preferences, the help marks already seen, the signed-in account's marker and an unfinished account deletion as one JSON document with KStore, on every platform. Beside it, and on purpose not in it, the installation id (#117). (Not Android `SharedPreferences`.)

## Public surface
- `preferencesModule` — binds `PreferencesDao`, `SignedInAccountDao`, `AccountDeletionDao`, `SeenCoachMarksDao` and `InstallationId` (interfaces in `:core:domain`); platform part via `getPlatformPreferencesModule()`.
- `AppPreferences`, `PreferenceStore` (= `KStore<AppPreferences>`), `PreferencesDaoImpl`, `SignedInAccountDaoImpl`, `AccountDeletionDaoImpl`, `SeenCoachMarksDaoImpl`.

## How it works
- `AppPreferences`: `lastSelectedGradeScaleId`, `gradingAutoAdvance` (default true), `gradingAxesSwapped` (default false), `acceptedSharingRules` (default null = the sharing rules were never accepted here, #298; nothing clears it), `signedInAccount` (default null; uid, email, provider as text, confirmed; no token), `pendingAccountDeletion` (default null; uid, choice, stage as text; an unknown stage is read as `Online`, #123; `keepsShares` and `sharesToStop` (#138), missing = stop none that was not shown), `seenCoachMarks` (default empty; `CoachMarkScreen` names as text, #351: an unknown name is ignored when read and kept when another is added), `chosenGradePercentage` (default null = never chosen, #397; a `ChosenGradePercentage` name as text, an unknown one is read as `Lowest`; no sign-out or deletion clears it), `shownDecimals` (the same for `ShownDecimals`, #398; unknown = `Two`; each of the two is read on its own). The pending deletion's `isDeletedElsewhere` (#121) is false when missing.
- `PreferencesDaoImpl`: getters are flows over `store.updates`; setters do a read-modify-write and return `Option` (`None` when storing fails).
- Location of preferences.json: Android `filesDir`; iOS the app's Documents directory; desktop the unversioned AppDirs user-data directory of `BuildConfigs.DATA_NAME`, which differs in development (#374, `JvmFoldersTest`) (copied once from the older versioned directory `1` if only that one exists; that name is fixed and does not follow `versionCode`).
- Web: `localStorage` key `StorageUtils.Keys.PREFERENCES` through `PersistentStoreFactory` of `:data:persistance:wasmjs-storage`.
- Android, iOS and desktop wrap the file codec in `ResilientCodec`: an undecodable file is cleared and the defaults are used, so a corrupt file cannot stop the app.
- iOS marks preferences.json as excluded from backup (#91) when the store is provided and, through `AfterWriteCodec`, after every write: KStore replaces the file on save, which drops the mark.
- **Installation id** (`StoredInstallationId` over a platform's `InstallationIdPlace`): a random id, made once when it is first asked for, by which the sync engine tells this installation from a copy of its database. Only the engine asks, so a default build never makes one. It answers what is stored (read back after writing), and `None` if the place cannot be read or written: never "missing", or a locked device would lose its id. `InstallationIdPlace.create` leaves what is there: two desktop processes can look at the same moment, and both end with the first id. Known limit: if the file holds text that is no id, two processes that replace it at the same moment can still get two.

| Platform | Place |
|---|---|
| Android | `installation-id` in `noBackupFilesDir`, which no backup and no device transfer takes |
| Desktop | `installation-id` in the AppDirs **config** directory, not beside the database (on Windows both can be in one folder) |
| iOS | Keychain, `AfterFirstUnlockThisDeviceOnly`: in no iCloud backup of another device, and it survives an uninstall |
| Web | `localStorage` key `StorageUtils.Keys.INSTALLATION_ID`; the database is in OPFS |

- `src/fileMarkerMain` is shared by Android and desktop (`java.nio`).
- `preferencesJson` encodes defaults and ignores unknown keys, so files from older and newer versions still decode.

## Depends on / used by
- Depends on `:core:domain`, KStore (`kstore-file` except on web), AppDirs (JVM), `:data:persistance:wasmjs-storage` (Wasm).
- Used by `:composeApp`. `PreferencesDao` is consumed by `PreferencesRepositoryImpl` in `:core:usecases:impl`.

## Verify
- `./gradlew :data:persistance:sharedprefs:jvmTest` — runs `src/commonTest` and `src/jvmTest`.
- `./gradlew :data:persistance:sharedprefs:compileKotlinWasmJs` — CI does not compile Wasm.

## Gotchas and open work
- Adding a preference: give the field a default in `AppPreferences` (old files have no key; store an enum as text, or an unknown name makes the file undecodable and it is erased with the sign-in marker), add the methods to `PreferencesDao` in `:core:domain`, then to the repository in `:core:usecases:impl` and the fake DAO in its tests.
- `ResilientCodec` keeps no backup of a cleared file, unlike the web codec.
- The iOS provider is separate code from Android/desktop and has no test; neither has the Keychain place, which was only compiled.
- Never move the installation id into the data folder, `preferences.json` or a backup, and never delete it with the data of the teacher: the next start would take what is left for an old copy.
