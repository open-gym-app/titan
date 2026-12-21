# Accessibility

What the app promises a user of TalkBack, a large system font or a thumb, how every build checks it, and what the last pass on a real device found.

## What is checked on every build

`make test` runs the Accessibility Test Framework (ATF), the library behind Google's Accessibility
Scanner, over **every `@Preview` in every Compose module**. `AccessibleComposePreviewTester` in
`:core:testing` does it, as the Roborazzi plugin's tester. A screen test that drives the UI into a state no
preview shows calls `assertAccessible()`, or `assertAllRootsAccessible()` with a dialog up.

| Check | What it catches | Severity |
| --- | --- | --- |
| `TouchTargetSizeCheck` | a tappable element announced under 48 × 48 dp | error |
| `SpeakableTextPresentCheck` | a control with no label a screen reader can say | error |
| `DuplicateSpeakableTextCheck` | two controls announced identically | warning, logged |
| `DuplicateClickableBoundsCheck` | two clickables on the same pixels | error |
| `TraversalOrderCheck` | a focus order that loops or skips | error |
| `TextContrastCheck`, `ImageContrastCheck` | contrast below WCAG AA on the rendered pixels | error |
| `EditableContentDescCheck`, `RedundantDescriptionCheck`, `ClassNameCheck`, `LinkPurposeUnclearCheck`, `TextSizeCheck`, `UnexposedTextCheck` | the rest of the `LATEST` preset | as ATF rates them |

ATF's *errors* fail the test; its *warnings* are printed. Before reading a failure:

- **Compose grows a control's touch bounds to 48dp only into room nothing else holds**, settling siblings
  from last to first. A 32dp control four dp from its neighbour is announced as 36dp wide, whatever
  modifier it carries. The fix is always layout: a gap, a padding or a minimum size (`MIN_TOUCH_TARGET`).
- **A preview shorter than its content produces findings about the preview.** Give a catalogue preview a
  `heightDp` that shows all of it, and a list screen with a bottom bar a height that puts the bar under the
  content. On a device, scroll until no row is cut before scanning.
- **The check runs only when screenshots do**: `make test`, `make screenshots` and CI, not a bare
  `./gradlew test`.

## What the app promises

### Charts and the body diagram

`LineSeriesChart`, `BarSeriesChart`, `BodyDiagram` and `ProgressRing` are each **one node** with a sentence
for a description, such as "Body diagram. Worked directly: Chest, Shoulders. Also worked: Triceps."
`ChartSemanticsTest` and `BodyDiagramTest` assert it.

### Live regions — the things that change without a tap

Each is a **polite** live region, at a cadence that does not talk over the screen:

| What | Where | Says | How often | Test |
| --- | --- | --- | --- | --- |
| The rest countdown | the sheet's status eyebrow (`RestCountdown`); the dock (`RestTimerDock`) once the sheet is swiped away | "Resting, 1:30 left" — the time left rounded **up** to the quarter-minute; "Rest paused, 1:23 left"; "Rest complete" | four times a minute, never on the exact second | `RestTimerSheetTest` |
| The set counter | `SessionStatChips(announces = true)` on the active session | "5 sets · 2,800 kg", as one node — the chips' own words in the chips' own order | once per set logged | `StatTest` |
| Exercise progress | `SessionProgressRail` | "3 of 8 exercises done" | once per exercise finished | (rail description in `SessionHeaderBar`) |
| Import / export progress | `BackupScreen`'s `ProgressRow` | "Exporting… 40%" | in tens of a percent — at most ten times a run, not once per page of rows | `BackupScreenTest` |
| Import from another app | the import screen's progress (`ImportProgressPanel`) | "Reading the file…", then "Saving workouts 40%", then "Storing photos 30%"; the exact count is drawn, not spoken | once for reading, then in tens of a percent per phase | `ImportScreenTest` |

Only one rest region is live at a time: the dock announces only while the sheet is down
(`announces = !state.isRestSheetOpen`).

### State, in words

`stateDescription` is what TalkBack says *first*, and it is the same words on every instance:

| Control | Says | Test |
| --- | --- | --- |
| `SelectableOption` (onboarding goal cards, settings pickers' dialogs) | "Selected" / "Not selected" | `SelectableOptionTest` |
| `PreferenceRow` (a settings picker) | its current value — "Auto, Theme, button"; the drawn value is cleared from the tree so it is said once | `PreferenceRowTest`, `SettingsScreenTest` |
| `CompletionToggle` (the set tick) | "Completed" / "Not completed", label "Set 3" | `SetLogRowTest` |

`PreferenceInfoRow` is not a control: it reads as text and offers no tap. A `PreferenceRow` with
`enabled = false` is announced as disabled, and its supporting line says why.

### A control answers to the words drawn on it

Every node that can be pressed has a spoken name that contains the text visible on it (WCAG 2.5.3, *Label
in Name*): the `END` button is "End the session", not "Finish the session". A Voice Access user says what
they can read, and Accessibility Scanner's `UnexposedTextCheck` requires the drawn text, case and
punctuation stripped, to be a substring of the spoken text.

`clearAndSetSemantics` replaces the children's click as well as their labels. Supply the action again
inside the block (`SupersetLink`), or put the `clickable` *before* the merge in the
modifier chain (`SessionRow`). Test it through the semantics action, not a tap (`SupersetLinkTest`).

### Touch targets

Every control is announced at 48 × 48 dp or more, held by ATF's `TouchTargetSizeCheck` on
every preview. The notable decisions:

- **The set table** (`SetLogRow`, `PlannedSetRow`): the set-type picker, the RPE picker and
  the tick keep their drawn 28 / 32 / 32 dp; the grid carries two clearances instead
  (`INDEX_CLEARANCE`, `TOGGLE_CLEARANCE`) and gives up its 8dp side padding to pay for them.
  A timed exercise's fields (time, distance, added weight) take the same two cells the weight
  and reps do, so they inherit the same widths; each names its set and, for a distance, its unit
  ("Distance in km, set 2"), because the header that says so is hidden from a screen reader.
- **The hold stopwatch** (`HoldStopwatch`): a full-width button under the row, floored at 48dp
  tall. Its reading is drawn and not announced — a live region a second for the length of a
  plank is noise — and the stop control speaks it instead: "Stop timer, set 2, 0:47 elapsed".
- **Filter chips** (`TitanFilterChip`): drawn at 30dp inside a 48dp
  `minimumInteractiveComponentSize`, as Material's own chips are. Chip sections got 18dp of
  air between lines out of it.
- **The workout header** (`SessionHeaderBar`): the three 36dp controls sit 12dp apart; the
  rename target is the whole name-and-clock block, merged into one node, rather than a 13dp
  eyebrow.
- **The weekday picker** wraps to two lines (`M T W T` / `F S S`) wherever seven 48dp cells
  do not fit — which is every phone in portrait.
- **Bottom sheets** pass `SheetDragHandle`, Material's 32dp handle inside a 48dp box.
- **Preference rows** have a 48dp floor.

### Font scale

Every screen has a `fontScale = 2f` preview, so text that clips or overlaps at 2× is an image diff. The
device walk below is the real result.

## Accepted deviations

Each is scoped to one check on one component, by test tag, in `AccessibilityChecks.ACCEPTED_DEVIATIONS`.
Add a new one to this list too.

| Component | Finding | Why it is accepted |
| --- | --- | --- |
| `TrainingCalendar` day cells (`calendar:day`) | `TouchTargetSizeCheck`: ~40dp wide | A month is seven columns and a phone's card gives the row about 300dp; seven 48dp targets need 372. There is no layout that fixes it short of a calendar with fewer days in a week. A trained day's tap filters the session list to that day, which the date filter reaches at full size, so the cell keeps the shortcut at the size the grid allows. Every cell still announces its date and session count. |

### Scanner warnings accepted on the device

*Warnings* seen on the device pass and left as they are.

| Finding | Where | Why it is accepted |
| --- | --- | --- |
| `UnexposedTextCheck`: the spoken sentence paraphrases the drawn text | `LevelHeader` ("Level 14, 91 points to the next level" for `LVL 14 · 240 / 331 XP`), the summary's `ExerciseBreakdownCard` rows ("2 sets of 8, 50 kg max" for `2 × 8 · 50 kg max`), `RecentAttemptsTable` rows, the Titan tab's stage-card heading ("Brick, level 3" for `BRICK · LVL 3`) | None of these can be pressed, so no Voice Access command targets them, and the sentence says what the abbreviations mean — "LVL" and "×" read aloud are letters and a symbol. WCAG 2.5.3 is a rule for controls, and every control follows it (above). |
| `UnexposedTextCheck`: the rest dock shows `1:28` and says "Resting, 1:30 left" | `RestTimerDock` | The dock is a live region announced to the nearest quarter-minute above the remainder — four times a minute rather than sixty — and the description *is* what the region speaks. The exact figure is the sheet's digits, one tap away. See *Live regions*. |
| `DuplicateSpeakableTextCheck`: "Weight, set 1" under exercise 1 and under exercise 2 | `SetLogRow`'s cells | The exercise heading is read immediately before its table in traversal order, so the context is never more than one swipe back; naming the exercise on five cells of every set would make each control a sentence. Voice Access disambiguates duplicates with its numbered overlays. |
| `DuplicateSpeakableTextCheck`: two `FIRST TIME` badges, two `KG` unit tags | `SessionExerciseCard`, `ExerciseProgressionScreen` | Neither can be pressed, and each is the same fact about a different card it sits on. |
| `DuplicateSpeakableTextCheck`: "Set type, set 1, Standard set", "Rate of perceived exertion, set 1" and "Not completed, Set 1" under exercise 1 and under exercise 2 | `SetLogRow`'s other cells | The same reasoning as the weight cell above: each exercise's heading is read immediately before its table, so "set 1" is never more than one swipe from the exercise it belongs to. |
| `DuplicateSpeakableTextCheck`: "Level 2" in the level-up banner and again over the progress bar | The summary's XP card | Neither can be pressed. The banner celebrates the new level and the label names the bar's level; one is the ceremony and one is the figure, and merging them would drop the progress they sit beside. |
| "Item type label": the description "0 selected" contains the state "selected" | The exercise picker's count line under its title | It is a count of rows chosen, not a control's state: the word is what the sentence means, and a description without it ("0 chosen", "0") would no longer match the text drawn beside it. Nothing here can be pressed. |

## What this does not cover

A green build is the floor under the device pass, not the result. The JVM tests do **not** faithfully
reproduce window insets, real font metrics at large scales, the IME, or TalkBack itself: its focus order,
what it says for a role, and how it queues live regions.

## Device pass

Run it with the app's own targets, in this order, on a physical device on adb:

```sh
make a11y-scan               # installs the debug build, switches Accessibility Scanner on, opens the app
make a11y-talkback           # TalkBack on, for the linear-navigation walk
make a11y-font-scale         # system font scale 2.0 (SCALE=1.5 for the middle step)
make a11y-reset              # the services and font scale the phone had before a11y-scan
```

The inventory is every destination in the navigation graph, all twenty-seven:

| Slice | Screens |
| --- | --- |
| Onboarding | Onboarding (5 steps) |
| Home | Home |
| History | Sessions, Template editor, Exercise library, Exercise detail, Plate calculator, Exercise picker |
| Session | New session, Active session, Session summary |
| Progression | Stats, Personal records, Exercise progression, Quest log, Achievements, Body measurements, Progress photos |
| Titan | Titan, Inventory, Roster |
| Settings | Settings, Backup & restore, Import from another app, Health Connect, Reminders, Open source licences |

For each: Scanner — tap its button, expect zero errors (the calendar's day cells are the
accepted exception above); TalkBack — swipe right through every element and confirm every
action is reached in reading order; 2× — walk the screen and look for clipped or overlapping
text. Then, with TalkBack on and the screen face down: start a session, log a set, rest, log
another, finish. The rest timer should speak four times a minute and once when it ends; the set
counter once per set.

### Record

| | |
| --- | --- |
| Device | Samsung SM-A536B |
| Android version | 16 (API 36, security patch 2026-08-05) |
| TalkBack version | Samsung TalkBack 16.0.00.33 |
| Accessibility Scanner version | 2.5.1.896851528 |
| Date | 2026-11-09 to 2026-11-10 |
| Scanner errors | 0 open, from the scan of 2026-11-10 (50 captures). Not re-scanned since the last fixes |
| TalkBack walk | _not recorded_ — TalkBack was installed, but no linear-navigation walk or face-down session has been written up |
| 2× font scale | Walked on the device on 2026-11-09 and 2026-11-10. What is still wrong is under Deviations found |
| Deviations found | Open at 2×, seen in the 2× previews and not fixed: stat tile figures and labels clipped (`4,8…`, `EXERCIS`), muscle names truncated, exercise names truncated in the summary's list, the RPE cells clipped in the set table. By design: the set number and a set's type initial stop growing at 1.3× because they sit in a fixed 24dp square, and the bottom bar's labels share one size, measured so the widest fits its tab. Scanner warnings accepted are in the table above |

Fill the table in and commit it with the pass. The JVM gate above is what keeps the result
true between passes.
