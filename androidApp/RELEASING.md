# Releasing the Android app to Play internal testing

The same Gradle command works locally, in GitHub Actions, and in GitLab CI:

```bash
./gradlew clean :androidApp:publishReleaseBundle -Pgradingscale.env=production -Pgradingscale.accountFeatures=true
```

Without `-Pgradingscale.env=production` a build is a development one and every release task is refused (#374). It counts only on the command line, not in a `gradle.properties` or a variable.

It builds the release `.aab`, runs backup-exclusion and (once `#297` merges) release-manifest/R8 checks, signs the bundle, uploads the R8 mapping file to Sentry (once `#297` merges), refuses an incomplete build (below) and a development database, and publishes to Google Play's **internal testing** track. Promoting to production stays a manual step in Play Console.

`-Pgradingscale.accountFeatures=true` puts accounts, sync and sharing into the app (#225); without it they are left out and everything else works. The publish tasks depend on `:androidApp:verifyPublication`, which refuses a build that is unsigned or has no `GRADINGSCALE_BASE_URL`, and with accounts also one that lacks
- `GRADINGSCALE_SHARED_URL`: no account deletion, sync or sharing,
- `GRADINGSCALE_WEB_APP_URL` as a plain `https://` address, or a web OAuth client (`client_type` 3) of `de.felixlf.gradingscale` in `google-services.json`: no Google button.

`bundleRelease` does not run that check by itself, so name it too when the bundle may be uploaded by hand.

## Before the first release with accounts
- The security rules are on the production EU database, and sync is switched on there (`firebase/AGENTS.md`).
- The web app is published **with accounts** first ([DEPLOYMENT.md](../docker/DEPLOYMENT.md)): Google's answer comes back to the app through its `/google-return.html`, Play links to its `/delete-account.html`, the sharing windows of the app to its `/sharing-terms.html`, and the first synchronisation to its `/student-data-terms.html`.
- The secrets `GRADINGSCALE_SHARED_URL` and `GRADINGSCALE_WEB_APP_URL` are in the `play-internal` environment, and `GOOGLE_SERVICES` holds the web OAuth client.
- In Play Console: the Data safety form, the address of the deletion page and a test account for the reviewer (`gradingscale2design`, `sync/account-release-privacy.md`, which also lists what the privacy policy needs).
- On a computer that ran development builds: the rule on old data in the root `AGENTS.md`.
- A new `versionCode` and `versionName` (below).

## Where R8 mappings go
- **Google Play Console (Android Vitals)**: embedded automatically inside the `.aab` at `BUNDLE-METADATA/com.android.tools.build.obfuscation/proguard.map`.
- **Sentry**: uploaded automatically during `bundleRelease` / `publishReleaseBundle` when `SENTRY_ORG`, `SENTRY_PROJECT_NAME`, and `SENTRY_AUTH_TOKEN` are set (override with `-Pgradingscale.uploadSentryMapping=false`).
- **CI backup artifact**: GitHub Actions (and the GitLab example below) archives `mapping.txt`, `configuration.txt`, and the signed `.aab` for 90 days as a fallback for local `retrace`.

## Once, in Play Console
- The app uses Play App Signing (app bundles need it), and the keystore below is its registered **upload** key.
- Testing > Internal testing has a list of testers; each opens the opt-in link once.

## Option A: Local release (files in `~/.config/gradingscale2/release/`)
Never commit these files to the repository.

1. **Signing**: `signing.properties` (`chmod 600`, plain-text passwords):
   ```properties
   storeFile=/path/to/the/upload/keystore.jks
   storePassword=...
   keyAlias=...
   keyPassword=...
   ```
   A relative `storeFile` starts at this folder. Another file: `-Pgradingscale.signingFile=<path>`.
2. **Upload**: `play-service-account.json`, the key of a service account ([Google's steps](https://developers.google.com/android-publisher/getting_started)):
   - Enable the Google Play Developer API, create a service account, and add a JSON key (no Cloud role needed).
   - Invite its e-mail address in Play Console > Users and permissions with access to this app only (testing tracks, not production).
3. **Config**: set `SENTRY_DSN` (plus `SENTRY_ORG`, `SENTRY_PROJECT_NAME`, `SENTRY_AUTH_TOKEN` for mapping upload) as environment variables (the build does not read them from `local.properties`), provide `androidApp/google-services.json` (or `GOOGLE_SERVICES`), and set `GRADINGSCALE_BASE_URL` in `local.properties` or as an environment variable. For accounts add `GRADINGSCALE_WEB_APP_URL` the same way and `GRADINGSCALE_SHARED_URL` as an environment variable of the one command, never in `local.properties` (root `AGENTS.md`).

## Option B: Environment variables (local shell, GitHub Actions, or GitLab CI)
Signing resolves in priority order: `-Pgradingscale.signingFile`, `ANDROID_*` environment variables, then `~/.config/gradingscale2/release/signing.properties`. If any `ANDROID_KEYSTORE_*` / `ANDROID_KEY_*` variable is set, all four are required.

| Variable | Value |
| --- | --- |
| `ANDROID_KEYSTORE_PATH` | Path to the `.jks` upload keystore file |
| `ANDROID_KEYSTORE_PASSWORD` | Keystore password |
| `ANDROID_KEY_ALIAS` | Upload key alias (e.g. `gradingscale_key`) |
| `ANDROID_KEY_PASSWORD` | Key password |
| `ANDROID_PUBLISHER_CREDENTIALS` | Play service account JSON content **or** path to the `.json` file |
| `GRADINGSCALE_BASE_URL` | Catalogue database root URL (overrides `local.properties`) |
| `GRADINGSCALE_SHARED_URL` | Root URL of the EU database with the accounts' data and the shared items |
| `GRADINGSCALE_WEB_APP_URL` | `https://` address of the published web app |
| `GOOGLE_SERVICES` | Contents of `androidApp/google-services.json` |
| `SENTRY_DSN`, `SENTRY_ORG`, `SENTRY_PROJECT_NAME`, `SENTRY_AUTH_TOKEN` | Sentry DSN and mapping upload credentials |

To build and sign locally without uploading to Play:
```bash
./gradlew :androidApp:verifyPublication :androidApp:bundleRelease -Pgradingscale.env=production -Pgradingscale.accountFeatures=true
```

## GitHub Actions (`Android Release` workflow)
[android-release.yml](../.github/workflows/android-release.yml) runs manually via `workflow_dispatch` on `main` or `release/*`, gated by the protected **`play-internal`** GitHub Environment (`felix-leyva` required reviewer).

Set these secrets in the **`play-internal`** environment (`GOOGLE_SERVICES` and `SENTRY_*` are already repository secrets):

```bash
base64 -w 0 /path/to/keystore.jks | gh secret set ANDROID_KEYSTORE_BASE64 --env play-internal
gh secret set ANDROID_KEYSTORE_PASSWORD --env play-internal
gh secret set ANDROID_KEY_ALIAS --env play-internal
gh secret set ANDROID_KEY_PASSWORD --env play-internal
gh secret set GRADINGSCALE_BASE_URL --env play-internal
gh secret set GRADINGSCALE_SHARED_URL --env play-internal
gh secret set GRADINGSCALE_WEB_APP_URL --env play-internal
gh secret set ANDROID_PUBLISHER_CREDENTIALS --env play-internal < /path/to/play-service-account.json
```

Run it from **Actions > Android Release > Run workflow** (or `gh workflow run android-release.yml --ref release/2.0 -f publish=false`):
- `publish=false` (default): builds, verifies, signs, uploads Sentry mapping (if `upload_sentry_mapping=true`), and backs up `.aab` + R8 mappings for 90 days.
- `publish=true`: also publishes the signed `.aab` to Google Play internal testing.

## GitLab CI example
The exact same Gradle command and variables work in GitLab CI (mask all secret variables; `ANDROID_KEYSTORE_PATH` and `ANDROID_PUBLISHER_CREDENTIALS` can be GitLab **File** variables):

```yaml
android_release:
  image: eclipse-temurin:17-jdk
  when: manual
  script:
    - ./gradlew clean :androidApp:publishReleaseBundle -Pgradingscale.env=production -Pgradingscale.accountFeatures=true
  artifacts:
    expire_in: 90 days
    paths:
      - androidApp/build/outputs/bundle/release/*.aab
      - androidApp/build/outputs/mapping/release/mapping.txt
      - androidApp/build/outputs/mapping/release/configuration.txt
```

## Version numbers
Both live in `gradle/libs.versions.toml`.
- `versionCode` is Play's counter and says nothing about the version: add 1 for every upload to Play, whichever branch it comes from. `main` and `release/*` share the counter, so before bumping, check the highest number on either branch and in Play Console.
- `versionName` is the version people see, `MAJOR.MINOR.PATCH`: PATCH for fixes (`2.0.1`), MINOR for features (`2.1.0`), MAJOR for a big change (`3.0.0`). It changes once per published version, so several uploads for testing can share it.
- Every version that reaches production gets a git tag, such as `v2.0.1`.
- `main` carries the next version; a published one is fixed in `main` first and then in its release branch.
- Desktop (`appVersion`) and iOS (`Info.plist`) take the same `versionName` from the next version on.

## The 2.0 release branch
Version 2.0 is built and uploaded from `release/2.0`, cut at version code 101 (`576f31f8`), because `main` goes on with later work: the branch has no export screen (`#134`). A fix goes into `main` first and then into `release/2.0`, each with its own pull request; CI runs for both. A new upload needs a new `versionCode` (see above): Play takes each number once.
