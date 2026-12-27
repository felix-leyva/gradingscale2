# Releasing the Android app to Play internal testing

## Once, in Play Console
- The app uses Play App Signing (app bundles need it), and the keystore below is its registered **upload** key.
- Testing > Internal testing has a list of testers; each opens the opt-in link once.

## Once, on the computer that releases
Both files live in `~/.config/gradingscale2/release/`, never in the repository.

1. **Signing**: `signing.properties` (`chmod 600`, it holds passwords in plain text):
   ```
   storeFile=/path/to/the/upload/keystore.jks
   storePassword=...
   keyAlias=...
   keyPassword=...
   ```
   A relative `storeFile` starts at this folder. Another file: `-Pgradingscale.signingFile=<path>`.
2. **Upload**: `play-service-account.json`, the key of a service account ([Google's steps](https://developers.google.com/android-publisher/getting_started)):
   - In a Google Cloud project, enable the Google Play Developer API, create a service account and add a JSON key. It needs no Cloud role.
   - In Play Console > Users and permissions, invite its e-mail address. Give it access to this app only, with the permission to release to testing tracks, not to production.

   Instead of the file, the variable `ANDROID_PUBLISHER_CREDENTIALS` can hold the JSON.

## The 2.0 release branch
Version 2.0 is built and uploaded from `release/2.0`, cut at version code 101 (576f31f8), because `main` goes on with later work: the branch has no export screen (#134). A fix goes into `main` first and then into `release/2.0`, each with its own pull request; CI runs for both. A new upload needs a new `versionCode`, raised the same way.

## Each release
1. Raise `versionCode` in `gradle/libs.versions.toml` if it was uploaded before: Play takes each number once.
2. On an up-to-date `release/2.0` for version 2.0 (`main` for a later one), with the real `SENTRY_DSN`, `androidApp/google-services.json` and `GRADINGSCALE_BASE_URL` in `local.properties`:
   ```
   ./gradlew clean :androidApp:publishReleaseBundle
   ```
   It builds, signs and releases to the **internal testing** track. Testers get it from Play. It refuses a build with `gradingscale.accountFeatures` on. It only sees the switch of its own run: do not pass it a bundle built earlier (`--artifact-dir`).

Without the upload part, `./gradlew :androidApp:bundleRelease` leaves a signed bundle in `androidApp/build/outputs/bundle/release/` to upload by hand.
