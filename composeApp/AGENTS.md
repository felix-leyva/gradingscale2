# :composeApp — shared app shell, navigation and DI root

## Purpose
Composes every core, feature and data module into the app: starts Koin, hosts `App()`, navigation and the adaptive bars and rails. Desktop, iOS and web start here; Android goes through `/androidApp`.

## Public surface
- `App()`; `koinSetup(config)`, `mainModule`, `getApplicationModule()` (per platform: `DispatcherProvider`, `TableClipboardExporter`, `AppVisibility`, `BackgroundTime`, `ExportFileSaver`).
- Entry points: `main()` (desktop `src/jvmMain/kotlin/de/felixlf/gradingscale2/Main.kt`, web `src/wasmJsMain/kotlin/de/felixlf/gradingscale2/main.kt`), `MainViewController()`, `DependenciesProviderHelper` + `Koin.get(objCClass)` (Swift).
- `PersistentScaffold`, `PersistentSnackbarHost`, `ScaffoldState`, `AppState`. All navigation types are `internal`.

## How it works
- Start: `koinSetup` once per process (adds the Napier logger; callers: `GradingScaleApp`, iOS `AppDelegate`, both `main()`s). On Android it must run in `Application.onCreate`: `ForegroundActivity` of `:data:authFirebase` is created then and must see the first Activity. Desktop then runs `DatabaseSchemaInitializer.initSchema()` and creates the `AuthTokenProvider` and, with the release switch on, the `AccountService` before the window (`restoreStoredIdentities`), which restores the stored session and account off the Swing thread.
- Android only: `GradingScaleApp` calls `Koin.startOldAppImport()` (`androidMain/oldapp`, #222) after `koinSetup`. It waits for the first list of grade scales, so that the built-in ones get their fixed keys first, then runs `OldAppImport` of `:data:persistance:db`; a failure shows a snackbar and the next start tries again.
- Web start (`startup/WebStartup`): after `koinSetup`, `WebDatabaseOpener.open()` runs first and `App()` is composed only on `Ready`. Nothing that touches a DAO may run before it: no other tab may hold the database, and the old web data must be copied first. The other states are shown by `StartupStatusContent` (common code, so it has previews and a JVM render test).
- `App()`: `initDiagnostics()`, `AppTheme`, `AppShell`. `AppShell` is `SharedTransitionLayout`, `ExportHost`, `AccountHost`, `AppNavigationSuite { MainNavHost }`; `NavTestApp` draws it too, so put new wiring there and not in `App()`.
- Screens are `*ScreenEntry` / `*WindowEntry` interfaces from feature `:api` modules, resolved with `koinInject`. This module hands the classes windows to rubric screens, so those features stay independent.
- Release switch (#225, root `AGENTS.md`): `account/AccountHost` alone asks `AccountFeatures` about account screens. Off: it hands `null` instead of `AccountSlots` and resolves no entry, because drawing one creates the `AccountService`. `accountFeatureModule` is loaded in every build, so it must stay lazy. New account UI becomes a slot. A sync engine is not part of the app; whoever adds it updates `di/ReleaseSwitchTest`.
- Signals for the sync worker (#115), in `device/`, bound per platform in `getApplicationModule()` and asked for by nobody yet: they must stay lazy (`SyncSignalsTest`), as they are in every build.
  - `AppVisibilityState` (`AppVisibility`): hidden until a window calls `onWindowShown`. Nothing calls it yet; the host of the sync service will, from the lifecycle, on the main thread. `runsWhileHidden` is false on Android and iOS.
  - `BackgroundTime`: `LentBackgroundTime` over `IosSystemTime` on iOS. It gives the time back inside the expiration handler, because iOS ends an app that is late. Elsewhere `PlainBackgroundTime` just runs the block.
- Accounts (#103), switch on: exactly one account button per window (`scaffold/AccountPlaces`): pinned at the bottom of the main rail, or, without a rail, in the title of the lists (`LocalListTopBarExtras` of `:core:ui`; Grades List and the calculators have no title and so no button). The "sign-in expired" notice goes to the list titles in every window. `AccountHost` also hosts the sign-in window, above the navigation, so a running call survives a change of tab or size; it is a window, not a route.
- "Export my data" (#134, `export/`), in every build: `ExportHost` hosts the window above the navigation and provides `LocalExportDataAction`. With the switch on, `AccountHost` provides an action which first closes the sign-in window (one window at a time). With it off, `export/ownbutton` puts a button of its own in the places of the account button; to drop it, delete that package and its one use in `AppShell`.
- `ExportFileSaver` per platform. No saver may log a file name, path, exception or content.
  - Android: one "Save as" dialog per file (`DocumentPicker`). `ExportSaverHost` registers it all the time, because an answer can come after the process ended: an empty document left by it is deleted, one with content stays. It asks for the MIME type the device gives the extension as well as the file's own (`pickerMimeTypes`), or an existing CSV is greyed out and cannot be overwritten.
  - Desktop: AWT `FileDialog` per file, written beside the target and moved over it; a link stays a link and a replaced file keeps its POSIX permissions. A file written by an earlier call is not replaced by another type ("Try again"), and "same file" is what the file system says (`Files.isSameFile`). The window steps back from `alwaysOnTop` for the dialog and for "Show in folder" (`AppWindow`).
  - Web: one download per file with a pause between, or the browser drops the second. It cannot tell whether a file arrived.
  - iOS: one share sheet with copies in a temporary folder. `TemporaryExports` deletes copies before the next export and, for an ended process, once at the first appearance of `ExportHost` in a process, never when it appears again. Not when a sheet which took them closes: that app may still read. After a cancelled or failed sheet, or a failed write, they go at once.
- `shareWindowFor` (`navigation`) gives the grade scale list and the rubric editor the share window of `:feature:sharing`, or null when `SharingAvailability` says no: then nothing about sharing shows. It passes no sign-in window yet (a window over a window needs its own tests).
- `reportWindowFor` does the same for the report window, which the Import tab opens over the preview of a shared item.
- `AppNavState` (tab, part, one route stack per `RubricPart`, `ImportPlace`) is one value; only `AppNavController` changes it. `partOf(route)` alone decides which stack owns a route.
- `open`/`openGrading` do nothing outside the Rubrics & Classes tab, and callbacks use `whileOnTop`: late answers and double taps must not pull the user away. `close`/`replace` name their route for the same reason.
- In Rubrics, `open` keeps an already open wizard/editor (unfinished work).
- After an import, or "Open mine", `ImportedCopies` (kept in `MainNavHost`, as the Import tab is dropped on leaving) calls `AppNavController.showCopies(part)`: Grades List gets `scaleToShow`, a rubric is opened from the snackbar or at once with `openCopy`, which works from any tab and puts the editor on top of an open wizard or editor. `showCopies` does nothing when the teacher has left Import, or has a wizard or editor open in Rubrics.
- "Find shared rubrics" in the rubric list is `openImport(Rubrics)`: it switches to the Import tab, keeping its country. The card is passed only when `SharingAvailability` says so.
- `MainNavHost` keeps all three part stacks composed so hidden screens keep ViewModels. The Grades List entry also stays composed; the other tabs are dropped on leaving, because calculators read the selected scale only when created. Transitions are `None` (desktop resize freeze).
- State is saved as JSON text (`AppNavStateCodec`); anything unreadable gives `AppNavState.Start`. `AppNavState` fields have no defaults on purpose, so old texts fail uniformly.
- A new route needs: `navSavedStateConfiguration`, `partOf`, `navEntryProvider`, `isEditing` if it has a coloured title, and `allRoutes` in `src/commonTest`.
- `NavigationLayout.forWindow`: low window (<480 dp) → one or two thin rails; narrow or tabletop → bottom bar; else icon or label rail (labels from 640 dp height). Rail-reduced width is exposed as `LocalContentWidth`.
- Desktop `io` dispatcher is `limitedParallelism(1)`: overlapping SQLite writes hit `SQLITE_BUSY` and one is lost.

## Depends on / used by
- Depends on all `:core:*`, all `:feature:*:api` and `:impl`, `:data:{authFirebase,network,diagnostics,persistance:db,persistance:sharedprefs}`; `:tools:preview-renderer` in `jvmTest`.
- Used by `/androidApp` and by `/iosApp` (Xcode wrapper, not a Gradle module; links the static framework `ComposeApp`).
- A module added to `mainModule` also needs a direct dependency here.

## Verify
- `./gradlew :composeApp:jvmTest :composeApp:testAndroidHostTest` (`src/jvmTest` drives the real `App()` UI through `NavTestApp`).
- `./gradlew :composeApp:compileKotlinJvm :composeApp:compileKotlinWasmJs` (Koin graph check; CI compiles neither Wasm nor iOS). iOS test binaries are disabled.

## Gotchas and open work
- Keep the Conveyor rewiring block at the bottom of `build.gradle.kts`.
- Desktop packages run on a `jlink` runtime, Gradle runs and tests on a full JDK, so a missing JDK module shows only in a package. The two packagers choose separately: `nativeDistributions.modules` in `build.gradle.kts` (Compose) and `conveyor.conf` (Conveyor detects with `jdeps` and reads nothing from Compose). Both need `jdk.localedata`, which `jdeps` cannot see: without it every locale writes numbers the US way (CSV export, #134). To check, run `:composeApp:createRuntimeImage` and use a copy of the image with the `java` of the same JDK (the image has none).
- `src/accountWebResources` holds the web page `/desktop-signin` of the desktop app (#105; `docker/nginx.conf` maps the address). `build.gradle.kts` adds the folder only with `-Pgradingscale.accountFeatures=true`, so web pages of account features go there and not into `src/wasmJsMain/resources` (`AccountWebResourcesTest`). Its pure script is tested by `node --test composeApp/web-tests/*.test.mjs` (workflow `web-pages.yml`).
- `src/jsMain` is not built (no `js` target); it only holds the web Firebase template and notes. The Wasm page `src/wasmJsMain/resources/index.html` loads firebase-config.js, which is gitignored and must be put into `src/wasmJsMain/resources` (`/build-wasmjs.sh` copies it from either folder into the deploy folder).
- Web `main()` shows the "could not be opened" screen if `koinSetup` fails. The desktop window is `alwaysOnTop`, except while a sign-in waits for the browser (#105), which it would cover, and around the export (`AppWindow`).
- `/iosApp`: the Xcode build phase runs `:composeApp:embedAndSignAppleFrameworkForXcode`; `/iosApp/iosApp/iOSApp.swift` calls `FirebaseApp.configure()` then `setupKoin()`; it needs the gitignored GoogleService-Info.plist; Sentry and Firebase come from Swift packages. `/build-ios.sh` builds it locally.
