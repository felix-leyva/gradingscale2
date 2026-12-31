# feature/settings — the settings of the app

## Map
- `api/` — the window as an entry for `composeApp`.
- `impl/` — the window and its Koin module.

## Together
One window for what a teacher sets for the whole app (#396), with the privacy policy and the version. It is in every build, not behind the release switch, and asks for nothing of accounts or sync: with accounts on, the app hands in the row "Account and sync" (#446). The app decides where the button stands (`scaffold/WindowCorner.kt` in `composeApp`) and hosts the window above the navigation. Design: `settings/` in the `felix-leyva/gradingscale2design` repository.
