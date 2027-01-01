# GradingScale2

A grading app for teachers, built with Kotlin Multiplatform and Compose Multiplatform. It turns points into grades on non-linear grade scales, grades work with rubrics and keeps the results of classes, on Android, desktop and web (the iOS app builds from source and is not published).

**Guide for teachers:** [English](https://felix-leyva.github.io/gradingscale2/guide/) · [Deutsch](https://felix-leyva.github.io/gradingscale2/guide/de.html) · [Español](https://felix-leyva.github.io/gradingscale2/guide/es.html)

## Features

This list describes the `main` branch, which can be ahead of the published apps.

- **Grade scales**: non-linear scales with freely named grades; several are included, and more can be imported by country. A scale's table of points and grades can be copied for Word, Docs or a spreadsheet.
- **Calculators**: convert between points, percentage and grade, and combine weighted partial grades into a final grade.
- **Rubrics**: a step-by-step editor for criteria, sub-criteria, weights, levels and level descriptors, with example rubrics to start from.
- **Classes**: classes and students; each student is stored once, however many classes they are in. Classes are archived, not deleted.
- **Evaluations**: grade a class with a rubric, per criterion or by exact percentage, and export the results as an Excel file (`.xlsx`) or a copied table.
- **Settings and help**: rounding of percentages, the percentage a chosen grade stands for, and help marks that point at the real buttons.
- **Languages**: English, German and Spanish, following the device.
- **Adaptive UI**: Material 3 layouts for phones, tablets and desktop windows.
- **Data on the device**: everything a teacher enters is stored locally; on Android and iOS it is excluded from system backups. Importing needs a connection.
- **Accounts and synchronisation** (optional, Android and web): sign in with Google or email to keep grade scales, rubrics, classes and grades the same on several devices. The weighted calculator and the settings are not synchronised.

Desktop and iOS are built without accounts. Public sharing is built and not switched on yet.

## Architecture

### Hexagonal Architecture & API/Impl Modularization

The project follows **Hexagonal Architecture (Ports & Adapters)** combined with **feature-slice modularization** and strict **`:api` / `:impl` separation** across both features and use cases:

- **Hexagon Core (`:core:domain`, `:core:usecases:api`, `:core:usecases:impl`)**: `:core:domain` holds pure Kotlin domain models and outbound port interfaces (DAOs, network API, auth, diagnostics, clipboard, seed generator) with zero Compose or Koin dependencies. `:core:usecases:api` exposes pure Kotlin use case and export service interfaces, while `:core:usecases:impl` keeps all implementations and repository classes `internal`.
- **Driving Adapters — Feature Modules (`:feature:<name>:{api,impl}`)**: Ten features (`gradescales`, `calculator`, `weightedcalculator`, `importer`, `rubric` (with evaluations), `classes`, `export`, `settings`, `account`, `sharing`). Each `:api` exposes its `*ScreenEntry` or `*WindowEntry` contract; each `:impl` encapsulates its Screens, ViewModels, UIModels/UIStates, dialogs, and Koin module as `internal`. Feature `:impl` modules depend only on `:api` modules and never on sibling `:impl` or `:data:*` modules.
- **Sync engine (`:core:sync`)**: pure Kotlin, depends on `:core:domain` only, and is created only in builds with accounts.
- **Technical Core (`:core:presentation`, `:core:ui`)**: `:core:presentation` provides the `UIModel` contracts and the Molecule `StateProducer` infrastructure; `:core:ui` hosts the shared Material 3 theme, adaptive components, snackbar feedback port/impl, and Compose Multiplatform string/seed resources.
- **Driven Adapters (`:data:*`)**: `:data:network`, `:data:authFirebase`, `:data:diagnostics`, and `:data:persistance:{db,sharedprefs,wasmjs-storage}` implement the outbound port interfaces from `:core:domain` without any transitive Compose or Molecule dependency.
- **Composition Roots (`:composeApp`, `:androidApp`)**: `:composeApp` is a thin app shell that assembles all Koin modules into `mainModule`, hosts Navigation 3 (`Destinations` + `MainNavHost`), and provides platform entry points (`Main`, `MainViewController`, `main`). `:androidApp` is the thin AGP 9 Android application wrapper.

```mermaid
flowchart TD
    androidApp[":androidApp (Android Entry)"] --> composeApp[":composeApp (Composition Root / Nav3 Host)"]

    composeApp --> featureApi[":feature:*:api (*ScreenEntry)"]
    composeApp --> featureImpl[":feature:*:impl (Screens, VMs, UIModels)"]
    composeApp --> usecasesImpl[":core:usecases:impl (UseCase & Repo Impls)"]
    composeApp --> sync[":core:sync (Sync engine)"]
    sync --> coreDomain
    composeApp --> dataAdapters[":data:* (DB, Network, Auth, Diagnostics)"]

    featureImpl --> featureApi
    featureImpl --> usecasesApi[":core:usecases:api (UseCase Interfaces)"]
    featureImpl --> corePresentation[":core:presentation (Molecule UIModel)"]
    featureImpl --> coreUi[":core:ui (Theme, Shared Components, Res)"]
    featureImpl --> coreDomain[":core:domain (Pure Models & Outbound Ports)"]

    usecasesImpl --> usecasesApi
    usecasesImpl --> coreDomain
    dataAdapters --> coreDomain
    usecasesApi --> coreDomain
    corePresentation --> coreDomain
    coreUi --> coreDomain
```

### Key Architectural Decisions

#### State Management

A screen is driven by a `UIModel`: a `StateFlow` of state and a function that takes commands.

```kotlin
interface UIModel<out UIState, in UICommand> {
    val scope: CoroutineScope
    val uiState: StateFlow<UIState>
    fun sendCommand(command: UICommand)
}
```

New models build their state with plain Kotlin flows. The older ones (calculators, grade scales and the import of scales) use [CashApp's Molecule](https://github.com/cashapp/molecule) through `MoleculeUIModel`. One-off events go through `UIModelWithEvents`.

The `UIModel` is free of Android types, so it is tested without a platform. A `ViewModel` only ties its scope to the screen's lifecycle and delegates:

```kotlin
internal class CalculatorViewModel(
    calculatorUIModel: CalculatorUIModel,
) : ViewModel(calculatorUIModel.scope),
    UIModel<GradeScaleCalculatorUIState, CalculatorUIEvent> by calculatorUIModel
```


#### Adaptive Layout, Navigation 3 & Persistent Scaffolds

Top-level navigation and adaptive chrome live in `:composeApp`, decoupled from feature implementations through `:feature:*:api` contracts:

- **`AppNavigationSuite`**: Places the top-level navigation around the content. `NavigationLayout`, a pure function of the window size, picks a bottom bar (`CompactNavigationBar`, phones upright) or the app's own rail (`AppNavigationRail`): 80 dp with labels, 80 dp with icons in lower windows, 60 dp on a phone on its side. "Rubrics & Classes" has three parts (Evaluations, Rubrics, Classes): on a phone they are in a second bar above the main one (`PartsBar`), beside it inside the rail under their tab (`RailPartsGroup`), and on a phone on its side in a second rail (`PartsSideRail`). The rails have a fixed width, so the content learns through `LocalContentWidth` how much space is left and chooses its phone or desktop layout by that. Windows lower than 480 dp (phones on their side) always get the phone layout. The navigation is on every screen, also in the wizard, the editor and grading; only dialogs, sheets and the open keyboard cover it. While a rubric or a class is edited (`isEditing(route)`) the three parts take the accent colour of the title. A tap on the lit part leads back to its list, except in the wizard and the editor, which only their own arrow or × closes.
- **`MainNavHost` (JetBrains Navigation 3)**: Uses `NavDisplay`, `entryProvider`, explicit polymorphic serialization of every `NavKey` (`Destinations`, `RubricPart` and the routes) in `SavedStateConfiguration` (required on non-JVM targets like iOS and WasmJS), and lazy Koin-injected `*ScreenEntry` interfaces from `:feature:*:api`.
- **`PersistentScaffold` & `ScaffoldState`**: Each destination wraps its content in `PersistentScaffold`, combining Navigation 3's `LocalNavAnimatedContentScope` with `SharedTransitionScope` (via `AppState`) for shared element transitions.

```kotlin
// :composeApp NavSavedStateConfiguration.kt (shortened)
internal val navSavedStateConfiguration = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(Destinations::class)
            subclass(RubricPart::class)
            subclass(EditRubricRoute::class)
            // ... every other route
        }
    }
}

// :composeApp MainNavHost.kt (shortened)
val state = appNavController.state
val entryProvider = remember(appNavController) { navEntryProvider(appNavController) }

// One list of screens per part, always composed: a hidden part keeps its ViewModels and saved state
val gradeScaleListEntries = rememberStackEntries(Destinations.GradeScaleList, litTabWithScreen, entryProvider)
val partEntries = RubricPart.entries.associateWith { rememberStackEntries(it, state.stackOf(it), entryProvider) }

NavDisplay(
    entries = if (state.tab == Destinations.RubricsAndClasses) {
        gradeScaleListEntries + partEntries.getValue(state.part)
    } else {
        gradeScaleListEntries
    },
    onBack = appNavController::back,
)

// :composeApp NavEntryProvider.kt (shortened)
internal fun navEntryProvider(appNavController: AppNavController): (NavKey) -> NavEntry<NavKey> = entryProvider {
    entry<Destinations> { destination -> DestinationNavEntry(destination) }
    entry<RubricPart> { part -> RubricPartNavEntry(part, appNavController) }
    entry<EditRubricRoute> { route -> EditRubricNavEntry(route, appNavController) }
    // ... every other route
}
```

**Key Features:**
- **Shared Element Transitions**: Smooth animations between screens using `SharedTransitionScope` (`AppState`)
- **State Persistence**: One saveable `AppNavState` with a back stack for each part of "Rubrics & Classes", and an entry-scoped `ViewModelStore` for every screen
- **Adaptive Components**: Automatically switches between bottom bars and navigation rails based on window size class
- **One Owner per Screen**: `partOf(route)` says which part a screen belongs to. An evaluation opened from a class or from the rubric editor opens in Evaluations, the class or rubric stays open in its own part, and Back always goes one level up inside the part
- **Strict Feature Isolation**: `:composeApp` depends only on `:feature:*:api` `*ScreenEntry` contracts inside `MainNavHost`

#### Immutability with PersistentList

The project embraces functional programming principles by using **immutable data structures** throughout:

```kotlin
@Serializable
data class GradeScale(
    val id: String,
    val gradeScaleName: String,
    val totalPoints: Double,
    @Serializable(with = PersistentListSerializer::class)
    val grades: PersistentList<Grade>,
) {
    @Transient
    val sortedGrades = grades.sortedByDescending { it.percentage }.toImmutableList()
}
```

**Why PersistentList?**
- **Thread Safety**: Immutable collections are inherently thread-safe
- **Performance**: Structural sharing reduces memory overhead when creating modified copies
- **Predictability**: Data cannot be accidentally mutated, reducing bugs
- **Compose Integration**: Works seamlessly with Compose's recomposition system
- **Custom Serialization**: Handles WasmJS compatibility issues with a custom serializer

#### Reactive Everything with Kotlin Flows

The architecture is fully reactive using Kotlin Coroutines Flow:

```kotlin
internal interface GradeScaleRepository {
    fun getGradeScaleById(id: String): Flow<GradeScale?>
    val gradeScales: SharedFlow<ImmutableList<GradeScale>>
}
```

**Reactive Benefits:**
- **Real-time Updates**: UI automatically updates when data changes
- **Efficient Resource Usage**: shared streams are only activated when collected
- **Backpressure Handling**: Flow operators handle data stream pressure automatically
- **Cancellation Support**: Proper lifecycle management with structured concurrency

#### ⚡ Functional Error Handling with Arrow

The project uses [Arrow](https://arrow-kt.io/) for functional error handling, avoiding exceptions in favor of explicit error types:

```kotlin
// Using Option where there may be no result (:core:usecases:impl)
internal class InsertGradeScaleUseCaseImpl(private val gradeScaleRepository: GradeScaleRepository) : InsertGradeScaleUseCase {
    override suspend operator fun invoke(gradeScaleName: String, defaultGradeName: String): Option<String> = option {
        val newScale = /* a scale with one grade and random ids */
        gradeScaleRepository.upsertGradeScale(newScale).bind()
    }
}

// Using Either for operations that can fail (:core:usecases:impl)
internal interface RemoteSyncRepository {
    suspend fun countriesAndGrades(): Either<RemoteError, List<CountryGradingScales>>
}

// Clean error handling in UIModel / feature
when (val result = getRemoteGradeScales()) {
    is Either.Right -> updateUI(result.value)
    is Either.Left -> showError(result.value)
}
```

**Why Arrow?**
- **Type-Safe Errors**: Compile-time guarantee of error handling
- **Composable**: Chain operations without nested try-catch blocks
- **Explicit**: Makes error cases visible in function signatures
- **Functional**: Leverages monadic composition for clean code

#### Gradle Convention Plugins

The build system uses focused role-based convention plugins in `build-logic/src/main/kotlin/`:

- **`kmp-library-pure`**: Pure Kotlin KMP modules (`:core:domain`, `:core:sync`, `:core:usecases:api`) with no Compose or Koin dependencies
- **`kmp-library-di`**: `kmp-library-pure` + Koin Core & Koin Compiler Plugin (`:core:usecases:impl`)
- **`kmp-compose-runtime`**: `kmp-library-di` + Compose Runtime, Molecule, and Lifecycle ViewModel (`:core:presentation`)
- **`kmp-compose-feature-api`**: `kmp-library-pure` + Kotlinx Serialization, Compose UI, and Navigation 3 (`:feature:*:api`)
- **`kmp-compose-feature-impl`**: `kmp-compose-runtime` + Material 3, Compose Resources, and Koin Compose ViewModel (`:feature:*:impl`, `:core:ui`)
- **`multiplatform-plugin`**: the `:data:*` modules except `wasmjs-storage`

```kotlin
// feature/calculator/impl/build.gradle.kts
plugins {
    id("kmp-compose-feature-impl")
}

kotlin {
    androidLibrary {
        namespace = libs.versions.packagename + ".feature.calculator.impl"
    }

    sourceSets {
        commonMain.dependencies {
            implementation(projects.feature.calculator.api)
            implementation(projects.core.domain)
            implementation(projects.core.usecases.api)
            implementation(projects.core.presentation)
            implementation(projects.core.ui)
        }
    }
}
```

#### Dependency Injection with Koin

The project uses **Koin 4.2.2 with the Koin Compiler Plugin** (compile-time graph verification) and per-module Koin Compiler Plugin DSL:

```kotlin
// :feature:calculator:impl
val calculatorFeatureModule = module {
    factory<CalculatorUIModel>()
    viewModel<CalculatorViewModel>()
    single<CalculatorScreenEntry> {
        CalculatorScreenEntry { modifier, onOpenSettings ->
            GradeScaleCalculatorScreen(onOpenSettings = onOpenSettings, modifier = modifier)
        }
    }
}

// :composeApp composition root (MainModule.kt)
val mainModule = module {
    includes(
        getApplicationModule(),
        authModule,
        dbModule,
        networkModule,
        presentationModule,
        coreUiModule,
        usecasesModule,
        calculatorFeatureModule,
        importerFeatureModule,
        weightedCalculatorFeatureModule,
        gradeScalesFeatureModule,
        rubricFeatureModule,
        classesFeatureModule,
        accountFeatureModule,
        sharingFeatureModule,
        exportFeatureModule,
        settingsFeatureModule,
        syncModule,
        preferencesModule,
        diagnosticsModule,
    )
}
```

### Module Structure

```
GradingScale2/
├── androidApp/                 # Thin Android application entry point
├── composeApp/                 # Composition root (App shell, Nav3 host, Koin assembly, platform entrypoints)
│
├── core/                       # Technical & Domain Core
│   ├── domain/                 # Pure Kotlin domain models & outbound ports (DAOs, APIs, platform ports)
│   ├── sync/                   # Pure Kotlin sync engine (account sync)
│   ├── usecases/
│   │   ├── api/                # Pure Kotlin use case & export service interfaces
│   │   └── impl/               # Internal use case, export service, and repository implementations + Koin module
│   ├── presentation/           # Molecule UIModel / StateProducer infrastructure
│   └── ui/                     # Shared Compose theme, components, Snackbar use case, and Compose resources
│
├── feature/                    # Feature Modules (API / Impl separation)
│   ├── gradescales/            # :api (*ScreenEntry) & :impl (List, CRUD & Export dialogs, VMs, UIModels)
│   ├── calculator/             # :api & :impl (Grade Scale Calculator)
│   ├── weightedcalculator/     # :api & :impl (Weighted Grade Calculator & dialog)
│   ├── importer/               # :api & :impl (Import of grade scales, example rubrics and shared items)
│   ├── rubric/                 # :api & :impl (Rubrics, evaluations and grading)
│   ├── classes/                # :api & :impl (Classes and students)
│   ├── export/                 # :api & :impl (Grades as Excel file or copied table)
│   ├── settings/               # :api & :impl (Settings window)
│   ├── account/                # :api & :impl (Sign-in and account)
│   └── sharing/                # :api & :impl (Public sharing, not switched on yet)
│
└── data/                       # Driven Adapters (Data / Infrastructure Layer)
    ├── network/                # Ktor HTTP client
    ├── authFirebase/           # Firebase authentication
    ├── diagnostics/            # Sentry diagnostics
    └── persistance/
        ├── db/                 # SQLDelight database (web: SQLite on OPFS)
        ├── sharedprefs/        # KStore preferences
        └── wasmjs-storage/     # Web localStorage KStore backend
```

Also: `build-logic/` (convention plugins), `firebase/` (database rules and scripts), `tools/` (preview renderer, fake sync server, tutorial videos), `design-web/` (web copy of the design system), `guide/` (the teacher guide on GitHub Pages) and `iosApp/` (Xcode wrapper). Each module describes itself in its `AGENTS.md`.

## Tech Stack

### Core Technologies
- **[Kotlin Multiplatform](https://kotlinlang.org/docs/multiplatform.html)** (2.4.21) - Share code across platforms
- **[Android Gradle Plugin](https://developer.android.com/build/releases/gradle-plugin)** (9.5.0) - `com.android.kotlin.multiplatform.library` with thin `:androidApp` entry point
- **[Compose Multiplatform](https://www.jetbrains.com/compose-multiplatform/)** (1.12.2) - Modern declarative UI framework
- **[Material 3 Adaptive](https://m3.material.io/)** (1.3.0) - Adaptive design system & Navigation Suite
- **[Haze](https://github.com/chrisbanes/haze)** (1.7.3) - Progressive blur / glassmorphism effects

### State Management & UI
- **[CashApp Molecule](https://github.com/cashapp/molecule)** (2.2.0) - Compose-based reactive state management
- **[JetBrains Navigation 3](https://kotlinlang.org/docs/multiplatform/compose-navigation-3.html)** (1.2.0) & **Lifecycle ViewModel Navigation 3** (2.11.0) - Type-safe multiplatform navigation

### Networking & Data
- **[Ktor](https://ktor.io/)** (3.6.1) - Multiplatform HTTP client
- **[SQLDelight](https://github.com/cashapp/sqldelight)** (2.4.1) - Type-safe SQL database (all platforms; SQLite on OPFS on the web)
- **[Kotlinx Serialization](https://github.com/Kotlin/kotlinx.serialization)** (1.12.0) - JSON & polymorphic `NavKey` serialization
- **[KStore](https://github.com/xxfast/KStore)** (1.1.0) - Multiplatform file and web `localStorage` persistence

### Dependency Injection
- **[Koin](https://insert-koin.io/)** (4.2.2) & **Koin Compiler Plugin** (1.2.3) - Compile-time verified multiplatform DI

### Platform Integration & Observability
- **[Firebase](https://firebase.google.com/)** - Authentication & Realtime Database
  - Android/iOS: GitLive Firebase SDK (2.7.0)
  - Desktop: Firebase Auth REST API, no SDK
  - Web: Firebase JS interop
- **[Sentry KMP](https://docs.sentry.io/platforms/kotlin/guides/kotlin-multiplatform/)** (0.29.0) - Multiplatform crash reporting and diagnostics
- **[Conveyor](https://conveyor.hydraulic.dev/)** (2.0) - Desktop app distribution

### Code Quality
- **[Ktlint](https://pinterest.github.io/ktlint/)** - Kotlin code style enforcement
- **[Kotlinx Kover](https://github.com/Kotlin/kotlinx-kover)** (0.9.11) - Multiplatform line and branch code coverage measurement
- **[PITest (PIT)](https://pitest.org/)** (1.30.1) - Mutation testing to verify test suite quality and eliminate surviving mutants
- **[Arrow](https://arrow-kt.io/)** (2.3.0) - Functional programming and error handling (`Option`, `Either`, `Raise`)
- **[Kotlin Coroutines](https://github.com/Kotlin/kotlinx.coroutines)** (1.11.0) - Asynchronous programming
- **[Kotlinx Collections Immutable](https://github.com/Kotlin/kotlinx.collections.immutable)** (0.5.2) - Persistent & immutable collections

## 📱 Platform Support

| Platform | Status | Min Version | Notes |
|----------|--------|-------------|-------|
| Android  | On Google Play | API 29 (10) | `compileSdk` 37, `targetSdk` 36 |
| iOS      | Not published | iOS 15.3 | Native SwiftUI integration (`iosArm64`, `iosSimulatorArm64`) |
| Desktop  | Download page (1.0) | JVM 17 | Windows, macOS, Linux (packaged via Conveyor) |
| Web      | Online | Modern browsers | WasmJS target; needs HTTPS or `localhost`, one tab at a time |

## 🚀 Getting Started

### Prerequisites
- JDK 17 or higher
- Android Studio (for Android development)
- Xcode 15+ (for iOS development)
- Node.js (for web development)

### Clone the Repository
```bash
git clone https://github.com/felix-leyva/gradingscale2.git
cd gradingscale2
```

### Build & Run
Every build is a development build. What makes something to hand out (release, installer, web distribution) needs `-Pgradingscale.env=production` on the command line and is refused without it: see [Environments](#environments).

#### 🤖 Android
```bash
# Build debug APK
./gradlew :androidApp:assembleDebug

# Install on connected device
./gradlew :androidApp:installDebug
```

#### iOS
```bash
# Build iOS framework
./build-ios.sh

# Open in Xcode
open iosApp/iosApp.xcodeproj
```

#### Desktop
```bash
# Run desktop application
./gradlew :composeApp:run

# Create distribution
./gradlew :composeApp:packageDistributionForCurrentOS -Pgradingscale.env=production
```

#### Web
The web application (WasmJS) is live and available at **[https://gradingscale2.web.app](https://gradingscale2.web.app)**.

```bash
# Run development server
./gradlew :composeApp:wasmJsBrowserRun

# Build production distribution
# (needs GRADINGSCALE_SHARED_URL and the web config, see docker/DEPLOYMENT.md)
./gradlew :composeApp:wasmJsBrowserDistribution -Pgradingscale.env=production -Pgradingscale.accountFeatures=true

# Deploy to Firebase Hosting
firebase deploy --only hosting
```

Alternatively, the WebWasm version can be deployed using a Docker container. Inside `docker` are included the templates to build an nginx container and configure it to run the deployed wasmjs app (`build-wasmjs.main.kts`).

### Testing
```bash
# Run all JVM and Android host unit tests across all modules
./gradlew jvmTest
./gradlew testAndroidHostTest

# Run tests on specific modules
./gradlew :core:usecases:impl:jvmTest
./gradlew :feature:gradescales:impl:jvmTest
./gradlew :data:network:jvmTest
./gradlew :data:persistance:db:jvmTest

# Check code style
./gradlew ktlintCheck

# Auto-format code
./gradlew ktlintFormat

# Generate aggregated multiplatform code coverage report (Kover)
./gradlew koverHtmlReport

# Run PITest mutation testing on use cases, repositories, and data adapters
./gradlew :core:usecases:impl:pitestJvm :data:network:pitestJvm :data:persistance:db:pitestJvm

# Run PITest targeting a specific class or package
./gradlew :core:usecases:impl:pitestJvm -Ppitest.targetClasses="de.felixlf.gradingscale2.entities.usecases.*"
```

### Environments
| | Development (default) | Production |
|---|---|---|
| Chosen by | nothing | `-Pgradingscale.env=production`, on the command line only |
| Database | only one whose name ends in `-test` or `-dev`, or an emulator | every other one |
| App | "Grading Scale Dev", beside the released app and with its own data; the word "Development" on every screen | the released app |
| Values from | environment variables, then the folder `~/.config/gradingscale2/development/` | environment variables, then `local.properties`; `androidApp/google-services.json` |

A build with an address of the other environment fails. The development folder is optional and stays outside the repository (`GRADINGSCALE_CONFIG_DIR` names another folder instead of `~/.config/gradingscale2`):

- `environment.properties`:

  ```properties
  # The development database
  GRADINGSCALE_BASE_URL=https://<name>-test.<region>.firebasedatabase.app
  GRADINGSCALE_SHARED_URL=https://<name>-test.<region>.firebasedatabase.app
  # Google sign-in on desktop and Android: the web app on this computer (emulator: adb reverse tcp:8099 tcp:8099)
  GRADINGSCALE_WEB_APP_URL=http://localhost:8099
  # The sign-ins that a development app may make, change or delete: addresses or uids, separated by commas
  GRADINGSCALE_TEST_ACCOUNTS=first@example.com,second@example.com
  ```

- `google-services.json` (Android and desktop), `firebase-config.js` (web, without a `databaseURL`; with `googleClientId` for the Google sign-in of the web and the desktop app; that OAuth web client, which Android takes from `google-services.json`, needs the redirect address `http://localhost:8099/google-return.html`) and `GoogleService-Info.plist` (iOS).

**Both environments share the sign-ins of the Firebase project.** So a development app refuses to create an account with a password, send a password reset, delete an account, or add or remove a way to sign in, unless the account is in `GRADINGSCALE_TEST_ACCOUNTS`; without the list it refuses all of them, also with an emulator. Not refused are signing in and sending the confirmation mail to the signed-in account. The first Google sign-in with a new address creates a sign-in. Signing in also changes an existing one: like in the released app it removes name and picture from the sign-in, and signing in with Google may drop a password that was never confirmed. So sign in with test accounts only. The list is compiled into the app: do not pass a development build on.

Scripts, security rules and what production needs beforehand: [firebase/review/README.md](firebase/review/README.md#development-or-production---env).

### Clean & Rebuild
```bash
# Use the helper script
./clean-and-rebuild.sh

# Or manually
./gradlew clean
./gradlew build -Pgradingscale.env=production
```

## Testing Strategy

The project employs a robust multi-tiered testing and quality assurance pipeline:

### 1. Multiplatform Unit Tests
Comprehensive test suites live in `commonTest` across modules, targeting:
- **Use Cases**: Validation of grading boundaries, point thresholds, and error handling with Arrow `Option`/`Either`.
- **UIModels**: State emission testing with CashApp Turbine and test dispatchers.
- **Repositories & DAOs**: In-memory and fake DAO validation for persistence and network synchronization.
- **App and UI**: `composeApp`'s `jvmTest` drives the real app UI.

### 2. Code Coverage with Kotlinx Kover
We track line, branch, and instruction coverage across all shared Kotlin Multiplatform code using **Kotlinx Kover**:
- **Multi-project Aggregation**: Aggregates coverage metrics across `:core:*`, `:feature:*`, `:data:*`, and `:composeApp`.
- **Filtered Metrics**: Excludes generated serialization code, build configs, and Compose/SQLDelight resources so numbers reflect handwritten business and UI logic.
- **Report Location**: Running `./gradlew koverHtmlReport` produces an interactive HTML report at `build/reports/kover/html/index.html`.

### 3. Mutation Testing with PITest (PIT)
Traditional code coverage verifies which lines were executed, but does not guarantee whether tests detect bugs. We use **PITest** to mutation-test use cases, repositories, export formatters, and data adapters in `:core:usecases:impl`, `:data:network`, and `:data:persistance:db`:
- **Fault Injection**: Automatically injects synthetic faults ("mutants") into compiled JVM bytecode—such as inverting conditionals (`>=` → `<`), mutating math operators (`+` → `-`), modifying boundary constants, and mutating return values.
- **Killed vs. Survived**: Mutants caught by failing tests are **Killed** (pass), while undetected mutants are **Survived** (fail), exposing weak assertions or missing edge cases.
- **Targeted Execution**:
  ```bash
  ./gradlew :core:usecases:impl:pitestJvm
  ./gradlew :data:network:pitestJvm
  ./gradlew :data:persistance:db:pitestJvm
  ```
- **Report Location**: HTML mutation test reports are generated under `<module>/build/reports/pitest/index.html` (for example, `core/usecases/impl/build/reports/pitest/index.html`).

## Download & Web App

- **Guide for teachers**: [English](https://felix-leyva.github.io/gradingscale2/guide/) · [Deutsch](https://felix-leyva.github.io/gradingscale2/guide/de.html) · [Español](https://felix-leyva.github.io/gradingscale2/guide/es.html)
- **Android**: [Grading Scale on Google Play](https://play.google.com/store/apps/details?id=de.felixlf.gradingscale)
- **Web App**: Available online at [https://gradingscale2.web.app](https://gradingscale2.web.app)
- **Desktop Application**: the [Download Section](https://felix-leyva.github.io/gradingscale2/download) still offers version 1.0, without rubrics, classes or accounts

## Contributing

Contributions are welcome! Please feel free to submit a Pull Request.

## License

This project is licensed under the GNU General Public License v3.0 - see the [LICENSE](LICENSE) file for details.
