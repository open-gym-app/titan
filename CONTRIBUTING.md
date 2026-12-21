# Contributing

## Licence

Titan is licensed under the [GNU General Public License v3.0](LICENSE). By submitting a
pull request, you agree that your contribution is provided under the same licence.

## Branch naming

```text
<type>/<short-description>
```

Use the same types as commit messages. Examples:

```text
feat/user-login
fix/crash-on-startup
ci/add-release-workflow
refactor/session-repository
```

## Commit messages

Follow [Conventional Commits](https://www.conventionalcommits.org/).

```text
<type>(<scope>): <description>
```

| Type | When to use |
| ------ | ------------- |
| `feat` | New feature |
| `fix` | Bug fix |
| `refactor` | Code change that is neither a feature nor a fix |
| `test` | Adding or updating tests |
| `ci` | CI/CD changes |
| `build` | Build system or dependency changes |
| `style` | Formatting, lint fixes (no logic change) |
| `docs` | Documentation only |
| `chore` | Anything else that doesn't affect production code |

`scope` is optional and refers to the affected module (e.g. `fix(data): ...`, `feat(ui): ...`).

The description must be lowercase and must not end with a period.

## Naming conventions

### Classes

| Construct | Pattern | Example |
| --- | --- | --- |
| Entity | `<Noun>` | `Session`, `Exercise`, `WorkoutSet` |
| Repository interface | `<Noun>Repository` | `SessionRepository` |
| Repository implementation | `<Noun>RepositoryImpl` | `SessionRepositoryImpl` |
| DAO | `<Noun>Dao` | `SessionDao` |
| Use case | `<Verb><Noun>UseCase` | `LogSessionUseCase`, `GetExercisesUseCase` |
| ViewModel | `<Screen>ViewModel` | `SessionViewModel`, `ExerciseLibraryViewModel` |

```kotlin
// ✅
class LogSessionUseCase
class SessionRepositoryImpl : SessionRepository

// ❌
class SessionManager       // ambiguous - is this a repository? a use case?
class SessionRepo          // abbreviation, inconsistent with the rest
class CreateSession        // missing UseCase suffix
```

### Screens

Every screen is **two** composables, never one.

```kotlin
// Stateful. Wires the ViewModel and nothing else - no layout lives here.
@Composable
fun ExerciseLibraryRoute(
    onExerciseClick: (exerciseId: Long) -> Unit,
    viewModel: ExerciseLibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ExerciseLibraryScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onExerciseClick = onExerciseClick,
    )
}

// Stateless. Takes a state object and emits events; knows nothing about Hilt,
// ViewModels or navigation.
@Composable
fun ExerciseLibraryScreen(
    state: ExerciseLibraryUiState,
    onEvent: (ExerciseLibraryEvent) -> Unit,
    onExerciseClick: (exerciseId: Long) -> Unit,
) { /* ... */ }
```

The split lets a Compose test drive `XScreen` with a hand-built state, and lets `@Preview`s draw its
empty, loading, error and full states for the screenshot tests.

Only `XRoute` may take a `viewModel` parameter, defaulted to `hiltViewModel()`. `XScreen` must never
reference a ViewModel type.

The `@Serializable` navigation type that reaches this screen is `XDestination`, never
`XRoute`: sharing the name [renders an empty screen](docs/ARCHITECTURE.md#routes-are-type-safe).

### Using the design system

A screen should contain **no `Color(...)`, no `TextStyle(...)` and no `dp` literal for
standard rhythm.** All three come from `:core:ui`'s theme package.

```kotlin
Text(
    text = "THIS WEEK",                                     // eyebrows are uppercased by the caller
    style = TitanTheme.typography.eyebrow,                // ours: eyebrow, numeric*
    color = MaterialTheme.colorScheme.onSurfaceVariant,     // Material: colour, shape, the type roles
    modifier = Modifier.padding(TitanTheme.spacing.md),
)
```

- **Material's own tokens stay on `MaterialTheme`**: `colorScheme`, `shapes` and the Material type
  roles.
- **`TitanTheme.x` is only for what Material has no slot for**: the spacing scale, the `eyebrow`
  and `numeric`/`numericLarge`/`numericSmall` roles, and the `plateColors`, `celebration`,
  `quest`, `medal` and `sprite` palettes.
- **Every number the user reads is a numeric role**: mono with tabular figures, so a running timer
  does not shift the layout.
- **The accent (`colorScheme.primary`) marks the thing that matters right now**: a PR, the active
  set, the running timer, the primary action. Never ordinary chrome.
- **Reach for a component before a style.** `core/ui/.../component/` holds them all, stateless and
  hoisted. **A feature must not reimplement one**: if one is close but not right, widen it.

| For | Components |
| --- | --- |
| Surfaces and text | `Eyebrow` (uppercases for you), `SectionHeading`, `TitanCard`, `HairlineDivider`, `TitanBadge`, `EmptyState`, `NotesCard`, `MetaGrid` |
| The set table | `SetLogRow` (a set that can be edited), `LoggedSetRow` (a record), `PlannedSetRow` (a plan), `SetLogHeader`, `PlannedSetHeader`, `SetTargetLine`, `RpePicker`, `SetTypePicker`, `HoldStopwatch`, `TitanValueField` |
| The workout | `SessionHeaderBar`, `SessionProgressRail`, `SessionNameDialog`, `DiscardSessionDialog` |
| Rest | `RestTimerSheet`, `RestCountdown`, `RestTimerDock`, `RestProgressBar`, `RestExpiryAlert` |
| Exercises | `ExerciseListItem`, `ExerciseCard`, `ExerciseImage`, `ExerciseHeroImage`, `BodyDiagram`, `MuscleContributionList` |
| Templates and sessions | `TemplateRow`, `TemplateNameDialog`, `TemplateCategoryPicker`, `SessionRow`, `TrainingCalendar`, `WeekStrip` |
| Figures and records | `StatTile`, `StatChip`, `SessionStatGrid`, `SessionStatChips`, `ChangeChip`, `PrBadge`, `PrValue`, `PersonalRecordRow` |
| Plates | `BarbellDiagram`, `PlateLegend` |
| Charts | `ChartCard`, `ChartPlot`, `LineSeriesChart`, `BarSeriesChart`, `ChartAxisLabels`, `ProgressRing` |
| Navigation and choices | `TitanTabRow`, `TitanSearchField`, `TitanFilterChip`, `TitanFilterChipRow`, `ChipSection`, `SelectableOption`, `StepProgress` |
| Lists | `SwipeToDelete`, `ReorderableItem`, `Modifier.reorderable`, `DragHandle`, `CollapsedReorderRow`, `SupersetLink`, `SupersetBadge` |
| System | `NotificationPermissionPrompt`, `TitanDialog` |

Rules that come with them:

- **The set table** is one column grid in three states. Its two value cells follow the exercise's
  logging mode (`SetValueFields`): weight and reps, distance and time, or time and an added weight.
  Pass the same `showPrevious` to `SetLogRow`, `LoggedSetRow` and `SetLogHeader`, and parse a distance
  with the unit its field is labelled with (`distanceEntryUnit`).
- **A logged set is corrected in its own row.** `SetLogRow` raises `onCommit` when focus leaves the
  row or DONE is pressed. `isActive` marks the row the *next* set goes in, not the one being edited.
- **Reordering goes on the list** (`Modifier.reorderable`), never on the items: a handler on a moving
  row is detached mid-drag. Persist in `onCommit`, once per gesture. A reorderable list also offers
  "move up" and "move down" as accessibility actions, and collapses to one line per item while one is
  held.
- **A chart is never drawn by a feature.** Each clears the semantics over its canvas and carries one
  sentence built from its series. `ChartCard` takes the series once for the plot and both axes. Pass
  `formatValue` unless a hero figure above the plot already says what the marks are worth. A series
  with fewer than `MIN_PLOTTABLE_ENTRIES` draws nothing. `ChartEntry` carries the value to plot and
  the string to read out, so a chart never converts units.
- **A dialog with a text field uses `TitanDialog`**, not `AlertDialog`, whose intrinsic width never
  settles around a text field at some window sizes.
- **`supersetLabels`** turns a grouping into `A1`/`A2`/`B1`, for every screen that draws one.

**Domain enums are labelled once, in `:core:ui`:**

| File | Labels |
| --- | --- |
| `component/DomainLabels.kt` | `SetType`, `PrType` (a kind, as a filter names it: `Fastest`), `PersonalRecord` (a record, as its exercise reads it: `Best pace`, `Top speed`), `MuscleGroup`, `TemplateCategory` |
| `component/ExerciseLabels.kt` | `EquipmentType`, `ExerciseType` (`label()` for a chip, `trackedLabel()` for what a set records), `MechanicType`, `DifficultyLevel`, `Discipline` |
| `component/PreferenceLabels.kt` | `ThemePreference`, `UnitSystem` and `TrainingGoal`, each with a `detail` saying what the value means |

**Never format or parse a number or a date by hand.** `core/ui/.../format/` does both, through ICU:

| Quantity | Stored as | Read with | Typed back with |
| --- | --- | --- | --- |
| Weight | milligrams | `formatWeight`, `formatWeightValue` | `parseWeightMilligrams` |
| Volume | milligram-reps | `formatVolume`, `formatVolumeValue` | |
| Distance | centimetres | `formatDistance`, `formatDistanceValue` | `parseDistanceCentimetres` |
| Pace or speed | whole nanoseconds per centimetre (`paceOf`) | `formatPaceFigure` and `paceUnit` (`5:27` `/km`, by `PaceStyle`), `formatPaceChange` | |
| Duration | seconds | `formatAsClock` (countdown), `formatAsElapsed` (running session), `formatAsLength` (a finished one, `52m`), `formatAsTotal` (a period's worth, `32h`), `formatAsEstimate` (`~55m`) | `parseClockSeconds` |
| Date and time | epoch millis UTC | `formatSessionDate` (`Tue, Apr 28, 2026`), `formatDayAndMonth` (`Apr 28`), `formatTimeOfDay` (`10:14`), `formatMonthAndYear` (`April 2026`), `formatMonthAbbreviation` (`Apr`), `formatDayOfMonth` / `formatWeekday` / `weekdayInitials` | |
| A bare count | an `Int` or a `Long` | `formatCount` (`2,140`) | |
| A whole set | milligrams and a count | `formatSet` (`80 kg × 5`, `12 reps`, or **null** where there is neither), `formatSetCompact` (`80×5`) | |
| A change | a ratio or a difference | `formatPercentChange` (`18%`, unsigned), `formatMagnitude` (`3.2`) | |

- **The unit system is ambient** (`LocalUnitSystem`): call the overload that takes the canonical value
  alone.
- **A parser answers "is this a number", not "is this allowed".** It returns null only for malformed
  input; range is `SetValidator`'s.
- **A formatter never snaps a value onto a plate increment**: a 20 kg bar reads `44.09 lb`.

`FormatCatalog.kt` and `ThemeCatalog.kt` in `core/ui/src/test` render every formatter and every token.
Open their previews rather than guessing.

### Strings

**Every word a user reads is a resource.** `HardcodedText` is an error in the shared `lint {}` block,
but lint only reads XML layouts, so in Compose these rules are the check.

- **Where a string lives.** In the module that draws it. A shared component's strings and the labels
  of domain enums go in `:core:ui`.
- **Naming.** `<screen-or-component>_<what-it-is>`, lowercase with underscores:
  `set_log_column_reps`, `backup_export_failed`. A description for a screen reader ends in
  `_description`. Labels are in sentence case, even where the design draws them uppercase: `Eyebrow`
  and `TitanBadge` uppercase them.
- **A count takes a `<plurals>`, always.** Use `pluralStringResource` and pass the count twice, once
  to choose the form and once to fill the placeholder. The count that chooses is the one the noun
  belongs to: `%1$d of %2$d exercises done` agrees with the total. A figure drawn apart from its word
  still needs one (`stat_sets_short`).
- **A translatable string is never concatenated.** An assembled sentence is a resource with positional
  arguments, and so is a separator that reaches the screen. `:core:ui` has the shared joins:
  `figure_with_unit`, `spoken_separator`, `badge_with_qualifier`, `title_and_body_description`.
- **Right-to-left works.** Use `start`/`end` and `placeRelative`, never `left`/`right` or `place`, and
  read `layoutDirection` in a `Canvas`.
- **Check under the pseudolocales.** The debug build carries `en-XA` (accented, about 30% longer) and
  `ar-XB` (bidi), picked in Developer options → *Languages*. To mirror every screen:

  ```bash
  adb shell settings put global debug.force_rtl 1   # 0 to undo
  ```

- **A new string lands in four files**: `values/` and the three `values-<locale>/`, in the same
  section, with a `many` form on any plural. Hold it to [docs/TRANSLATION.md](docs/TRANSLATION.md) and
  run `make translations-check`. Leave out a string you cannot translate; never paste the English.

### Files and packages

Each class lives in a package that matches its layer and module:

```text
com.titan.core.domain.usecase.LogSessionUseCase
com.titan.core.data.repository.SessionRepositoryImpl
com.titan.core.data.local.dao.SessionDao
```

### Comments

A comment states what the class, function or block does. It never justifies it.

- **One summary line per declaration, and only if the name doesn't already say it.** No KDoc is
  better than `/** The exercise id. */`.
- **Add more only for the contract**: parameters, returns, errors, side effects, units, threading.
- **No justifications.** No "because", "so that" or "rather than", no history, no issue numbers,
  no alternatives considered. The reason for a change goes in its PR description; a decision that
  binds new code goes in the [Decisions](docs/ARCHITECTURE.md#decisions) list, one line.
- **No inline comment** where the code is already clear.
- **Tests**: the backticked name is the documentation. A class gets one line or none.

`make comment-length-check` fails on any Kotlin comment block over 8 lines of text, not counting
the first line of each `@param`-style tag.

## Writing tests

- **One layer per rule.** A domain rule is tested in `:core:domain`; a ViewModel test covers state
  mapping, event routing and what survives process death. A query is tested through its
  `*RepositoryImplTest`, and through its DAO only for constraints, tiebreaks and aggregates the
  repository does not expose. A screen test covers interaction and semantics; text a preview
  already draws is pinned by its screenshot.
- **Fakes and builders come from `:core:domain`'s test fixtures**: `FakeSessionRepository`,
  `aSession()`, `aSet()`. Pass only the arguments the test is about.
- **A ViewModel test** runs `Dispatchers.Main` with `MainDispatcherRule` from `:core:testing`.
- **An import parser's test** extends `HistoryParserContract`, which holds what every format
  promises, and adds the format's own cases.

## Test coverage

`:core:domain` is the only module with coverage floors, enforced by JaCoCo.

| Floor | Scope | Minimum |
| --- | --- | --- |
| Line | the whole module | 95% |
| Line | each package except `model` | 95% |
| Branch | each package except `model` | 75% |

```sh
./gradlew :core:domain:check                          # runs the tests and the floors
open core/domain/build/reports/jacoco/test/html/index.html
```

CI runs the same check and uploads the report as the `core-domain-coverage` artifact, kept three days.

The floors are a **ratchet against regression, not a quality bar**: a covered line ran, but nothing says
its outcome was asserted. `model` is held to the module floor only, because JaCoCo counts the branches of
generated `equals`/`hashCode`. Raise a floor once the module has stayed past it. Lowering one needs a
reason in the PR description.

## Compose tests

**There is no emulator, and there is no `androidTest/` source set.** Compose tests are JVM
unit tests in `src/test`, run by Robolectric, and they come in two kinds:

| Kind | Asks | Lives in |
| --- | --- | --- |
| Behaviour | does it render this state, and emit this event? | a test class you write |
| Screenshot | does it still *look* the same? | mostly a `@Preview`, captured for you |

Both run in `make test` and in CI's `check` job. **Use `make test`, not `./gradlew test`**: without
`verifyRoborazziDebug` in the same invocation, the screenshot tests pass without comparing anything. The
`titan.android.compose` plugin brings every dependency they need.

`:core:ui`'s `example/` package is a worked copy of both. Start there.

```sh
make test                 # behaviour tests + screenshot verification
make screenshots          # re-record the references after an intended visual change
make screenshots-verify   # verify screenshots, without re-recording (runs the tests too)
```

### How to write a screen test

Drive the **stateless** `XScreen(state, onEvent)` half with a hand-built `XUiState`: no ViewModel, no
Hilt graph, no Room.

```kotlin
@RunWith(RobolectricTestRunner::class)
class ExerciseLibraryScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val events = mutableListOf<ExerciseLibraryEvent>()

    @Test
    fun `emits ExerciseClicked with the exercise that was tapped`() {
        composeTestRule.setContent {
            TitanTheme {
                ExerciseLibraryScreen(
                    state = ExerciseLibraryUiState(exercises = listOf(benchPress)),
                    onEvent = events::add,
                )
            }
        }

        composeTestRule.onNodeWithText("Bench press").performClick()

        assertEquals(listOf(ExerciseLibraryEvent.ExerciseClicked(benchPress.id)), events)
    }
}
```

- Use `createComposeRule()`, not `createAndroidComposeRule<Activity>()`.
- **A test that composes an `XRoute` needs Hilt**: `@HiltAndroidTest`,
  `@Config(application = HiltTestApplication::class)` and
  `createAndroidComposeRule<HiltTestActivity>()`, as in `:app`'s `TitanAppNavigationTest`. Prefer
  driving the stateless half.
- Do **not** add `@Config(sdk = ...)`. The generated `robolectric.properties` pins the level for every
  module.
- Wrap the screen in `TitanTheme`.

### How to add a screenshot test

Usually you do not write one. Add a `@Preview` per interesting state (empty, loading, error, full) and
the Roborazzi plugin generates a test for it.

```kotlin
@Preview(name = "Exercise library - empty", showBackground = true)
@Composable
fun ExerciseLibraryScreenEmptyPreview() {
    TitanTheme {
        ExerciseLibraryScreen(state = ExerciseLibraryUiState(), onEvent = {})
    }
}
```

One function holds every variant of a state, and the annotations say how they differ:

- `@ThemePreviews` draws a component at 360dp in the light and the dark theme.
- Stacked `@Preview`s cover other sizes, `fontScale = 2f` and `uiMode = UI_MODE_NIGHT_YES`. Call
  `TitanTheme` without a theme, so that it follows `uiMode`.
- Three or more states that differ only in one argument are a `NamedStates` passed through
  `@PreviewParameter`; each name ends up in its screenshot's file name.

Then `make screenshots` and commit the new PNGs under the module's `src/test/screenshots`.

Write a capture by hand only for what a preview cannot express: a state reached by *driving* the UI, or
a single node on a noisy screen.

```kotlin
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)   // required; the legacy renderer records a blank image
class ExerciseLibraryScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `captures the expanded filter sheet`() {
        composeTestRule.setContent { /* ... */ }
        composeTestRule.onNodeWithText("Filters").performClick()
        composeTestRule.onRoot().captureRoboImage("ExerciseLibraryScreen_filters.png")
    }
}
```

The path is resolved against the module's `src/test/screenshots`.

### How to re-record references

Reference images are committed under `src/test/screenshots`, so a visual change is an image diff that
someone has to review.

```sh
make screenshots     # ./gradlew recordRoborazziDebug -Proborazzi.cleanupOldScreenshots=true
git add -A '*/src/test/screenshots'
```

- Re-record only when the change is intended, and say so in the PR description. Never re-record to make
  a red build green.
- **Always record a whole module.** `cleanupOldScreenshots` deletes every reference with no matching test
  in the run, so a filtered run deletes everything else.
- **CI does not upload the diffs.** Run `make screenshots-verify` locally and open the matching
  `*_compare.png` under `<module>/build/outputs/roborazzi`.

The Play listing's phone screenshots are not references, and nothing compares them. Retake them with
`make store-screenshots` when a change alters one of the six screens they show, or when
`DemoDatasetTest` reports that the demo export changed. See `tools/demo/README.md`.

### Accessibility checks, for free

Every generated preview test also runs the Accessibility Test Framework, the checks behind Google's
Accessibility Scanner, and fails on what the Scanner reports as an error. A test that drives a screen
somewhere no preview goes calls `assertAccessible()` (or `assertAllRootsAccessible()` with a dialog up)
from `:core:testing`. Every screen also carries a `fontScale = 2f` preview. See
[docs/ACCESSIBILITY.md](docs/ACCESSIBILITY.md) for the promises, the accepted deviations, and how to read
a `TouchTargetSizeCheck` finding.

### What these tests do not cover

Robolectric does **not** faithfully reproduce window insets, real font metrics at large scales, TalkBack
or the IME. Those belong to the [device pass](docs/ACCESSIBILITY.md#device-pass).

Every module's tests run at Robolectric's default 320×470dp/mdpi window, except `:app`'s, which run at a
phone's size (`w411dp-h891dp-xxhdpi`, in `app/src/test/resources/robolectric.properties`). A layout bug
that depends on the window size can therefore show up only in `EndToEndJourneyTest`.

## Pull requests

- **One concern per PR** - keep scope tight so the diff stays readable.
- **CI must be green** before requesting a review (lint, tests, build, coverage).
- **Reword what your PR makes untrue.** A comment, doc or string that still waits on an issue the PR closes (`until #54`) should say what the code does now. `make issue-refs-check PR=<number>` lists them.
- **1 approval required** to merge.
- **Squash & merge** - all commits on the branch are squashed into one on `main`. The squash commit message must follow the Conventional Commits format above.
- Delete the branch after merging.
