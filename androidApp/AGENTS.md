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
- The google-services plugin configures Firebase from the gitignored google-services.json in this folder.
- App data is in no system backup and no phone-to-phone transfer (#91): `allowBackup="false"`, `backup_rules.xml` (Android up to 11) and `data_extraction_rules.xml` (12+). `allowBackup` alone does not stop device transfer on 12+.
- `verify<Variant>BackupExclusion` (plugin `android-backup-exclusion`) runs with `assemble`/`bundle` and fails if the merged manifest or a rule file loses that protection.
- Release signing and upload come from the plugin `android-release-publishing` (#259, [RELEASING.md](RELEASING.md)): signing only if `~/.config/gradingscale2/release/signing.properties` exists (else the release is unsigned, as on CI), and `publishReleaseBundle` goes to Play's internal testing track. Publishing releases the app to testers: run it only when the owner asks.
- `preBuild` runs two tasks from `build.gradle.kts`:
  - `checkAndCreateGoogleServices`: writes google-services.json here from env `GOOGLE_SERVICES` if missing.
  - `checkAndCreateIosGoogleServices`: writes the iOS GoogleService-Info.plist under `/iosApp/iosApp` from env `GOOGLE_IOS_SECRET` if missing.

## Depends on / used by
- Depends on `:composeApp`, AndroidX activity-compose and koin-android.
- Used by: nothing.

## Verify
- `./gradlew :androidApp:assembleDebug` (needs an Android SDK, the `SENTRY_DSN` env var and a google-services.json or `GOOGLE_SERVICES`).
- No test source sets; behaviour is tested in `:composeApp` and the modules below it.

## Gotchas and open work
- The backup check reads the rule files in `src/main/res/xml` only: never override them in another source set or a versioned `xml-vNN` folder.
- The `sentry-android` convention plugin is commented out in `build.gradle.kts`: no mapping upload for Android.
- No R8/minify setup.
- The file written from `GOOGLE_SERVICES` appears at execution time, after other modules have already been configured, so `configureFirebaseBuildConfig()` in `/build-logic` reads the variable itself while the file is missing.
