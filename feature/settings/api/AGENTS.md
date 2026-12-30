# :feature:settings:api — opening the settings

## Purpose
The contract through which `composeApp` shows the settings (#396). No route: it is a window, not a destination.

## Public surface
- `SettingsWindowEntry` (`fun interface`): `@Composable invoke(onDismiss)`. It chooses sheet or dialog itself.

## Depends on / used by
- Depends on no project module. Bound in `settingsFeatureModule` (`impl`), used by `SettingsHost` of `:composeApp`.

## Verify
No test source sets. `./gradlew :feature:settings:impl:jvmTest :composeApp:jvmTest`.
