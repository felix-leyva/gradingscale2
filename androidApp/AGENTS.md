# :androidApp — Android application shell

## Purpose
The installable Android app: `Application`, `Activity`, manifest and launcher resources. All shared code, including Android actuals, lives in `/composeApp` and the other KMP modules (AGP 9 does not allow the KMP plugin in an application module).

## Public surface
- `GradingScaleApp` (`Application`) and `MainActivity`, both referenced from `src/main/AndroidManifest.xml`. Nothing depends on this module.

## How it works
- `GradingScaleApp.onCreate` calls `koinSetup { androidContext(...); androidLogger() }`, then `startOldAppImport()` of `:composeApp`.
- `MainActivity` calls `enableEdgeToEdge()` and sets `App()` from `:composeApp`.
- The manifest asks only for `INTERNET` and `ACCESS_NETWORK_STATE` (for `:data:network`; Firebase Auth brings it anyway), both granted at install without a dialog. It uses `adjustResize`, and lists a long `configChanges` set, so rotation, resize, theme, locale or font-scale changes do not recreate the Activity.
- `applicationId`, `versionCode`, `versionName` and SDK levels come from `/gradle/libs.versions.toml`.
- The `applicationId` is `androidApplicationId` = `de.felixlf.gradingscale`, the package of the app already on Google Play, so that a release updates it (#221). The `namespace`, the Kotlin packages and the other platforms stay `de.felixlf.gradingscale2`: `adb` commands use the former, class names the latter (`am start -n de.felixlf.gradingscale/de.felixlf.gradingscale2.MainActivity`).
- A release needs a `versionCode` above every one already uploaded to Play; the published 0.17 is below 100.
- A development build (plugin `android-environment`, #374) has the id `de.felixlf.gradingscale.dev` and the name "Grading Scale Dev" (`appLabel` in the manifest), so it is installed beside the published app and has its own data: `am start -n de.felixlf.gradingscale.dev/de.felixlf.gradingscale2.MainActivity`.
- `GoogleReturnActivity` (class in `:data:authFirebase`, declared here by its full name) takes Google's answer from `google-return.html` of the web app (#279, `/data/authFirebase/AGENTS.md`). Any web page can start it, so a build without accounts has it switched off: `android:enabled="${accountFeatures}"`, a placeholder which `android-environment` sets from the release switch. `verify<Variant>GoogleReturn` (plugin `android-google-return`) runs with `assemble`/`bundle` and fails if the merged manifest does not have it once and switched as the build is.
- The google-services plugin configures Firebase in production from the gitignored google-services.json in this folder. In development it gets the file that `writeDevelopmentGoogleServices` makes under `build/`, without the database address; with no usable JSON that is a placeholder with which no sign-in works.
- App data is in no system backup and no phone-to-phone transfer (#91): `allowBackup="false"`, `backup_rules.xml` (Android up to 11) and `data_extraction_rules.xml` (12+). `allowBackup` alone does not stop device transfer on 12+.
- `src/main/res/xml/locales_config.xml` (`android:localeConfig`) lists the languages offered for the app in the system settings; it must match the string folders of `:core:ui` (`DeclaredLocalesTest` in `:composeApp`).
- `verify<Variant>BackupExclusion` (plugin `android-backup-exclusion`) runs with `assemble`/`bundle` and fails if the merged manifest or a rule file loses that protection.
- Release builds enable R8 code optimization and resource shrinking via AGP 9.5's `optimization { enable = true }` (full mode, `proguard-android-optimize.txt` defaults; no custom keep rules for code needed so far—library consumer rules cover Koin compiler plugin, `kotlinx.serialization`, SQLDelight, Firebase, Ktor, and Sentry). A resource read by name (`getIdentifier`) is removed unless a `tools:keep` names it: `src/main/res/raw/google_client_keep.xml` does so for `default_web_client_id` (#279).
- `verify<Variant>NoDevTools` (plugin `android-release-hygiene`) runs with `assemble`/`bundle` on release variants and fails if `PreviewActivity` or any `ui.tooling` component leaks into the merged release manifest (`compose-preview-tooling` is `debugImplementation` here only).
- `sentry-android` generates and embeds `io.sentry.ProguardUuids` and uploads the R8 mapping file when `SENTRY_ORG`, `SENTRY_PROJECT_NAME`, and `SENTRY_AUTH_TOKEN` are set and the build is production (override with `-Pgradingscale.uploadSentryMapping=false`). Play AAB bundles `mapping.txt` automatically.
- `lintChecks` runs Google Play Policy Insights (`com.google.play.policy.insights:insights-lint`); `LoginCredentials` is disabled because `0.1.5` calls `context.getMainProject()` during module analysis, which AGP 9.5 rejects as `LintError`.
- Adaptive launcher icons (`ic_launcher.xml`, `ic_launcher_round.xml`) include a `<monochrome>` layer (`ic_launcher_monochrome.xml`).
- Release signing and upload come from the plugin `android-release-publishing` (#259, [RELEASING.md](RELEASING.md)): signing only if `~/.config/gradingscale2/release/signing.properties` exists (else the release is unsigned, as on CI), and `publishReleaseBundle` goes to Play's internal testing track. The release commands turn accounts on, and `verifyPublication` refuses a build that lacks a part of them. Publishing releases the app to testers: run it only when the owner asks.
- Everything of the release variant, `publish*`, `promote*` and `upload*` need `-Pgradingscale.env=production` (plugin `production-only-releases`, #374).
- In production `preBuild` runs two tasks from `build.gradle.kts`:
  - `checkAndCreateGoogleServices`: writes google-services.json here from env `GOOGLE_SERVICES` if missing.
  - `checkAndCreateIosGoogleServices`: writes the iOS GoogleService-Info.plist under `/iosApp/iosApp` from env `GOOGLE_IOS_SECRET` if missing.

## Depends on / used by
- Depends on `:composeApp`, AndroidX activity-compose and koin-android.
- Used by: nothing.

## Verify
- `./gradlew :androidApp:assembleDebug` (needs an Android SDK; with `-Pgradingscale.env=production` also a google-services.json or `GOOGLE_SERVICES`).
- No test source sets; behaviour is tested in `:composeApp` and the modules below it.

## Gotchas and open work
- The backup check reads the rule files in `src/main/res/xml` only: never override them in another source set or a versioned `xml-vNN` folder.
- `compose-preview-tooling` (`ui-tooling`) belongs in `debugImplementation` here only—never in `androidMain` of KMP libraries, or two exported `PreviewActivity` entries ship in the release manifest.
- The file written from `GOOGLE_SERVICES` appears at execution time, after other modules have already been configured, so `configureFirebaseBuildConfig()` in `/build-logic` reads the variable itself while the file is missing.
