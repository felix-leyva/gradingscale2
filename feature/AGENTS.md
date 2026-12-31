# feature — screens, one folder per feature

## Map
- `calculator/` — tab: convert points, percentage and grade on one scale.
- `gradescales/` — tab: create and edit grade scales and grades, copy an exam table.
- `importer/` — tab: fetch remote scales and copy one into the local database; find and preview shared scales and rubrics.
- `weightedcalculator/` — tab: weighted average graded on a scale.
- `rubric/` — rubrics, evaluations and grading.
- `classes/` — classes and students, shown inside the "Rubrics & Classes" tab.
- `account/` — signing in with email or Google (#103, #102), the ways to sign in to one account (#104), signing out, deleting the account (#123); shown only in a build with the release switch on (#225).
- `sharing/` — "Share a copy" of a grade scale or rubric (#130), "My shared items" with stop sharing, and "Report" (#131); shown only in a build with the release switch on (#225) and a server for shared items.
- `export/` — windows that hand over grades as an Excel file (`.xlsx`) or a copied table (#134, #319); in every build, not behind the release switch.
- `settings/` — one window with the settings of the calculators (#397), the privacy policy and the version (#396); in every build, not behind the release switch.

## Shared pattern
- `api` holds the contract `composeApp` uses: `*ScreenEntry` / `*WindowEntry` interfaces, plus `NavKey` routes in `rubric` and `classes`.
- `impl` holds UIModels, UIState, commands, ViewModels, composables and one public Koin module; the rest is `internal`.
- Features never depend on each other. `composeApp` connects them, for example by handing the classes windows to rubric screens.
- Help marks (#351): elements that the app explains have `Modifier.coachMarkAnchor` of `:core:ui`. Moving, replacing, renaming or removing one updates its mark in the same change (root `AGENTS.md`).
- `rubric`, `classes`, `account`, `sharing`, `export` and `settings` build state with plain flows; the other four still use Molecule (`importer` uses plain flows for its shared part). New code uses plain flows.

## Adding a feature
Create `api` and `impl`, include them in `/settings.gradle.kts`, add them as dependencies and Koin modules in `composeApp`, add the Kover entries in `/build.gradle.kts`, and write their `AGENTS.md` files. A window that has to survive a change of tab or size is hosted above the navigation, as `SettingsHost` and `AccountHost` of `composeApp` do.
