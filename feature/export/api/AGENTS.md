# :feature:export:api — opening "Export my data"

## Purpose
The contract through which `composeApp` shows the export window (#134). No route: it is a window, not a destination.

## Public surface
- `ExportWindowEntry` (`fun interface`): `@Composable invoke(onDismiss)`, a sheet or dialog. Closing it at any time is safe; its KDoc says what still happens then.

## How it works
Bound in `exportFeatureModule` (`impl`). `composeApp`'s `ExportHost` places it. Other features do not use this module: they open the window through `LocalExportDataAction` of `:core:ui`.

## Depends on / used by
- Depends on no project module. Used by `:feature:export:impl` and `:composeApp`.

## Verify
No test source sets. `./gradlew :feature:export:impl:jvmTest :composeApp:jvmTest`.
