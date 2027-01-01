# Architecture

## Module structure

```text
titan/
├── build-logic/            # Included build - the `titan.android.*` convention plugins
├── app/                    # Composition root - wires DI graph, declares Application/Activity
├── benchmark/              # On-device Macrobenchmarks and the Baseline Profile generator
├── core/
│   ├── domain/             # Business logic - pure Kotlin JVM, zero Android deps
│   ├── data/               # Data access - Room, repositories, Hilt bindings
│   ├── ui/                 # Shared Compose components, design system, theming
│   └── testing/            # Test support shared by every Compose module's unit tests (#40)
└── feature/                # One sub-module per vertical slice
    ├── onboarding/         # The first-run flow (not a tab; where a fresh install opens)
    ├── home/               # The dashboard (Home tab)
    ├── session/            # New session -> active session -> summary (not a tab)
    ├── history/            # Session browsing: history, templates, calendar (Sessions tab)
    ├── progression/        # Analytics and gamification (Stats tab)
    ├── titan/              # The companion: its activity, vitals and supplies (Titan tab)
    └── settings/           # Settings, backup and the import from another app (reached from the top app bar, not a tab)
```

- `:core:testing` ships nothing. It holds the preview tester that runs the Accessibility Test Framework
  over every `@Preview`, and the `assertAccessible()` a screen test calls (see
  [ACCESSIBILITY.md](ACCESSIBILITY.md)). `titan.android.compose` adds it as `testImplementation`, and it
  depends on no module of this project.
- The in-memory fakes of the domain interfaces are `:core:domain`'s test fixtures
  (`core/domain/src/testFixtures`). Use them with
  `testImplementation(testFixtures(project(":core:domain")))`.
- `:benchmark` is a `com.android.test` module: it instruments `:app`'s `benchmark` build type from a
  second process. See [benchmark/README.md](../benchmark/README.md).

## Build logic

Shared Gradle configuration lives in `build-logic/`, an included build. Its plugins read
`gradle/libs.versions.toml` through the same catalog the modules use.

| Plugin id | Applies |
| --- | --- |
| `titan.jvm.toolchain` | The JDK Kotlin and javac compile with: `jdk` from `jdkVendor` in the version catalog, which build-logic's own build script reads too |
| `titan.android.library` | `com.android.library`, the SDK levels, the JVM toolchain, the shared `lint {}` block, and the JVM unit-test dependencies |
| `titan.android.compose` | The Compose compiler plugin, `buildFeatures { compose = true }`, and the BOM-managed UI dependencies |
| `titan.android.hilt` | Hilt and the KSP processor that generates its components |
| `titan.android.feature` | The three above, plus `:core:domain`, `:core:ui` and the ViewModel-to-Compose bridge — everything a vertical slice needs |
| `titan.android.benchmark` | `:benchmark` only. `com.android.test`, the Macrobenchmark runner, the API 29 floor those metrics need, and the `benchmark` build type |
| `titan.architecture` | Root project only. Registers `checkArchitecture`, which asserts the module dependency graph against this document |

`titan.android.compose` and `titan.android.hilt` apply `titan.android.library`
themselves, so the order a module lists them in does not matter.

A feature module's build file should be the plugin and a `namespace`, nothing more:

```kotlin
plugins {
    id("titan.android.feature")
}

android {
    namespace = "com.titan.feature.home"
}
```

`:app` and `:core:domain` do not use the `titan.android.library` family. `:app` keeps its own copy of the SDK levels,
so **a bump has to be made in both places**: there and in `build-logic/.../AndroidSdk.kt`.

## Layers and responsibilities

### Domain (`:core:domain`)

The inner-most layer. Contains entities, use cases, and repository interfaces.
Must compile as a plain Kotlin JVM library - no `android {}` block, no Android imports.
All business rules live here so they can be tested without an Android runtime.

### Data (`:core:data`)

Implements the repository interfaces declared in `:core:domain`.
Owns all I/O: Room DAOs, remote API clients, data mappers.
Depends on `:core:domain` for the contracts it fulfils.
The schema, its migration strategy, and the storage assumptions analytics and import/export rely on are documented in [PERSISTENCE.md](PERSISTENCE.md).

### Presentation (`:core:ui` and `:feature:*`)

Compose screens, ViewModels, and shared UI components. ViewModels call domain use cases, never data
sources. `:core:ui` holds only reusable widgets and the design system, with no business logic:

- `component/`: the widgets more than one feature needs. Each is stateless and hoisted, may take
  `:core:domain` types, and calls no repository or use case. CONTRIBUTING.md § Using the design system
  lists them.
- `state/`: what a ViewModel needs to survive a process death, such as `savedScreenState`. See
  [PERSISTENCE.md](PERSISTENCE.md#saved-instance-state-and-where-it-stops).
- `theme/`: a Material 3 `ColorScheme` per mode, a `Typography`, `TitanSpacing` and `TitanShapes`.
  Material's tokens are reached through `MaterialTheme`, the app's own through `TitanTheme`. **A screen
  needs no raw `dp` for standard rhythm and no `Color(...)`.**
- `format/`: formatters and parsers for every quantity.

`:app` collects `UserPreferencesRepository` once at the root (`MainViewModel`) and passes the colour
scheme and the unit system to `TitanTheme`, so no screen subscribes to either. Formatters read the unit
system from `LocalUnitSystem`.

### App (`:app`)

Composition root only. Declares `Application`, the single `Activity`, and the top-level navigation graph. Connects all layers through Hilt modules. Contains no business logic.

## Allowed dependency directions

```mermaid
graph TD
    benchmark[:benchmark]
    app[:app]
    data[:core:data]
    domain[:core:domain]
    ui[:core:ui]
    feature[":feature:*"]

    benchmark -.->|targetProjectPath| app
    app --> domain
    app --> data
    app --> ui
    app --> feature
    data --> domain
    ui --> domain
    feature --> domain
    feature --> ui
```

| Edge | Why it is allowed |
| --- | --- |
| `:app` → everything | Composition root; it is the only place the layers are wired together |
| `:core:data` → `:core:domain` | Implements the repository interfaces the domain declares |
| `:core:ui` → `:core:domain` | Shared components take domain types directly. They may render a domain model, never call a use case or a repository |
| `:feature:*` → `:core:domain` | ViewModels call use cases directly |
| `:feature:*` → `:core:ui` | The design system and shared widgets |
| `:benchmark` → `:app` | AGP derives it from `targetProjectPath = ":app"`: the two APKs are installed together, and nothing is linked |

## Prohibited dependencies

| From | May NOT depend on | Reason |
| ------ | ------------------- | -------- |
| `:core:domain` | `:core:data`, `:core:ui`, `:app`, `:feature:*` | Domain must be the stable, dependency-free centre |
| `:core:ui` | `:core:data` | Presentation must not bypass the domain layer |
| `:core:data` | `:core:ui`, `:app`, `:feature:*` | Data layer is unaware of how results are displayed |
| `:feature:*` | other `:feature:*` | Features are independent vertical slices; cross-feature navigation goes through `:app` |
| `:benchmark` | everything except `:app` | It measures the shipping build from outside. Its handles on the app are the resource ids in `TitanTestTags`, restated as strings |

Any dependency that violates these rules must be refactored: extract the shared concern into
`:core:domain` (if it is a contract) or `:core:ui` (if it is a visual primitive).

### The rules are enforced, not just documented

`./gradlew checkArchitecture` asserts every module's declared project dependencies against the two tables
above. It is part of every module's `check`, and CI runs it by name.

The rules live in `build-logic/.../ArchitectureRules.kt`, covered by `ArchitectureRulesTest`, which
`./gradlew checkBuildLogic` runs.

**A module with no rule fails the check.** Add a new one to the table above and to `ArchitectureRules`.

## Navigation

### Features do not know about each other

Each feature exposes a `NavGraphBuilder` extension and hoists every outbound navigation action as a
lambda. `:app` owns the `NavHost`, calls each extension and supplies the lambdas. It is the only place
that navigates across a module boundary.

```kotlin
// :feature:home — declares what it needs to leave with, not where it goes
fun NavGraphBuilder.homeGraph(
    onStartEmptySession: () -> Unit,
    onResumeSession: (sessionId: Long) -> Unit,
) {
    composable<HomeDestination> {
        HomeRoute(
            onStartEmptySession = onStartEmptySession,
            onResumeSession = onResumeSession,
        )
    }
}
```

```kotlin
// :app — the only module that knows both sides of the edge
NavHost(navController = navController, startDestination = HomeDestination) {
    homeGraph(
        onStartEmptySession = { navController.navigate(NewSessionDestination(pickExercises = true)) },
        onResumeSession = { id -> navController.navigate(ActiveSessionDestination(id)) },
    )
    sessionGraph(
        onSessionFinished = { id -> navController.navigate(SummaryDestination(id)) },
    )
}
```

- **Destination types live in the module that owns the screen**, and `:app` imports them.
- **Name a lambda for the event** (`onSessionFinished`), not for the destination (`goToSummary`).

### Routes are type-safe

Destinations are `@Serializable` objects or data classes, navigated with `composable<XDestination>` and
read back with `toRoute<XDestination>()`. There are no string route templates and no `navArgument`s.

```kotlin
@Serializable
data object HomeDestination

@Serializable
data class ActiveSessionDestination(val sessionId: Long)

composable<ActiveSessionDestination> { entry ->
    val destination: ActiveSessionDestination = entry.toRoute()
    ActiveSessionRoute(sessionId = destination.sessionId)
}
```

**`XDestination` and `XRoute` must not share a name.** `XDestination` is the navigation argument type;
`XRoute` is the stateful composable (CONTRIBUTING.md § Screens). If both are called `XRoute`, a
`data class` compiles clean and renders an empty screen, because the call resolves to its constructor.

`titan.android.feature` applies the `kotlin-serialization` plugin.

### The shell: a tab scaffold, and modes outside it

`:app` composes one `Scaffold` whose chrome is driven entirely by where the user is.

```text
TabsGraphDestination            bottom bar + top bar
├── HomeGraphDestination        -> HomeDestination
├── HistoryGraphDestination     -> SessionsDestination, TemplateEditorDestination
├── LibraryGraphDestination     -> ExerciseLibraryDestination
├── ProgressionGraphDestination -> StatsDestination
└── TitanGraphDestination       -> TitanTabDestination

SessionGraphDestination         full screen, no bars
└── NewSession -> ActiveSession -> SessionSummary

OnboardingDestination           full screen, no bars
ExercisePickerDestination       full screen, no bars
ExerciseDetailDestination       full screen, no bars
SettingsDestination             full screen, no bars
```

- **Each tab is a nested graph.** The bottom bar selects a tab by looking for its route in the current
  destination's `hierarchy`, which a flat destination breaks as soon as the tab is two screens deep.
  Settings has no tab, so it is flat.
- **Per-tab back stacks** come from `TitanAppState.navigateToTopLevelDestination`: `popUpTo` with
  `saveState`, `restoreState` and `launchSingleTop`. Pressing the active tab returns it to its root.
- **The session flow and onboarding are modes**: outside the tab scaffold, with no bars.
- **Where the app opens is decided once per launch.** `MainViewModel` latches
  `UserPreferences.onboardingCompleted` as `MainUiState.Ready.startsOnOnboarding`. Never read it live:
  a change of `startDestination` rebuilds the graph and empties the back stack.
- **The five onboarding steps are state in one destination.** The system back gesture walks them inside
  the screen. The completion flag is written last, and finishing pops onboarding off the back stack.
- **The Titan tab's link**, `titan://progression/titans`, is opened by `TitanAppState.openDeepLink` like
  a tap on the tab. Registered as a deep link, it would break the tab bar's save and restore.
- **The exercise catalogue is one screen with two destinations**: `ExerciseLibraryDestination`, the tab,
  and `ExercisePickerDestination`, over a workout. One route in two graphs is ambiguous to the
  `NavController`. The screen tells them apart by whether it was given an `onBack`.
- **The exercise detail is one destination outside the tabs**, opened from both, with an `addToSession`
  argument.
- **The import crosses two features through `:app`.** `ImportDestination` is in `:feature:settings`.
  Onboarding reports `onFinishedIntoImport`, and the import's notifications use
  `titan://settings/import`. The import itself runs in a worker: see
  [PERSISTENCE.md](PERSISTENCE.md#importing-from-another-app).

**A result that crosses modules is `:app`'s to carry; a result within a module may ride the back
stack.** The picker's selection is held in `rememberSaveable` state in `:app` and passed on as a
parameter (`ExercisePicker` in `SessionNavigation.kt`, `TemplateEditor` in `HistoryNavigation.kt`). The
detail's "Add to session" writes a key onto the previous entry's `SavedStateHandle`; the key is declared
in `HistoryNavigation.kt`.

### Motion follows the same split

The `NavHost` sets all four transitions once, from `NavMotion.motionBetween`:

| Move | Motion |
| --- | --- |
| Tab to tab | fast fade |
| Within a tab, between steps of the session flow, or out to Settings | horizontal slide with parallax |
| Into or out of the session flow | vertical slide |
| A destination replacing itself, by re-tapping the active tab | vertical slide, no fade or parallax |

The classification comes from `ShellChrome`, which also decides the selected tab and the bars, so a
destination added to a tab's graph animates correctly without opting in.

**Portrait only.** `MainActivity` declares `screenOrientation="portrait"`. At `targetSdk` 36, Android 16
ignores that on displays 600dp and wider.

## Dependency injection (Hilt)

### Module location

Each Hilt module lives in a `di/` package inside the Gradle module that owns the dependency it provides. `core/data/.../di/` has one file per kind of binding; add to the one that fits rather than creating another:

| File | Holds |
| --- | --- |
| `DatabaseModule` | the Room database and its DAOs |
| `RepositoryModule` | a `@Binds` per repository |
| `SessionUseCaseModule` | the session and template use cases |
| `UseCaseModule` | every other use case |
| `PlatformModule` | DataStore files, notifications, Health Connect, dispatchers and the clock |
| `WorkerModule` | the schedulers and runners over WorkManager |

### Scoping rules

| Scope | Component | Use for |
| --- | --- | --- |
| `@Singleton` | `SingletonComponent` | App-lifetime dependencies: database, DAOs, DataStore, repositories |
| `@ViewModelScoped` | `ViewModelComponent` | Dependencies shared across a single ViewModel's injection graph but recreated per screen |
| *(none)* | any | Cheap, stateless objects (e.g. mappers) - a fresh instance per injection site is fine, don't over-scope |

### `@Provides` vs `@Binds`

Use `@Provides` when the type needs construction logic or you don't own its constructor (e.g. configuring a `Room.databaseBuilder`):

```kotlin
// ✅ construction logic required - @Provides is correct
@Provides
@Singleton
fun provideDatabase(@ApplicationContext context: Context): TitanDatabase =
    Room.databaseBuilder(context, TitanDatabase::class.java, "titan.db")
        .addMigrations(*TitanDatabase.MIGRATIONS)
        .build()
```

Use `@Binds` when you're only mapping an interface to an implementation - it's an abstract method, so Hilt generates the wiring without a method body:

```kotlin
// ✅ pure interface-to-impl mapping - @Binds is correct
@Binds
abstract fun bindWorkoutRepository(impl: WorkoutRepositoryImpl): WorkoutRepository

// ❌ no construction logic here - should be @Binds, not @Provides
@Provides
fun provideWorkoutRepository(impl: WorkoutRepositoryImpl): WorkoutRepository = impl
```

## Decisions

Choices that bind new code, one line each.

- **Dynamic colour**: Material You is not supported, because the single accent is the app's only signal. `ColorSchemeContrastTest` holds both schemes to WCAG AA.
- **`:benchmark` has a convention plugin of its own**: a run that is debuggable, below API 29 or in the app's process gives figures that mean nothing.
- **Wiring**: use cases are provided with `@Provides` from `:core:data`, because `:core:domain` has no Hilt. Pass `SessionLifecycleLock.SHARED` and `BackupLock.SHARED` explicitly; Dagger ignores Kotlin defaults.
- **DataStore**: one Preferences store per concern, each a `@Singleton`, because two live instances over one file throw. Preferences rather than Proto, so an unreadable value costs one key.
- **Per-device state**: the auto-backup schedule, the Health Connect versions and the session whose rewards are unpaid live under `no_backup/`, because they describe this phone.
- **Drafts**: the in-progress workout and the template draft are files, not tables, so an unreadable one can't stop the app from starting.
- **Catalogues**: achievements, quests and collectibles are Kotlin data. Their ids are persisted, and an id this build doesn't know survives a restore.
- **Default templates**: written from Kotlin, not seed SQL, because their names are localised.
- **Migrations**: there is no destructive fallback. A missing migration throws at startup.
- **Sums**: use `TOTAL`, not `SUM`, which throws on an integer overflow that a restored backup can reach.
- **Restore**: one `DELETE` per table inside the import transaction, because `clearAllTables` can't run in one.
- **Claims**: each non-idempotent step of the completion cascade writes a claim row first. Closing a session out and its cascade run in `NonCancellable`, the cascade in one transaction. If a step fails it is rolled back and the steps run on their own. If the process dies, the next launch runs it (`CatchUpRewardsUseCase`).
- **Cancellation**: a use case that wraps its work in `runCatching` rethrows `CancellationException`.
- **Background work**: WorkManager where late is fine (backup, Health Connect), exact alarms where it isn't (rest timer, reminders). Only the history import runs in the foreground, because it is a single transaction.
- **Broadcast receivers**: they hold no logic and hand over to a `*Broadcasts` class.
- **Notifications**: one channel per `NotificationKind`, with the preference and permission checks in `AndroidNotifier`. A background failure is recorded for its screen, not notified. The history import is the exception: `HistoryImportNotifications` has its own channel and permission check, and notifies a failure.
- **Health Connect versions**: every write takes its version from `HealthConnectVersions`, which only climbs, so a clock set back can't make the provider ignore an edit.
- **Progress photos**: re-encoded without metadata, kept in internal storage, and left out of exports.
