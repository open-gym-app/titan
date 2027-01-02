# Export schema

The JSON document Titan writes when you back a device up, and reads when you restore one. This
file is the specification: tests pin the format, so a change here needs a change to those tests.

| Artifact | Path |
| --- | --- |
| The document, and the version | `core/domain/src/main/kotlin/com/titan/core/domain/backup/model/ExportDocument.kt` |
| One data class per table | `.../backup/model/BackupRow.kt` |
| The tables, and the order they restore in | `.../backup/model/BackupTable.kt` |
| Reading, writing and the `Json` configuration | `.../backup/ExportFormat.kt`, `.../backup/ExportWriter.kt` |
| What an import refuses | `.../backup/BackupValidator.kt`, `.../backup/model/ImportError.kt` |
| The use cases | `.../usecase/ExportUseCase.kt`, `.../usecase/ImportUseCase.kt` |
| The row-level store | `core/data/src/main/kotlin/com/titan/core/data/repository/BackupRepositoryImpl.kt` |
| Round trip, idempotency and schema-drift tests | `core/data/src/test/kotlin/com/titan/core/data/db/Backup*.kt`, `ExportSchemaTest.kt` |

## The shape

```jsonc
{
  "schema_version": 4,
  "exported_at": 1788686970491,        // epoch milliseconds, UTC
  "app_version": "1.0-debug",          // diagnostic only; nothing reads it back
  "preferences": { … },                // the settings store — see below
  "muscle_group":          [ … ],      // one array per table, in restore order
  "tag":                   [ … ],
  "exercise":              [ … ],
  "exercise_muscle_group": [ … ],
  "exercise_tag":          [ … ],
  "workout_template":      [ … ],
  "template_exercise":     [ … ],
  "template_set":          [ … ],
  "workout_session":       [ … ],
  "session_exercise":      [ … ],
  "workout_set":           [ … ],
  "personal_record":       [ … ],
  "body_measurement":      [ … ],
  "deleted_health_connect_session": [ … ],
  "session_xp_claim":      [ … ],
  "session_loot_claim":    [ … ],
  "session_pet_claim":     [ … ],
  "user_progress":         [ … ],
  "achievement":           [ … ],
  "quest_completion":      [ … ],
  "collected_item":        [ … ],
  "pet":                   [ … ],
  "pet_state":             [ … ],
  "pet_loadout":           [ … ],
  "pet_backdrop":          [ … ],
  "pet_feed":              [ … ],
  "food_seen":             [ … ],
  "pet_unlock":            [ … ],
  "unlock_drop":           [ … ]
}
```

**Every key above is present in every document**, empty arrays included. `ExportSchemaTest`
asserts that the list is the tables `TitanDatabase` declares, less the ones it names as not
exported.

### Keys are the schema's names

A top-level array key is a **SQLite table name**. A row's keys are that table's **column names**,
in the order the table declares them, and a nullable column is written as `null` rather than
omitted. A row in an export therefore reads side by side with the newest schema in
`core/data/schemas/com.titan.core.data.db.TitanDatabase/`, and `ExportSchemaTest` holds
them together. Units are the schema's too: milligrams, centimetres, seconds, epoch-millisecond
UTC timestamps, `0`/`1` booleans. See [PERSISTENCE.md](PERSISTENCE.md#storage-assumptions).

`preferences` is keyed by the **Preferences DataStore key names**.

### The `preferences` object

| Key | Type | Absent from a file means |
| --- | --- | --- |
| `unit_system` | `UnitSystem` name | *required* |
| `theme` | `ThemePreference` name | *required* |
| `default_rest_duration_seconds` | int64 seconds, `1`–`86400` | *required* |
| `bar_weight_milligrams` | int64 milligrams, `1`–`10000000000` | *required* |
| `training_goal` | `TrainingGoal` name | *required* |
| `one_rep_max_formula` | `OneRepMaxFormula` name | *required* |
| `onboarding_completed` | bool | *required* |
| `plate_inventory_milligrams` | array of `{weight_milligrams, pairs}`, or `null` | `null`: the user never chose a rack |
| `fitness_level` | `FitnessLevel` name | `BEGINNER` |
| `custom_rep_range_min`, `custom_rep_range_max` | int32 reps | `8` and `12`, also when the file holds one end without the other |
| `custom_increment_milligrams` | int64 milligrams, `1`–`10000000000`, or `null` | `null`: the rack's own smallest step |
| `warmup_suggestions` | bool | `true` |
| `weekly_workout_goal` | int32 sessions, `1`–`7` | `4`, also when the file holds a goal out of range |
| `auto_open_rest_timer` | bool | `true` |

A missing *required* key makes the document `MalformedJson`. A value the build does not recognise
degrades to the setting's default instead. A new settings key is nullable in `PreferencesPayload`,
defaulted on read and listed here, and does not bump `schema_version`.

Not in the object: the notification switches and the reminder schedule, which describe this
phone's permissions and alarms. A restore resets them to their defaults and re-syncs the reminder
alarms (`ReminderScheduler.sync`).

## What is in it, and what is not

- **`personal_record` is exported, not derived again.** Detection rules can change between two
  builds, and a restore must not rewrite the user's records.
- **`session_xp_claim`, `session_loot_claim` and `session_pet_claim` are exported.** Without them
  a restored session would be paid again. `BackupIdempotencyTest` pins it.
- **`deleted_health_connect_session` is exported**, so that the next import does not bring back a
  session the user deleted.
- **`preferences` is exported**, and restored **last**, so the app re-formats once, at the end.
- **The default templates are user rows** in `workout_template`. A file from a phone that deleted
  one restores without it.

**Not exported:**

- The in-progress session draft. The rows it overlaps are exported. An import clears the target
  device's drafts, and takes down the workout's rest notification, its alarm and the idle nudge.
- `progress_photo` and `health_connect_body_import`, listed in `ExportSchemaTest.NOT_EXPORTED`.

## Restore semantics: replace, not merge

**An import wipes every exported table and re-inserts the document.** Afterwards those tables hold
exactly what the document holds. A merge would need a conflict rule for every table, and two devices
seeded from the same library collide on ids that mean different rows.

- **Ids are restored verbatim.** The file's ids are the only ids afterwards, so every foreign key
  in it still resolves.
- **The seeded catalogue comes from the file.** An import does not replay `DatabaseSeed`, which
  would add rows the file does not contain.

### The order

Rows go in in the order the tables are listed above, which is dependency order, and the wipe runs
it backwards. Foreign keys stay **enforced** throughout. `BackupTableTest` pins the order against
PERSISTENCE.md's referential-actions table.

### Atomicity

The wipe and every insert are **one Room transaction**, so a failure rolls everything back. The
import does not call `LocalDataRepository.deleteAll()`, which runs a `VACUUM` and replays the seed.

Two steps are outside the transaction: the file read, before anything is touched, and the settings
write, after the rows are committed. Once the rows are committed the settings write cannot be
cancelled.

### Nothing else runs meanwhile

- An export, a restore and "delete all data" each hold the process-wide `BackupLock` for their
  whole run, so none of them starts while another is between its steps.
- A restore and "delete all data" also hold `SessionLifecycleLock`, so a session cannot be
  started, finished or resumed against rows that are being replaced.
- An export reads every table inside **one read transaction**
  (`BackupRepository.readConsistently`), so the file never holds a set without its parent. The
  app's writes wait until it ends. `ExportSnapshotTest` pins it.

## What an import refuses

Eight typed failures, as `ImportError`. All but the last two leave every table as it was.

| Error | When | State afterwards |
| --- | --- | --- |
| `DocumentTooLarge` | The file runs past `ExportFormat.MAX_DOCUMENT_BYTES` (64 MiB), see [Memory](#memory) | Untouched |
| `MalformedJson` | Not JSON, or not shaped like a document: a missing required column, a string where a number belongs, a truncated file | Untouched |
| `UnsupportedSchemaVersion` | `schema_version` is neither this build's nor one it converts, on either of the two reads of the file | Untouched |
| `ConstraintViolation` | A foreign key naming a row the file does not contain, two rows sharing a primary key or a unique index, a `user_progress` that is not the single row the table admits, a value outside [the ranges the format accepts](#the-ranges-a-value-must-be-in) | Untouched when `BackupValidator` decides it, before anything is cleared. When SQLite decides it, the tables roll back but the live session and its draft stay cleared, and `liveStateCleared` says so |
| `IoFailure` | The file could not be read, or the device could not take the writes (out of space, a disk error) | Untouched when the file cannot be read. A failed write rolls back, with the same `liveStateCleared` |
| `LiveStateNotCleared` | The live session or a draft could not be cleared before the transaction | Tables untouched, but the live session may already have ended and the workout draft been discarded |
| `SettingsNotRestored` | The rows were committed and the settings write after them failed | Rows restored; settings at whatever the store held when it failed |
| `RemindersNotRescheduled` | The rows and the settings were restored and the reminder alarms could not be re-synced | The alarms still follow the old reminder. Reported only when the settings landed |

The drafts are files and cannot join the transaction, so the import clears them before it. Clearing
them after would let a crash leave a draft pointing into a replaced database. `ImportUseCaseTest`
pins the order.

`BackupValidator` checks the document **against itself, before the wipe**. That is possible because
the file is the whole database afterwards. The transaction catches whatever it does not model.

### The ranges a value must be in

No build has written a value outside these ranges, and each one outside them broke the app after a
restore. `BackupValidator` refuses a file that holds one, and `BackupValidatorRangeTest` pins each
range at both of its edges.

| Columns | Accepted | Why |
| --- | --- | --- |
| `id` of every table whose id is a rowid: `muscle_group`, `tag`, `exercise`, `workout_template`, `template_exercise`, `template_set`, `workout_session`, `session_exercise`, `workout_set`, `personal_record`, `body_measurement`, `collected_item`, `pet` | `1` to `9007199254740992` (2^53) | Room rewrites an id of 0 on insert, which strands its references. An id near `Long.MAX_VALUE` leaves `AUTOINCREMENT` nothing to assign, so every later insert fails with `SQLITE_FULL`. 2^53 is the largest integer a reader that parses JSON numbers as doubles reads exactly |
| `workout_session.completed_at`, `.last_active_at`, `.created_at`, `.updated_at`; `session_exercise.created_at`, `.updated_at`; `workout_set.completed_at`, `.created_at`, `.updated_at`; `personal_record.achieved_at`; `body_measurement.created_at`, `.updated_at`; `user_progress.last_counted_at`, `.protection_consumed_at`; `achievement.unlocked_at`; `quest_completion.period_start`, `.completed_at`; `collected_item.acquired_at`; `pet.hatched_at`, `.released_at`; `pet_state.updated_at`; `pet_feed.fed_at`; `pet_unlock.unlocked_at`, `.seen_at` (nullable); `unlock_drop.rolled_at`; `deleted_health_connect_session.started_at` | `0` to `253402300799999`, the epoch to the last millisecond of 9999, UTC | The all-time chart allocates a bucket for every week since the first session. `0` is the `completed_at` of a planned set |
| `workout_set.set_number`, `template_set.set_number` | `1` and up | Sets are numbered from 1 |
| `workout_set.rpe` | `null`, or `10` to `100` | RPE 1 to 10, in tenths |
| `workout_session.heart_rate_avg`, `.heart_rate_max` | `null`, or `1` to `300` beats per minute, with the average no higher than the highest where a row holds both | The recap draws both as figures the user reached |
| `workout_session.is_in_progress` | `1` on at most one row | The app holds one session in progress; a second would never be finished |
| `workout_session.imported_from_file` | `false` on a row with a `health_connect_id` | A session comes from one source, which decides whether it is shared with Health Connect |
| The text columns a primary key or unique index covers: `muscle_group.name`, `tag.name`, `exercise.name`, `.equipment_type`, `.machine_brand`, `achievement.achievement_id`, `quest_completion.quest_id`, `food_seen.collectible_id`, `pet_unlock.key`, `pet_loadout.slot`, `pet_backdrop.habitat`, `unlock_drop.event`, `unlock_drop.item_key`, `workout_session.health_connect_id`, `deleted_health_connect_session.health_connect_id` | Well-formed text: no unpaired surrogate, which JSON can spell as a `\ud800` escape | SQLite's UTF-8 conversion can turn two names that differ in the file into one, so the insert would fail after the drafts were cleared |

### What is repaired rather than refused

These values are brought back into range on the way in, and again by every reader:

- **`user_progress`** (`UserProgressMapper.kt`). `total_xp` is clamped into `0` to
  `XpCalculator.MAX_TOTAL_XP` (10^15). A `current_level` outside the levels that range buys becomes
  the level the total buys. `current_streak`, `longest_streak` and `week_sessions` are clamped to
  zero and up, and `protection_remaining` into `0` to the monthly allowance. A `protection_period`
  that is not a `YYYY-MM` month becomes `null`.
- **`pet`** (`PetMapper.kt`). `xp` is clamped as `total_xp` is, and each of `strength`,
  `endurance` and `mobility` into `0` to `PetStats.MAX` (99,999). A `nickname` is trimmed, and
  becomes `null` when it is blank, over 24 characters or holds a control character. A missing
  `released_at` reads as a pet still kept.
- **`pet_state`**: `fuel` is clamped into `0` to `100`. An `updated_at` in the future is kept, and
  read as now.
- **The settings**: an enum name this build does not have, a number outside the ranges above and a
  plate rack that breaks its own rules all read back as the default.

### What is deliberately *not* refused

Every other invariant PERSISTENCE.md gives to the domain: `SetValidator`'s bounds, dense set
numbering, the superset rules, `BodyMeasurementValidator`'s all-null rule, an exercise's
`default_rest`, and whether an enum-like column or a domain key holds a name this build recognises.

A backup is the user's own data, and refusing it would make an export unrestorable the day a bound
moves. The readers survive such a value instead: sums cannot overflow, the next-load suggestion
judges only sets inside the bounds, an exercise rest outside one second to a day falls back to the
user's default, and a pace, a lean mass or a volume past a `Long` is dropped or held at the bound.
`HostileBackupTest` restores each of these and reads it back through the screens' queries.

## Version history and the compatibility rule

**A reader accepts its own version and the older ones it has an up-converter for, and refuses
every other one.** Guessing at columns that moved would silently corrupt the only copy of a
training history. Each converter in `SchemaUpgrade` gives a file what the matching migration gives
an install ([PERSISTENCE.md](PERSISTENCE.md#migration-strategy)), then the next converter runs.

| `schema_version` | Shipped in | Changes |
| --- | --- | --- |
| 1 | the 1.0.0 release candidates | Initial format: 19 tables, plus `preferences` |
| 2 | unreleased | The Titans milestone and the Health Connect sync. New tables: `pet`, `pet_state`, `pet_loadout`, `pet_feed`, `food_seen`, `pet_unlock`, `session_pet_claim`, `deleted_health_connect_session`. New columns: `collected_item.session_id`, `exercise.workout_activity`, `body_measurement.from_health_connect`, and on `workout_session` `health_connect_id`, `health_connect_activity`, `calories_source` (`ESTIMATE`, `USER`, `IMPORT` or `HEALTH_CONNECT`), `heart_rate_avg`, `heart_rate_max` and `imported_from_file` |
| 3 | unreleased | The titan's life simulation. `pet_state` is `pet_id`, `fuel` and `updated_at`. New tables: `unlock_drop` (`event`, `item_key`, `rolled_at`, `seen`) and `pet_backdrop` (`pet_id`, `habitat`). `pet_loadout`'s slots are `head`, `eyes`, `neck`, `back` and `hands`. `pet_unlock` gains the nullable `origin` and `seen_at` |
| 4 | unreleased | The titan's evolution: `pet.branch` (`power`, `engine` or `flow`, null before the adult stage), `pet.steadfast` and `pet.form_seen` (null for the hatchling) |

**Version 1 to 2:**

- The new nullable columns are `null` and the two flags `false`, with two exceptions.
  `calories_source` is `USER` on a finished session with no `calories`, because version 1 cleared a
  figure without a trace. `workout_activity` is set on the seeded cardio rows.
- `session_pet_claim` holds a claim for every finished session but one imported from Health Connect.
- `pet_unlock` holds what version 2's milestones give the file's level, best streak and distance
  (`VersionTwoMilestones`), stamped with `exported_at`.
- The other new arrays are empty, and anything the file claims under them is dropped.

**Version 2 to 3:**

- `pet_state` keeps its `fuel`, moves `updated_at` one millisecond later and drops the rest.
- A `home` loadout row becomes the pet's `pet_backdrop`, `face` becomes `eyes`, and `chest` becomes
  `neck` unless the pet already wears something there.
- `pet_unlock.seen_at` is set to `unlocked_at`, and `origin` is `null`.
- Every level from the second up to `user_progress`'s (at most `Drops.LAST_DROP_LEVEL`, 1,000) and
  every `achievement` gets a seen `unlock_drop` claim that dropped nothing, stamped with
  `exported_at`.
- Anything the file holds under `pet_backdrop` or `unlock_drop` is dropped.

**Version 3 to 4:** every pet restores with no branch and no trim, which are decided from the
restored history afterwards. A pet at the juvenile stage or past it has its juvenile form marked
seen.

**An early version 1 file** has a `user_progress` row with no `week_sessions`, from before the
streak counted weeks. `WeeklyStreakUpgrade` restarts its streak counts, drops the retired streak
milestones, and brings the protection allowance and the level to today's rules.

`ExportFormat.decode` reads `schema_version` **before** interpreting anything else, so a file from
a newer build is refused for that reason. It checks the version again on the second read, because a
provider may not serve the same bytes twice.

### When to bump

Bump when a change would make an existing file restore into something other than what was exported:
a table added or dropped, a column renamed or retyped, a unit changed. **Adding a nullable column
does not need a bump**: it reads back as null on an older file, and `ignoreUnknownKeys` is on.

Every bump owes a row in the table above and, if older files are to keep restoring, an
up-converter.

## Memory

- **An export never holds the history.** Reads are paged (`BackupRepository.readPage`, 500 rows)
  and written incrementally into an `ExportSink`. `ExportStreamingTest` pins it on the
  1,000-session / 50,000-set fixture.
- **An import holds the decoded document, but never the file's text.** The validator needs the
  whole document before the wipe. `ImportUseCase` takes an `ImportSource`, which opens a stream, and
  reads it twice in 16 KiB batches: once for `schema_version`, once to decode. The first read stops
  after 64 bytes when the stream reports more than 1 MiB and opens with a version this build reads.
  `ExportFormatDecodeTest` pins both reads.
- **A file is not trusted to be small.** Both reads stop at `ExportFormat.MAX_DOCUMENT_BYTES`,
  64 MiB, some 200,000 sets. A larger file is refused before it is decoded, whether or not
  its stream reports a size.
  The decoded document takes about twice the file's size in heap.
  `ExportFormatDecodeTest` fails if the target-scale history (about 15 MB) stops fitting four times
  over.
- **An export has no limit.** The backup screen says so when a file it wrote is too large to restore,
  and when the last automatic one is, while automatic backups are on.

## Where a restore reads from

Only from a `content://` document another app's provider serves. The backup screen refuses a
`file://` path and a URI on any of the app's own authorities, both of which would be read with the
app's own permissions. It checks when the file is picked and again when the restore is confirmed,
because the URI can come back from saved state. The confirmation shows the file's name without
control and direction-override characters.

## Checking a file by hand

```sh
jq empty export.json                                    # it parses
jq 'keys_unsorted' export.json                          # the envelope, then the tables
jq '.workout_set | length' export.json                  # how many sets it carries
jq '.schema_version' export.json                        # which reader will accept it
jq '.workout_set[0] | keys_unsorted' export.json         # a row's columns, in the table's order
```
