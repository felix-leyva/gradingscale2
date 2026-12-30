# :data:persistance:sharedprefs — user preferences

## Purpose
Persists the few user preferences, the help marks already seen, the signed-in account's marker and an unfinished account deletion as one JSON document with KStore, on every platform. (Not Android `SharedPreferences`.)

## Public surface
- `preferencesModule` — binds `PreferencesDao`, `SignedInAccountDao`, `AccountDeletionDao` and `SeenCoachMarksDao` (interfaces in `:core:domain`); platform part via `getPlatformPreferencesModule()`.
- `AppPreferences`, `PreferenceStore` (= `KStore<AppPreferences>`), `PreferencesDaoImpl`, `SignedInAccountDaoImpl`, `AccountDeletionDaoImpl`, `SeenCoachMarksDaoImpl`.

## How it works
- `AppPreferences`: `lastSelectedGradeScaleId`, `gradingAutoAdvance` (default true), `gradingAxesSwapped` (default false), `acceptedSharingRules` (default null = the sharing rules were never accepted here, #298; nothing clears it), `signedInAccount` (default null; uid, email, provider as text, confirmed; no token), `pendingAccountDeletion` (default null; uid, choice, stage as text; an unknown stage is read as `Online`, #123; `keepsShares` and `sharesToStop` (#138), missing = stop none that was not shown), `seenCoachMarks` (default empty; `CoachMarkScreen` names as text, #351: an unknown name is ignored when read and kept when another is added).
- `PreferencesDaoImpl`: getters are flows over `store.updates`; setters do a read-modify-write and return `Option` (`None` when storing fails).
- Location of preferences.json: Android `filesDir`; iOS the app's Documents directory; desktop the unversioned AppDirs user-data directory (copied once from the older versioned directory `1` if only that one exists; that name is fixed and does not follow `versionCode`).
- Web: `localStorage` key `StorageUtils.Keys.PREFERENCES` through `PersistentStoreFactory` of `:data:persistance:wasmjs-storage`.
- Android, iOS and desktop wrap the file codec in `ResilientCodec`: an undecodable file is cleared and the defaults are used, so a corrupt file cannot stop the app.
- iOS marks preferences.json as excluded from backup (#91) when the store is provided and, through `AfterWriteCodec`, after every write: KStore replaces the file on save, which drops the mark.
- `preferencesJson` encodes defaults and ignores unknown keys, so files from older and newer versions still decode.

## Depends on / used by
- Depends on `:core:domain`, KStore (`kstore-file` except on web), AppDirs (JVM), `:data:persistance:wasmjs-storage` (Wasm).
- Used by `:composeApp`. `PreferencesDao` is consumed by `PreferencesRepositoryImpl` in `:core:usecases:impl`.

## Verify
- `./gradlew :data:persistance:sharedprefs:jvmTest` — runs `src/commonTest` and `src/jvmTest`.
- `./gradlew :data:persistance:sharedprefs:compileKotlinWasmJs` — CI does not compile Wasm.

## Gotchas and open work
- Adding a preference: give the field a default in `AppPreferences` (old files have no key), add the methods to `PreferencesDao` in `:core:domain`, then to the repository in `:core:usecases:impl` and the fake DAO in its tests.
- `ResilientCodec` keeps no backup of a cleared file, unlike the web codec.
- The iOS provider is separate code from Android/desktop and has no test.
