# Persistence

How the Room schema in `:core:data` is versioned, what the app writes outside it, and what analytics, backup and import may rely on.

## Where the schema lives

| Artifact | Path |
| --- | --- |
| Entities | `core/data/src/main/kotlin/com/titan/core/data/db/entity/` |
| DAOs | `core/data/src/main/kotlin/com/titan/core/data/db/dao/` |
| Database + migrations | `core/data/src/main/kotlin/com/titan/core/data/db/TitanDatabase.kt` |
| Reference data + catalogue seeding | `core/data/src/main/kotlin/com/titan/core/data/db/DatabaseSeed.kt` |
| Generated seed assets | `core/data/src/main/assets/seed/` |
| Seed generator | `tools/seed/generate_seed.py` (`make seed`) |
| Exported schema JSON | `core/data/schemas/com.titan.core.data.db.TitanDatabase/<version>.json` |
| Migration + DAO tests | `core/data/src/test/kotlin/com/titan/core/data/db/` |

KSP exports one JSON file per schema version (`room.schemaLocation` in `core/data/build.gradle.kts`). The files are **committed** and wired in as test assets, so the migration tests can build a historical database from its own spec. Never delete or hand-edit a released version's JSON.

## Migration strategy

There is no `fallbackToDestructiveMigration`: a version with no path to the current schema throws at startup instead of wiping the only copy of a training history.

### Checklist for a schema change

1. Change the entities.
2. Bump `version` in `@Database` (`TitanDatabase.kt`).
3. Add a `Migration` covering the bump to `TitanDatabase.MIGRATIONS`.
4. Build once so KSP exports `schemas/<new version>.json`, and commit it.
5. Add a `MigrationFixture` for the version you migrate *from* in `DatabaseMigrationTest`: it seeds rows through raw SQL at the old version and asserts they survive the upgrade.

Every exported version is frozen once another migrates from it, or once an install holds it: Room's identity check fails on an amended one.

| Version | Migration | What it does |
| --- | --- | --- |
| 1 | | The 1.0.0 release candidates |
| 2 | `MIGRATION_1_2` | Adds the Titans tables (`pet`, `pet_state`, `pet_loadout`, `pet_feed`, `food_seen`, `pet_unlock`, `session_pet_claim`), `collected_item.session_id`, the Health Connect tables (`health_connect_body_import`, `deleted_health_connect_session`), `body_measurement.from_health_connect`, `exercise.workout_activity` with a back-fill of the seeded cardio rows, and on `workout_session`: `health_connect_id`, `health_connect_activity`, `calories_source`, `heart_rate_avg`, `heart_rate_max` and `imported_from_file` |
| 3 | `MIGRATION_2_3` | The titan's life simulation, below |
| 4 | `MIGRATION_3_4` | The titan's evolution: `pet.branch`, `pet.steadfast` and `pet.form_seen` |
| 5 | `MIGRATION_4_5` | The training rollup (`training_week`, `exercise_span` and their triggers), computed from the history, and the index on `workout_session.completed_at` |
| 6 | `MIGRATION_5_6` | Three indexes widened: `personal_record(exercise_id, pr_type, achieved_at)`, `workout_session(template_id, created_at)` and `workout_session(completed_at, is_in_progress, health_connect_id)` |

**`MIGRATION_2_3`:**

- `pet_state` is rebuilt as `pet_id`, `fuel` and `updated_at`. Fuel is clamped into `0..100`. `updated_at` moves one millisecond later (saturating), because a version 2 feed wrote the state and its meal at the same moment, and a checkpoint counts every meal at or after its own.
- `unlock_drop` is new, with a seen claim that dropped nothing for every level from the second up to `user_progress.current_level` and for every `achievement` row: version 2 already paid those.
- `pet_unlock` gains `origin` (NULL on existing rows) and `seen_at` (their `unlocked_at`).
- A `pet_loadout` row in the `home` slot moves to the new `pet_backdrop` under the same key. `face` becomes `eyes`; `chest` becomes `neck` unless the pet already wears something there.

**`MIGRATION_3_4`** marks the juvenile form seen on every pet at level 10 or more. It cannot decide the branch of a pet past level 25, which needs its training history: `SettlePetEvolutionUseCase` does, at launch (`MainViewModel`) and after a restore (`ImportUseCase`).

The backup format has its own version, still 4: version 5 only adds derived tables, which a backup leaves out, and version 6 only changes indexes. `SchemaUpgrade` converts an older file as the migrations convert an install.

`DatabaseMigrationTest` reads the current version and the exported schemas at runtime, so a new version needs only a fixture:

| Test | Fails when |
| --- | --- |
| `every schema version up to the current one is exported` | step 4 was skipped |
| `the current schema matches its exported spec` | entities drifted from the committed JSON |
| `migrations form an unbroken path from version 1 to the current version` | step 3 was skipped, or a gap between two bumps |
| `every exported version migrates up to the current schema` | a migration produces a schema Room does not accept |
| `every migration preserves the data seeded at its start version` | step 5 was skipped, or a migration loses data |
| `opening a database at an unmigrated version fails instead of wiping it` | a destructive fallback gets added |

### Writing the migration itself

- Foreign keys are **not enforced inside the migration transaction**: `TitanDatabase.foreignKeysCallback` turns them on in `onOpen`, after migrations. A migration that rebuilds a table must finish with `PRAGMA foreign_key_check`.
- `DatabaseSeed` runs from `seedCallback.onCreate`, so **only on a fresh install**. New reference data (a muscle group, a system tag) goes in the migration *and* in the seed, with `INSERT OR IGNORE` keyed on the unique `name`.

## Seed data

The baseline exercise library is **generated, not hand-written**. `tools/seed/generate_seed.py` reads the public-domain [`yuhonas/free-exercise-db`](https://github.com/yuhonas/free-exercise-db) dataset, pinned in `tools/seed/source.lock` by commit and by the sha256 of that commit's tarball, and emits two assets:

| Asset | Contents |
| --- | --- |
| `core/data/src/main/assets/seed/exercises.sql` | 17 muscle groups, 9 system tags, 873 exercises, 2 574 muscle links, 1 722 tag links |
| `core/data/src/main/assets/seed/images/*.webp` | One 400 px photo per exercise, ~8 MB total, referenced by `exercise.icon` |

| Command | Effect |
| --- | --- |
| `make seed` | Regenerate from the pinned commit |
| `make seed-update` | Re-pin `source.lock` to upstream HEAD, then regenerate |
| `make seed-rehash` | Pin the tarball sha256 of the commit already in `source.lock` (after Renovate moves it), then regenerate |
| `make seed-check` | Fail if the committed assets are stale (runs in CI) |
| `make seed-test` | Run the generator's own tests, `tools/seed/test_generate_seed.py` (runs in CI) |
| `make seed-deps` | Install the hash-pinned Pillow from `tools/seed/requirements.txt` |

- **The generator trusts nothing it reads.** The tarball's sha256 is checked on every run, cached or not. Pinning also asks GitHub whether the commit is in upstream `main`'s history, because codeload serves a fork-only commit under the upstream name. A commit that is not 40 lowercase hex characters, an exercise id outside `[A-Za-z0-9_-]+` and a C0 control character in upstream text each stop the run before anything is written.
- **`make seed-check` compares bytes.** It regenerates the SQL and re-encodes every image, and fails on any image that differs, is missing or is not a regular file, and on any other file in `images/`. That needs the Pillow pinned in `tools/seed/requirements.txt`: run `make seed-deps` in a CPython 3.14 virtualenv, the series the hashes cover. A wheel for another platform may encode differently, so CI's Linux run decides.
- **A Renovate PR that moves the commit fails the check** until someone runs `make seed-rehash` on its branch and commits the result. Renovate raises that PR only once it is approved on the Dependency Dashboard.
- **`exercises.sql` is parser-free**: every line is blank, a `--` comment or one complete statement, and paragraphs are joined with `char(10)`. Every statement is `INSERT OR IGNORE`, so a replay is a no-op (`DatabaseSeedTest`).
- **Exercise, muscle-group and tag ids are written explicitly**, in the order of `MUSCLE_GROUPS` / `SYSTEM_TAGS` in the generator and of the upstream slugs. Reordering renumbers rows, so never refer to a seeded row by id.

### Default templates

`DatabaseSeed.insertDefaultTemplates` writes the default templates after the catalogue, in the same transaction. They are defined in `core/data/.../db/DefaultTemplates.kt`:

- Names are string resources, read in the device's language when the database is created.
- Exercises are referenced by natural key (name and equipment type, on a seeded row with no machine brand) and resolved at write time. A default that does not resolve is skipped with a log line; `DatabaseSeedTest` fails on any miss.
- Rows are numbered by `TemplateExerciseMapper`, as the template repository numbers them.

Once written they are **ordinary templates**: nothing marks them, so the user edits and deletes them, and export, import and the widget treat them as user rows. `icon` stays NULL.

**This step is not idempotent**, because `workout_template.name` has no unique index. It runs in `onCreate` and after the wipe in "Delete all data", never on open or during an import. A deleted default stays deleted; Settings › Workout › *Restore default templates* (`RestoreDefaultTemplatesUseCase`, over `DefaultTemplateCatalogue`) puts back the ones whose name, in any language the app ships, no template carries.

### Field mapping

| Column | Upstream field | Note |
| --- | --- | --- |
| `name`, `instructions` | `name`, `instructions[]` | Paragraphs joined with `\n` |
| `exercise_type` | `category` | The *logging mode*: barbell-shaped disciplines fold into `STRENGTH`, `cardio` → `ENDURANCE`, `stretching` → `ISOMETRIC` |
| `discipline` | `category` | 1:1, keeping what the fold above loses |
| `equipment_type` | `equipment` | Never NULL: `other` and a missing value become `OTHER`, because SQLite treats NULLs as distinct in the unique index |
| `mechanic_type`, `difficulty_level` | `mechanic`, `level` | Direct, nullable |
| `is_unilateral` | *derived* | From name markers (`One-Arm`, `Single-Leg`, `Alternating`, …); `false` without one |
| `icon` | `images[0]` | Asset-relative path to the bundled WebP |
| `workout_activity` | *derived* | The `WorkoutActivity` a session of the movement is written to Health Connect as, from the name of a `cardio` row (`ACTIVITY_NAMES`). NULL on every lift and on cardio Health Connect has no type for. A column, so that a rename keeps it |
| `exercise_muscle_group` | `primaryMuscles`, `secondaryMuscles` | Exactly one `is_primary` row per exercise, enforced by the generator and by `DatabaseSeedTest` |
| `exercise_tag` | `force`, `mechanic`, `category`, `name` | `PUSH`/`PULL`/`STATIC` and `COMPOUND`/`ISOLATION`; `DYNAMIC` for stretches and plyometrics that travel; `SPEED` for cardio rides, rows and skates and `SWIM` for swims, which decide how a best pace is shown |

Every upstream field is imported except the second photo. `machine_brand`, `default_rest` and `notes` stay NULL: they belong to the user.

**`instructions` is the how-to** seeded from upstream; **`notes` is what the user writes** and is never seeded.

## Storage assumptions

Physical units are integers. There is no floating point in the schema, so values round-trip through JSON exactly.

| Concept | Unit | Columns |
| --- | --- | --- |
| Weight | milligrams | `workout_set.weight`, `personal_record.weight`, `personal_record.estimated_1rm`, `template_set.weight`, `body_measurement.weight` |
| Distance | centimeters | `workout_set.distance`, `workout_set.elevation_gain`, `personal_record.distance`, `template_set.distance` |
| Circumference | millimeters | `body_measurement.neck`, `.shoulders`, `.chest`, `.waist`, `.hips`, `.arm`, `.forearm`, `.thigh`, `.calf` |
| Body fat | percent x 10, range 1-1000 | `body_measurement.body_fat` |
| Duration and rest | seconds | `workout_set.duration`, `workout_set.rest_after`, `personal_record.duration`, `template_set.duration`, `exercise.default_rest` |
| RPE | RPE x 10, range 10-100 | `workout_set.rpe` |
| Steps | a count, range 1-10,000,000 | `workout_set.steps` |
| Energy | kilocalories, range 1-50,000 | `workout_session.calories` |
| Workout rating | 1-5 | `workout_session.rating` |
| Timestamps | epoch milliseconds, UTC | every `*_at` column |
| Booleans | INTEGER 0/1 | `is_completed`, `is_in_progress`, `is_primary`, `is_system`, `is_custom`, `is_unilateral` |

Nothing below is held by the schema unless it says so: an importer or a restore that writes to the tables has to check it.

### Enums and unknown values

- **Enum-like text columns** (`exercise_type`, `discipline`, `equipment_type`, `mechanic_type`, `difficulty_level`, `set_type` on `workout_set` and `template_set`, `pr_type`, `workout_template.category`, `workout_session.health_connect_activity` and `.calories_source`, `exercise.workout_activity`) hold uppercase names the domain validates.
- **Domain keys are never validated against this build**: `achievement.achievement_id`, `collected_item.collectible_id` and `.source`, `pet.species_id` and `.branch`, the gear, habitat, slot and event keys. An unknown one comes from a newer version. A restore keeps it and readers skip it or show a fallback.

### Sessions

- **In progress** is `is_in_progress = 1`; resume picks the highest `last_active_at`. `completed_at` is NULL until the session is finished.
- **`name`: NULL means unnamed and is not `''`.** A session copies its template's name when it starts, so renaming the template does not retitle it, and `template_id` only records where it came from. `WorkoutSession.normalizeName` trims the name and turns blank into NULL; a reader should treat blank as unnamed too.
- **`calories` and `rating`** describe the whole workout and are nullable. `SessionEffortValidator` bounds both, through `RecordSessionEffortUseCase`. `FinishSessionUseCase` writes `CalorieEstimate`'s figure when there is none.
- **`calories_source`** (`CalorieSource`) says where the figure came from: `ESTIMATE`, `USER`, `IMPORT` (another app's file) or `HEALTH_CONNECT`.
  - `USER` with NULL `calories` means the user cleared it. `MIGRATION_1_2` and `SchemaUpgrade` give that marker to every finished version 1 session without a figure.
  - NULL means unknown, and is never shown as an estimate.
  - A figure read from Health Connect replaces only an `ESTIMATE`, an earlier `HEALTH_CONNECT` figure or a missing one the user did not clear (`WorkoutSession.acceptsMeasuredCalories`, held in the `WHERE` of `WorkoutSessionDao.storeMeasuredCalories`). The sync never writes it back.
- **`heart_rate_avg` and `heart_rate_max`** are beats per minute, nullable and written together, only from Health Connect's aggregate over the session (`ReadSessionFromHealthConnectUseCase` and the session import). `SessionHeartRate` bounds them to 1-300 with the average no higher than the highest. A different read replaces them and leaves `updated_at` alone (`WorkoutSessionDao.storeHeartRate`); an empty read changes nothing, because Health Connect stops answering after 30 days.

### Sets

- **`completed_at` is NOT NULL**: a planned set holds `0` with `is_completed = 0`. Filter on `is_completed = 1`. `MarkSetCompletedUseCase` stamps it on the first tick, and un-ticking clears only the flag.
- **`set_number` is contiguous from 1** within a `session_exercise`. `LogSetUseCase` numbers past the highest, `DeleteSetUseCase` renumbers the survivors in one write, and `RestoreSetUseCase` reopens the gap on undo. There is no unique index, because one would not express denseness.
- **Required dimensions depend on `exercise.exercise_type`**: `STRENGTH` needs `reps`, `ENDURANCE` a `duration` (distance optional), `ISOMETRIC` a `duration`. `SetValidator` applies this only to completed sets. Extra dimensions are always allowed.
- **`elevation_gain` and `steps`** belong to cardio and stay NULL elsewhere. Zero is a valid climb but not a valid step count.
- **Bounds**, checked by `SetValidator`, which the caller has to run:

  | Column | Range |
  | --- | --- |
  | `reps` | 1-10,000 |
  | `weight` | 0-10 t (10,000,000,000 mg) |
  | `duration` | 1-864,000 s (10 days) |
  | `distance` | 0-10,000 km (1,000,000,000 cm) |
  | `elevation_gain` | 0-50 km (5,000,000 cm) |
  | `steps` | 1-10,000,000 |
  | `rest_after` | 0-86,400 s |
  | `heart_rate_avg`, `heart_rate_max` | 1-300 bpm |

  A NULL dimension is legal. A restore does not apply the bounds ([export-schema.md](export-schema.md#what-is-deliberately-not-refused)), so every reader has to survive a row outside them.

### Templates

- **A plan lives in `template_set`, one row per set**, numbered from 1 and contiguous, with `(template_exercise_id, set_number)` unique. `WorkoutTemplateDao.updateWithExercises` replaces a template's body wholesale. An exercise with no sets is legal. A plan holds no RPE and no rest: the timer uses the exercise's `default_rest`, or the user's setting (`RestDurations`).
- **Applying a template writes real `workout_set` rows** with `is_completed = 0` and `completed_at = 0` (`StartPlannedSessionUseCase`). Later edits to the template do not reach them; `session_exercise.template_exercise_id` is the only link back.
- **`workout_template.category`: NULL is not `GENERAL`**, it means no category. An unknown name reads as NULL.
- **The estimated duration is derived**, never stored or exported. `TemplateDuration` adds, per exercise, 3 s per planned rep (30 s for a set that plans none, or the set's own `duration`) and the rest after each set, less the last one. A superset rests only after its last member, and an exercise with no sets costs nothing.
- **`superset_group`** on `session_exercise` and `template_exercise` is an ordinal within that one list, dense from 0 in position order. NULL means no superset. It changes when the list is edited, so never store one elsewhere. A group has at least two members at consecutive positions; `Supersets` holds the rules, `TemplateError.InvalidSuperset` refuses a broken template, and a group left with one member goes back to NULL.

### Body measurements

- **One dated entry per measurement session, with every figure nullable**, `weight` included. `BodyMeasurementValidator` bounds the figures and refuses an entry with none.
- A limb is one figure; an import from a source with both sides keeps the larger.
- `created_at` is when the measurement was **taken**, and both queries order by it.
- **Lean mass is derived** (`BodyMeasurement.leanMass`, `weight x (1000 - body_fat) / 1000` in integer arithmetic) and never stored or exported. A `body_fat` outside 0-1000 yields none.

### Health Connect

- **An imported session has no exercises and no sets** (`ImportFromHealthConnectUseCase`). It holds the record's span, title, `health_connect_id` and `health_connect_activity`, plus calories and heart rate where they may be read. It counts wherever sessions count and adds nothing to a sum of sets. Three queries leave it out: `WorkoutSessionDao.countFinishedBy` and `countFinishedIn`, because an import earns nothing, and the "most recent session" in `PersonalRecordDao.getRecordsPage`. Filter on `health_connect_id IS NULL` for sessions logged here.
- **`workout_session.imported_from_file`** marks a session from another app's file (`ImportHistoryUseCase`). It is never set together with `health_connect_id`. The source app may already have shared that session, so `BackfillHealthConnectUseCase` leaves it out unless the user ticks it in, and `SyncToHealthConnectUseCase` never writes it. Sessions a version 1 build imported read `0`.
- **`body_measurement.from_health_connect`** marks an imported entry: one per instant, with the record's time as `created_at`. `SyncBodyToHealthConnectUseCase` never writes it back. An entry logged here or imported from a file is written under a client record id built from `id` and `created_at`. File imports sync in batches of `WorkManagerHealthConnectBodySyncScheduler.ENTRIES_PER_PASS`, to stay inside Health Connect's limit on background calls.
- **`health_connect_body_import`** remembers the body records already dealt with: record id, `measured_at` and `metric`. It is written with the entries (`BodyMeasurementDao.saveHealthConnectImport`). A later import skips a known id and any record of the same `metric` at the same moment, so an entry the user deleted stays deleted. Rows older than the 30-day import window are dropped. It is not exported, and a restore empties it.
- **`deleted_health_connect_session`** remembers the imported sessions the user deleted, so the next import skips them. It is written in the delete's transaction (`SessionDeletionRepositoryImpl.delete`) and read by `HealthConnectSessionRepository.getDeletedImportIds`. It is kept and exported, because the deletion is a decision about the history.

### Progress, streaks and achievements

- **`user_progress` holds exactly one row**, with its key pinned by `CHECK (id = 1)`. Room cannot declare that, so `TitanDatabase.singleRowProgressCallback` re-creates the table from `UserProgressEntity.CREATE_TABLE_SQL`: **anything that opens this database must register that callback, tests included**. There is no row until the first XP award or finished session; `UserProgressDao.mutate` supplies it.
- **`current_level` is written only from `XpCalculator`'s curve.** A level-up is computed from the totals either side of the award, never from the column. The total stays within `0` and `XpCalculator.MAX_TOTAL_XP` (10^15), and `repaired()` (`UserProgressMapper.kt`) brings a restored row back into range, on import and in every reader.
- **`last_counted_at` is the last session counted towards the streak.** One finished at or before it counts nothing, which makes a re-run harmless. `week_sessions` and `week_goal_met` describe its week. `week_goal_met` is stored because the goal can change mid-week.
- **`protection_remaining`** is what is left of the allowance of the month in `protection_period` (`YYYY-MM`): one a month, spent when a short week would break a streak (`StreakCalculator.advance`), in the streak's own transaction. The refill is lazy, so a reader applies `StreakProtection.replenishedFor` for the month it draws. Nothing is decided from `protection_consumed_at`.
- **`achievement`** is keyed by the domain's id (`Achievements`) and written with `INSERT OR IGNORE`, so it keeps the first unlock. `unlocked_at` is the finishing session's timestamp. `WeeklyStreakUpgrade` drops the retired `seven_day_streak` and `thirty_day_streak` from old files.

### Claims

Each non-idempotent step of the post-session cascade first claims the session in a table of its own. The claim is taken **before** the work, so a crash under-pays and never pays twice. It cascades with the session and belongs in every export.

| Table | Fences | Note |
| --- | --- | --- |
| `session_xp_claim` | The XP awards | |
| `session_loot_claim` | The trophy roll and the food draw | Spent even when nothing drops |
| `session_pet_claim` | The active pet's growth (`GrowPetUseCase`) | Spent even with no active pet. Growth is computed from the session's sets (`SessionXp.isPaidSet`), not from the XP awarded. `MIGRATION_1_2` and `SchemaUpgrade` claim every session finished under version 1 |
| `unlock_drop` | One roll per level-up (`level:<n>`) or achievement (`achievement:<id>`) | Below |

### Loot

- **`collected_item` is an inventory, not a set**: the same collectible can drop again, and each drop is its own row. `acquired_at` is the triggering event's time, and `source` is the key of what caused the drop.
- `session_id` says which session a drop came from. It is nullable, with `SET NULL`, so deleting a session keeps its drops.
- **Food** is a collectible with `source = session_finished`. With a titan, a session with paid sets earns one to three items (`FoodDrop`), and a workout trained in another app none. The draw has its own pool, after the trophy roll and under the same claim.

### Titans

The code says *pet* and the screen says *titan*.

- **`pet`** points at its egg through `hatched_from_item_id`. That column is unique, so an egg hatches once, and `RESTRICT`, so the egg's row is kept. `xp`, `strength`, `endurance` and `mobility` are stored; the level and the stage are derived from `xp`. `repaired()` (`PetMapper.kt`) clamps the values and drops an invalid nickname, on restore and in every reader.
- **At most one pet is active.** Room has no partial unique index, so `PetDao.makeActive` and `PetDao.hatch` hold the rule in a transaction. If two rows are flagged, readers take the lowest id.
- **A released pet stays a row** with `released_at`, so its egg stays hatched. Every read but `findByEgg` skips it. `PetDao.release` also clears its loadout, backdrop and `pet_state`; if it was active, the oldest kept pet takes over. Its gear stays owned.
- **`branch` and `steadfast` are written once**, in the transaction of the growth that reaches their stage (`PetDao.changeActive`): the branch at level 25, from the six weeks of training before it (`PetBranchRules`), the trim at level 50. `PetDao.settleEvolution` is the only other writer, and only where `branch` is NULL. An unknown branch shows the juvenile form. The form keys (`species.stage[.branch]`) are a storage contract. Both columns are cosmetic.
- **`form_seen`** is the key of the last form the user was shown, so each evolution is announced once (`PetEvolution.revealOf`). NULL reads as the hatchling.
- **`pet_state` is a checkpoint**: a pet's fuel at a moment. `TitanSimulation` replays the titan's life from it, the meals in `pet_feed` at or after it and the pet's id as a seed, so **a read never writes** and two reads at one moment agree. `TitanLifeRepository.update` moves the checkpoint up to the start of the last twelve hours, which changes nothing a reader sees. Fuel is clamped into `0..100` on restore and on read, a checkpoint in the future reads as now, and a pet with no row reads as `TitanFuel.START` at `hatched_at`.
- **Only the active titan lives.** Becoming active moves the checkpoint to that moment with the fuel it held (`TitanPause`), so inactive time is never replayed.
- **`pet_feed` is what was eaten**, keyed by `collected_item_id`, so an item is eaten once. The pantry is every food drop no feed names. `FeedUseCase` eats the copy with the lowest `id` and moves the checkpoint in one transaction. `RESTRICT` on the drop, `SET NULL` on the pet.
- **`food_seen`** holds, per food, the newest drop the user has looked at. A food is new while it holds a later one.
- **`pet_loadout`** is one piece per body slot (`GearSlot`: `head`, `eyes`, `neck`, `back`, `hands`), keyed `(pet_id, slot)`, naming the gear by `Gear.key`. Gear is cosmetic.
- **`pet_backdrop`** is the habitat drawn behind a pet, at most one.
- **`pet_unlock`** is the gear and habitats the user owns, whichever titan wears them, keyed by `Gear.key` or `Habitat.key`. `origin` is the event that dropped a piece, NULL for one earned before drops. `seen_at` is NULL until the user opens it in the inventory. The four habitats and three pieces of gear every titan starts with are never stored.
- **`unlock_drop`** is one row per level-up or achievement rolled: `item_key` (NULL for nothing), `rolled_at`, and `seen` once its reveal has played. `RollDropsUseCase` rolls the unclaimed events after a finished session and after a restore. `PetUnlockDao.claim` checks, rolls and writes the claim and the unlock in one transaction. `Drops.roll` is seeded by the event's key.

### Identity and uniqueness

| Table | Natural key | Note |
| --- | --- | --- |
| `exercise` | `(name, equipment_type, machine_brand)` unique | Keeps PRs separate per machine brand. Rows with a NULL brand do **not** collide, because SQLite treats NULLs as distinct |
| `muscle_group` | `name` unique | 17 seeded values |
| `tag` | `name` unique | 9 seeded system tags, plus user tags |
| `session_exercise` | `(session_id, position)` unique | `SessionExerciseDao.rewriteLayout` parks rows at negative positions while it reorders them, in one transaction |
| `template_exercise` | `(template_id, position)` unique | Same |
| `template_set` | `(template_exercise_id, set_number)` unique | |
| `workout_session` | `health_connect_id` unique | NULL for a session logged here. `WorkoutSessionDao.insertImported` is `INSERT OR IGNORE`, so a record is stored once |
| `workout_set` | none | See [Sets](#sets) |
| `user_progress` | `id`, pinned to 1 | The `CHECK` comes from a callback, not from Room |
| `achievement` | `achievement_id` primary key | |
| `session_xp_claim`, `session_loot_claim`, `session_pet_claim` | `session_id` primary key | One claim per session |
| `pet` | `hatched_from_item_id` unique | One pet per egg. The egg's id is local, so this key is not portable |
| `pet_state` | `pet_id` primary key | |
| `pet_loadout` | `(pet_id, slot)` primary key | |
| `pet_backdrop` | `pet_id` primary key | |
| `pet_feed` | `collected_item_id` primary key | |
| `food_seen` | `collectible_id` primary key | |
| `pet_unlock` | `key` primary key | |
| `unlock_drop` | `event` primary key | |
| `deleted_health_connect_session` | `health_connect_id` primary key | A second delete of the same record is ignored |
| `collected_item` | none | `id` is the whole identity |
| `progress_photo` | `file_name` unique | Two rows can never claim one image |

**Ids are not portable across devices or exports.** Anything that matches rows across installs uses the natural key and remaps ids.

**Ids are not unique over time either.** A restore writes back ids this device has used, and "Delete all data" restarts the numbering (`LocalDataRepositoryImpl.wipe` clears `sqlite_sequence`). Anything outside the process that names a session, such as an alarm or a notification button, carries the row's `created_at` beside the id (`SessionRef`) and is refused when they do not match.

### Referential actions

| Child | Parent | On delete |
| --- | --- | --- |
| `exercise_muscle_group` | `exercise` | CASCADE |
| `exercise_muscle_group` | `muscle_group` | RESTRICT |
| `exercise_tag` | `exercise` / `tag` | CASCADE |
| `template_exercise` | `workout_template` | CASCADE |
| `template_exercise` | `exercise` | RESTRICT |
| `template_set` | `template_exercise` | CASCADE |
| `workout_session` | `workout_template` | SET NULL |
| `session_exercise` | `workout_session` | CASCADE |
| `session_exercise` | `exercise` | RESTRICT |
| `session_exercise` | `template_exercise` | SET NULL |
| `workout_set` | `session_exercise` | CASCADE |
| `personal_record` | `exercise` / `workout_set` | CASCADE |
| `session_xp_claim` | `workout_session` | CASCADE |
| `session_loot_claim` | `workout_session` | CASCADE |
| `session_pet_claim` | `workout_session` | CASCADE |
| `collected_item` | `workout_session` | SET NULL |
| `pet` | `collected_item` | RESTRICT |
| `pet_state` | `pet` | CASCADE |
| `pet_loadout` | `pet` | CASCADE |
| `pet_backdrop` | `pet` | CASCADE |
| `pet_feed` | `collected_item` | RESTRICT |
| `pet_feed` | `pet` | SET NULL |

RESTRICT stops the deletion of an exercise that history points at; the UI offers archiving instead.

A restore inserts parents first, in `BackupTable`'s order, and wipes in reverse. `BackupTableTest` holds that order to this table.

`personal_record` is **derived data**: the PR engine can recompute it from history. The backup exports it anyway ([why](export-schema.md#what-is-in-it-and-what-is-not)).

## The training rollup

`training_week` and `exercise_span` hold what the finished sessions add up to, so that a chart over years reads a few hundred rows instead of every set.

- **`training_week`** is one row per week: volume, training days, sessions and training time.
- **`exercise_span`** is one row per exercise and span: a week, 16 weeks or 256 weeks, numbered by `WeekSpans`. `WeekSpans.cover` picks the fewest spans that make up a range.
- **`TrainingRollup`'s triggers write both**, and nothing else does. A write to a finished session recomputes the week it falls in, from the sets, in the same transaction. Logging into a workout in progress recomputes nothing.
- **Many sessions at once go through `withRollupDeferred`**: restore and "Delete all data". It drops the triggers, recomputes everything once and puts them back, in one transaction. Nothing inside it may read the rollup.
- **A history import goes through `withRollupPostponed`**: the triggers note the weeks it touches, and those are recomputed once at the end of the transaction, or every week when they are a quarter of the history or more. Nothing inside it may read the rollup either.
- **The rollup holds weeks 1 to 16383** (1970-01-05 to 2284). `RollupRange` cuts a range of days into those whole weeks and what is left at either end, which the queries read from the sets.
- **Both tables are left out of backups.** Every opener of the database adds `trainingRollupCallback`.

The triggers run on SQLite 3.18 (API 26): no `UPSERT`, no window function, and no `INSERT OR IGNORE`, whose policy the outer statement overrides. `TrainingRollup.install` leaves a trigger that exists as it is, so a migration that changes one must drop it first.

## Analytics assumptions

The aggregates in `WorkoutSetDao`, `WorkoutSessionDao` and `PersonalRecordDao` run in SQLite, so results scale with the number of buckets.

- **Volume = `weight x reps`**, in milligram-reps. A set missing either contributes 0 and does not drop its bucket.
- **Only completed sets count** (`is_completed = 1`), and only in finished sessions (`is_in_progress = 0` and a non-null `completed_at`). `getTotalsBySession` is the exception: it totals a workout in progress.
- **Every sum is `CAST(TOTAL(...) AS INTEGER)`, never `SUM`.** `SUM` fails the query when a restored row overflows 64 bits. `TOTAL` cannot, and is exact below 2^53.
- **A session belongs to the week it was finished in**, for volume and consistency alike, even when it ran past midnight.
- **Weeks start on Monday, UTC.** The epoch day is `completed_at / 86400000`, shifted by `+ 3` because day 0 was a Thursday. There is no local time zone or DST handling. Sessions finished before 1970 fall in no bucket. `getVolumeByWeek`, `getTrainingByWeek` and the domain's `TrainingWeek` each state this rule, and `TrainingWeekParityTest` holds them together.
- **Day ranges are half-open**, `[startEpochDay, endEpochDayExclusive)`. A range that ends mid-week returns partial buckets, so `VolumeTrendUseCase` snaps its period to Mondays.
- **Consistency counts days, not sessions**: `COUNT(DISTINCT completed_at / 86400000)`, beside the raw count.
- **"Has the user ever trained?" is `hasFinishedSession`.** An empty window cannot tell a new user from one who stopped. `VolumeTrend` and `ConsistencyTrend` carry it as `hasEverTrained`.
- **Muscle attribution is per link.** `getVolumeByMuscleGroup` credits `total_volume` to every linked group. `weighted_volume` gives 100% to a primary link and 50% to a secondary one, truncating each set before summing. The result sums to more than was lifted: compare a muscle with itself over time, never as a share of a whole.
- **`MuscleVolumeCalculator` applies the same rule in memory.** `MuscleVolumeParityTest` holds the two together.

## Hot paths and their indexes

| Query | Depends on |
| --- | --- |
| `WorkoutSessionDao.getActive` | `workout_session(is_in_progress)`, `(last_active_at)` |
| `WorkoutSessionDao.getAll` / `getHeadings` / `getClosedStart` | `workout_session(created_at)` |
| `WorkoutSetDao.getVolumeByWeek` / `getVolumeByMuscleGroup` / `getTrainedExercises` / `countSetsByExercise` | The [training rollup](#the-training-rollup); `workout_session(completed_at)` for the days it does not hold |
| `WorkoutSetDao.getVolumeIn` | `workout_session(completed_at)`, then `session_exercise(session_id)`, `workout_set(session_exercise_id)` |
| `WorkoutSessionDao.getTrainingByWeek` / `getTrainingMillis` | The training rollup, as above |
| `WorkoutSessionDao.countFinishedBy` / `countFinishedIn` | `workout_session(completed_at, is_in_progress, health_connect_id)`, with no row read, and `countFinishedBy` stops at the count it is asked for. Without the `+` on `health_connect_id` SQLite prefers its own index, which is NULL for nearly every session |
| `WorkoutSessionDao.hasFinishedSession` | `workout_session(is_in_progress)` |
| `WorkoutSessionDao.getStartedSince` / `hasClosedSession`, `countClosed` / `getLastStartByTemplate` | `workout_session(created_at)` / `workout_session(is_in_progress)` / `workout_session(template_id, created_at)`, one seek per template |
| `WorkoutSetDao.getAttemptsByExercise` | `session_exercise(exercise_id)` for the attempts, `(session_id)` for each top set, `workout_set(session_exercise_id)`, **and its query shape**, below |
| `PersonalRecordDao.getByExercise` | `personal_record(exercise_id, pr_type, achieved_at)`, then a sort of the rows returned |
| `PersonalRecordDao.getHeadlineRecords` | `personal_record(exercise_id, pr_type, achieved_at)`, **and its query shape**, below |
| `WorkoutSetDao.getPreviousSetsForSession` / `getRecentSetsByExercise` | `workout_session(created_at)`, `session_exercise(session_id)`, `workout_set(session_exercise_id)`; `session_exercise(exercise_id)` for an exercise not in the latest 200 sessions |
| `PersonalRecordDao.getBySession` | `session_exercise(session_id)`, `workout_set(session_exercise_id)`, `personal_record(workout_set_id)` |
| `PersonalRecordDao.observeSessionIdsWithRecords` / `WorkoutSetDao.getTotalsBySession` | `session_exercise(session_id)`, `workout_set(session_exercise_id)`, and `personal_record(workout_set_id)` for the first; the sessions shown only |
| `PersonalRecordDao.getRecordsPage` / `observeLastFinishedSessionId` | `personal_record(achieved_at)` for the page, `(exercise_id, pr_type, achieved_at)` for the improvement, `workout_session(completed_at)` for the latest session, **and its query shape**, below |
| `PersonalRecordDao.observeRecordedExerciseNames` | `personal_record(exercise_id, pr_type, achieved_at)`, one lookup per exercise |
| `ExerciseDao.getAllMuscleGroupLinks` | `exercise_muscle_group(exercise_id, muscle_group_id)` (the composite primary key) |
| `BodyMeasurementDao.getAll` / `getMeasuredBetween` | `body_measurement(created_at)` |
| `ProgressPhotoDao.getAll` | `progress_photo(taken_at)`, with the rowid serving the `id DESC` tie-break |
| `CollectedItemDao.observeUnhatched` | `collected_item(collectible_id, acquired_at)`, then `pet(hatched_from_item_id)` per egg |
| `PantryDao.observeStock` | `collected_item(collectible_id, acquired_at)` per food and the `pet_feed` primary key per drop, then one lookup in `workout_session` and `food_seen` per food |
| `WorkoutSessionDao.getFinishedStartedBetween` | `workout_session(created_at)` |
| `WorkoutSessionDao.countToShare` / `getToShare` | `workout_session(created_at)`; `getToShare` is a keyset page of 25, newest first, not an `OFFSET` |
| `BodyMeasurementDao.countToShare` / `getToShare` | `body_measurement(created_at)`, the same way |
| `WorkoutSessionDao.getPerformedExercises` | `session_exercise(session_id)`, `workout_set(session_exercise_id)`, the `exercise` primary key |
| `WorkoutSetDao.getPerformedSetsOfSession` | the same, for one session: read by the Health Connect sync when sets are shared |
| `WorkoutSetDao.getCardioSetsOfSession` | `session_exercise(session_id)`, `workout_set(session_exercise_id)`: read by the Health Connect sync on every write of a finished session |
| `DeleteSessionUseCase` (several `SessionDeletionDao` queries, one of them reading the sets to replay, 1,000 sessions at a time) | `personal_record(exercise_id, pr_type, achieved_at)` and the `workout_set`, `session_exercise` and `workout_session` primary keys; the later sets through `workout_session(completed_at)`, `session_exercise(session_id)` and `workout_set(session_exercise_id)`. Only exercises the deleted session holds a record of are replayed, each up to the next record of every kind that beats all those before it |

`LargeHistoryBenchmarkTest` seeds a power-user history (10k sessions, 30k session exercises, 120k sets, 10k personal records) and holds each of these under 500 ms. The session delete has its own budget (`DELETE_OLDEST_BUDGET_MS`, at 1,000 sessions). The test scales its budgets by a timed piece of SQLite work, so they hold on a slow runner, and gives each query three attempts. It catches a dropped index, not a micro-regression.

`make benchmark-history` measures instead of guarding: the median, least and greatest time of every operation over the history, at both scales on a database file, beside the floors to read them against.

- **A range on `workout_session.completed_at` is read as `+s.is_in_progress = 0`.** Nearly every session is finished, but without the `+` SQLite prefers that index and scans them all: recomputing a week took 2 ms instead of 0.2 ms.
- **`workout_set.is_completed` has no index, and must not get one.** Nearly every row matches, but without statistics SQLite prefers it to `session_exercise_id` and reads every completed set on the device. With it, `getVolumeIn` over a month took 20 ms instead of under 1 ms, and an import slowed as the history grew.
- **`getRecordsPage` cuts the page before it joins.** A derived table filters, orders and limits `personal_record` alone, then a correlated subquery finds the best record before each row. The `LAG` version sorts the whole table for every page: 22-28 ms against 1-5 ms.
- **`getAttemptsByExercise` looks each top set up through its session.** Without the `+` on `cse.exercise_id`, SQLite reads every slot of the exercise once per attempt, which is quadratic: 311 ms against 10 ms over 1,500 attempts. `QueryPlanTest` fails if it does.
- **`getHeadlineRecords` seeks.** It steps from one recorded exercise to the next and asks for the best of each kind in rank order until one answers, reading the records of that kind only: under 1 ms, against 3 ms sorting every record of every exercise. `QueryPlanTest` holds each kind to its own seek.

## The in-progress session draft

A workout in progress has a **draft** outside the database: `ActiveSession`, encoded by `ActiveSessionFormat` as one JSON document, so that a process kill does not cost the user their place.

- **It overlaps the rows.** Sets are in `workout_set` either way. The draft adds what no column holds: half-typed sets, paused time, how far the clock was set back during it, and the rest countdown. An entry with an id names its row, so a restore updates it; a null id exists only in the draft.
- **`currentExerciseIndex` is the exercise the running rest belongs to**, and `null` otherwise, including for a rest opened from the session clock.
- **`ActiveExercise.supersetGroup`** mirrors the column, because `ActiveSession.isRestDueAfter` reads it on every logged set.
- **An unreadable draft is no draft**: `InProgressSessionRepository.load()` returns `null`.
- **The document carries its own version**, outside the session object, and another version is refused. A new field with a default needs no bump.
- **A running rest is stored as an absolute wall-clock deadline** in epoch milliseconds UTC, a paused one as its remainder (`RestTimerSnapshot`). `elapsedRealtime()` resets on reboot, so it cannot be persisted. Pausing the session does not pause the rest.
- **`ActiveSessionViewModel` is the only writer**, after every change. It leaves a draft for another session alone. `FinishSessionUseCase` and `DiscardSessionUseCase` clear it.
- **`save` is atomic.** `InProgressSessionRepositoryImpl` writes `in-progress-session.json` in `filesDir` through `AtomicDocument`: a `.tmp` sibling, `FileDescriptor.sync()`, then `ATOMIC_MOVE`, with writers serialised on a mutex. A leftover `.tmp` is harmless.

A rest that ran out while the process was dead is restored as `Finished` without ringing. Ringing at the deadline is `BackgroundRestTimer`'s job, through an exact alarm.

## The unpaid session

Closing a workout out and paying its rewards are two transactions. `FinishSessionUseCase` stores the session's id and `created_at` through `PendingRewardsRepository` before the first, and clears them once the second is done and the session is queued for Health Connect. `MainViewModel` runs `CatchUpRewardsUseCase` at every launch: it pays a session still stored there, as of its own `completed_at`. The claim tables keep a session from being paid twice.

## The half-built template draft

`TemplateDraft`, encoded by `TemplateDraftFormat` and written by `TemplateDraftRepositoryImpl` to `template-draft.json` in `filesDir`, through the same `AtomicDocument`.

- **Until SAVE, the plan exists nowhere else**: `UpdateTemplateUseCase` writes a template whole. The plan lives here and not in saved state, which a swipe out of Recents loses. The editor's dialogs and picker request are in its `SavedStateHandle`.
- **It is one slot.** `TemplateDraft.templateId` says which template (`0` for a new one), and an editor opened on another takes the slot. It is cleared when the editor is clean, by a wipe and by an import.
- **Figures are the typed text, with their unit**: `TemplateDraftSet.weight` is a `String` and `TemplateDraft.unitSystem` travels with it. Parsing happens on SAVE, except for a figure whose text still equals `shownWeight` or `shownDistance`, which is saved as `storedWeight` or `storedDistance`.
- **Keys are saved too.** Unsaved lines have negative keys counting down from -1, and sets count up from 1. Restoring moves both counters past what the draft holds.

## Saved instance state, and where it stops

Saved instance state survives a process kill, and is lost with the task: a swipe out of Recents, a reboot, a long absence.

| The state is… | Where it goes |
| --- | --- |
| transient UI owned by a composable: a scroll offset, an expanded section, a dialog's text field | `rememberSaveable` |
| a ViewModel's own: a search box, a tab, a filter, an open dialog, a half-typed form | `SavedStateHandle`, through `savedScreenState` in `:core:ui` |
| something the user would call **their work** | a repository, like the two drafts above |

- **`savedScreenState` is the one mechanism**: `savedStateHandle.savedScreenState(viewModelScope) { ScreenState() }` in place of a `MutableStateFlow`. The state class is `@Serializable` and stored as a JSON string, so a JVM test can drive a restoration (`SavedScreenStateTest`).
- **Always `@Transient`**: a write in flight, a one-shot message, a permission request.
- **Never saved**: rows a query can read again. The size limit is on the whole task's saved state, and passing it throws `TransactionTooLargeException`.
- **A restored state has to reach the first frame.** Where `uiState` is a `combine(...).stateIn(...)`, build its `initialValue` from the restored state.

## The user preferences store

The user's settings are `UserPreferences` in `:core:domain`, held in a **Preferences DataStore** at `user-preferences.preferences_pb` by `UserPreferencesRepositoryImpl`.

| Key | Type | Default |
| --- | --- | --- |
| `unit_system` | `UnitSystem` name | `METRIC` |
| `theme` | `ThemePreference` name | `SYSTEM` |
| `default_rest_duration_seconds` | int64 seconds, 1 to 86 400 | 180 |
| `bar_weight_milligrams` | int64 milligrams, 1 to 10 000 000 000 | 20 000 000 (a 20 kg Olympic bar) |
| `plate_inventory_milligrams` | string, `<weight>x<pairs>` entries joined by `;` (`20000000x2;10000000x2`) | absent: the standard rack for `unit_system` |
| `training_goal` | `TrainingGoal` name | `STRENGTH` |
| `fitness_level` | `FitnessLevel` name | `BEGINNER` |
| `custom_rep_range_min`, `custom_rep_range_max` | int32 reps, both ends inclusive | absent: `8` and `12`. One without the other reads as absent |
| `custom_increment_milligrams` | int64 milligrams, 1 to 10 000 000 000 | absent: twice the smallest plate on the user's rack |
| `one_rep_max_formula` | `OneRepMaxFormula` name | `EPLEY` |
| `warmup_suggestions` | bool | `true` |
| `auto_open_rest_timer` | bool | `true` |
| `weekly_workout_goal` | int32 sessions, 1 to 7 | 4 |
| `onboarding_completed` | bool | `false` |
| `notifications_<kind>` | bool, one key per `NotificationKind` | `true` for `rest_timer`, `false` for the rest |
| `notification_permission_requested` | bool | `false` |
| `reminder_days_iso` | string, ISO day numbers comma-separated | `1,3,5` (Monday, Wednesday, Friday) |
| `reminder_time_minutes` | int32 minutes after midnight | 1080 (18:00) |
| `health_connect_sets_consent` | bool, read through `HealthConnectSetsConsent` | `false`; not part of `UserPreferences` or the export |

- **Key names and enum names are a persisted format.** Renaming one silently resets the setting on every install. `UserPreferencesTest` pins the enum names.
- **Units are canonical.** `unit_system` only decides how a number is drawn.
- **A read never throws.** An absent key, an unknown enum name, a value out of range and an unreadable store all give the default. Writes reject a bad value with `require`.
- **`observe()` gives every new collector the current value at once**, then re-emits on change: conflated, and silent when nothing changed.
- **The rest duration is whole seconds.** A finer value is truncated, and one that truncates to zero is rejected.

**The settings are part of the export**, under `preferences`, and restored last. See [export-schema.md](export-schema.md).

## The auto-backup schedule store

`AutoBackupSchedule`, in a **second Preferences DataStore** at `no_backup/datastore/auto-backup.preferences_pb`, implemented by `AutoBackupRepositoryImpl`.

| Key | Type | Default |
| --- | --- | --- |
| `auto_backup_enabled` | bool | `false` |
| `auto_backup_last_success_at` | int64 epoch millis UTC | absent: never run |
| `auto_backup_last_failure_at` | int64 epoch millis UTC | absent: the last run did not fail |
| `auto_backup_last_restorable` | bool | absent: a restore can read the last file |

- **It describes this device, so it is in neither the export nor Android's own backup.** Restored elsewhere, it would show a toggle that is on with no work enqueued. "Delete all data" keeps the toggle and the work, and forgets the rest (`AutoBackupRepository.forgetRuns`).
- **A success clears the failure; a failure keeps the success**, and the screen shows both.
- **The worker calls `read()`, never `observe()`.** `observe()` falls back to "off" when the store is unreadable, which the worker would take for a week correctly skipped. `read()` throws `IOException`, so the run is retried. Screens must not call it.
- A timestamp at or before the epoch reads as "never".

**The files** are `titan-auto-<yyyy-MM-dd>.json` beside the manual `titan-backup-<yyyy-MM-dd-HHmm>.json` in [`backups/`](#where-the-backup-files-live):

- A retried run overwrites its own file, because the stamp is to the day.
- Retention runs only as part of a backup, once the new file is synced and renamed into place. It keeps three automatic files, the one just written and the latest-dated others, where a date after the new file's, left by a wrong clock, counts as the oldest. When all three are too large to restore, it also keeps the newest one that is not. It deletes stray `titan-auto-<yyyy-MM-dd>.json.tmp`, and never touches a file with any other name.
- Turning the schedule off keeps the files already written.
- "Delete all data" empties `backups/` under both roots (`AutoBackupFiles.everyDirectoryToWipe`). It spans several stores, so it marks itself as under way: if the process dies during it, `MainViewModel` runs it again at the next launch, before showing anything (`LocalDataRepository.finishInterruptedDelete`).
- An uninstall deletes the directory, and the backup screen says so.

## The Health Connect version store

One key, `health_connect_last_version` (int64), in a **third Preferences DataStore** at `no_backup/datastore/health-connect-versions.preferences_pb`, implemented by `DataStoreHealthConnectVersions` behind `HealthConnectVersions`.

- **Health Connect ignores a write whose version is not higher**, and versions come from the clock, which can be set back. Each sync pass takes a version above every one handed out before, and the store has it on disk before the write goes out.
- **One sequence serves every record**, and a body pass writes all its figures under one version.
- **It describes this phone**, so it is in neither the export nor Android's own backup. "Delete all data" keeps it. If lost, it starts again from the clock.

## Where the backup files live

Every backup file is in one `backups/` directory, which only `BackupDirectory` (`AppBackupDirectory` in `:core:data`) locates.

| Android | Root | Why |
| --- | --- | --- |
| 8 to 10 (API 26-29) | `filesDir` | There, other apps with the storage permission can read and write the external files directory |
| 11 and later | `getExternalFilesDir(null)`, or `filesDir` when there is no external volume | The platform scopes the directory to the app, and it stays reachable over USB |

- **Below Android 11 a backup leaves the app only through it**: "Save a copy…" and "Share" (the `FileProvider`, whose `file_paths.xml` declares `backups/` under both roots) act on the export the screen has just written. An automatic backup there cannot be taken off the phone.
- **Files under the other root are moved on first use**, once per process. The first `resolve()` moves every finished `titan-*.json`, keeps the copy already in place on a name clash, deletes `titan-*.json.tmp`, and removes the old directory if empty. A file larger than `ExportFormat.MAX_DOCUMENT_BYTES` stays where it is. A failed move is retried by the next process and never fails the caller. Across filesystems the move is a copy to a synced `.tmp` sibling, a rename, then the delete.

## Progress photos

A progress photo is an image file and a `progress_photo` row naming it.

- **Where**: `files/photos/<uuid>.jpg`, internal storage on every Android version (`ProgressPhotoFiles`). The row holds the file's *name*, never a path.
- **What**: `PhotoEncoder` re-encodes the picture as an upright JPEG, at most 2048 px on its longer side, with **no metadata**. The time it was taken becomes `taken_at`; an imported photo keeps the time its source declared.
- **Linked to measurements by date**, with no foreign key, because a restore renumbers `body_measurement`.
- **Never exported**: `progress_photo` is absent from `BackupTable` and listed in `ExportSchemaTest.NOT_EXPORTED`. Android's own backup excludes the files too.
- **A restore leaves them alone.** "Delete all data" removes the rows and the files, and its confirmation counts them (`DataFootprint.progressPhotos`).
- **The file is written first, then the row** (`ProgressPhotoRepositoryImpl`), so a crash never leaves a row with no image.

## Android's own backup

`android:allowBackup` stays `true`, and two rule files exclude everything durable the app writes. **The training history leaves this phone only in an export file the user asked for**, which is what the settings and export screens promise.

| File | Read by | Covers |
| --- | --- | --- |
| `app/src/main/res/xml/data_extraction_rules.xml` | Android 12+ (`android:dataExtractionRules`) | cloud backup and device-to-device transfer, configured separately and excluded identically |
| `app/src/main/res/xml/backup_rules.xml` | Android 11 and below (`android:fullBackupContent`) | the one channel those versions have |

| What | Where | Rule |
| --- | --- | --- |
| The database and its journal sidecars | `databases/titan.db`, `-wal`, `-shm`, `-journal` | excluded by name: a database restored without its matching sidecar is corrupt |
| The settings store | `files/datastore/user-preferences.preferences_pb` | the `datastore` directory is excluded |
| The in-progress draft and its scratch file | `files/in-progress-session.json`, `.json.tmp` | excluded by name |
| The half-built template draft and its scratch file | `files/template-draft.json`, `.json.tmp` | excluded by name |
| Exported and automatic backups | `backups/`, under `files/` or the external files directory | the directory is excluded in both domains |
| Progress photos | `files/photos/` | the directory is excluded |
| The auto-backup schedule, the Health Connect versions | `no_backup/datastore/` | none needed: the platform exempts `no_backup/` |
| The session whose rewards are unpaid | `no_backup/pending-rewards` | none needed |
| The mark of a "Delete all data" under way | `no_backup/wipe-under-way` | none needed |
| When the next reminder is due | `no_backup/armed-reminder` | none needed |

- **Anything new the app persists goes in both files.** Nothing fails the build if it is missing from them. Add its path to `BackupRulesTest`, which asserts that the two lists are identical and cover the paths the code writes, read from the production constants.
- **A platform restore cannot be declined**: it lands before first launch, with no prompt.

To verify on a device signed in to a Google account: log a session, run `adb shell bmgr backupnow app.titan.gym`, uninstall, reinstall, and confirm the app opens at onboarding with nothing logged. `adb shell dumpsys backup` shows the app registered with the excluded files absent from its backup set.

## Implications for backup and import/export

The format is specified in [export-schema.md](export-schema.md). What the schema asks of it:

- The envelope carries the schema version. An import refuses or up-converts a version it does not know: Room's migrations only upgrade a database file.
- Units and timestamps are written as stored. Conversion is the UI's concern.
- Restore through Room, row by row. Replacing the database file is safe only for a version the app can migrate.
- The backup import **preserves** values outside the domain's rules and refuses only what SQLite would refuse, plus [the ranges the format defines](export-schema.md#the-ranges-a-value-must-be-in).

**Matching on natural keys and remapping ids is a rule for a merge.** The backup restore replaces everything, so it keeps the file's ids and does not replay the seed. The import from another app is a merge.

### Importing from another app

`ImportHistoryUseCase`, over a per-app `HistoryParser`:

- **It merges.** The file's workouts, templates and measurements are added beside the user's own. An `ImportedHistory` carries no ids, and exercises are matched by name, type and equipment (`ExerciseMatcher`).
- **It applies the logging rules.** `ImportPlanner` runs `SetValidator`, `BodyMeasurementValidator` and `SessionEffortValidator`, numbers sets densely, repairs supersets with `Supersets.tear`, and refuses timestamps before 1970 or after now. An invalid rest, heart rate, effort or cardio figure is left out and its set or workout kept. The report counts everything left out.
- **A duplicate starts, or was measured, at the same millisecond** as one already on the device, so importing a file twice is harmless. A session imported from Health Connect has no sets, so a workout from the file replaces it.
- **Records are derived, never imported.** Each workout is replayed through `SessionCompletionPipeline` in finishing order. Records of sessions finished after the oldest imported one are deleted and derived again (`HistoryImportRepository.forgetRecordsOfSessionsFinishedFrom`). Their claims and the streak's `last_counted_at` stay, so imported weeks older than the last counted session do not join the streak.
- **It is one transaction**, writes and replay together, under `BackupLock` and then `SessionLifecycleLock`.
- **It runs in a foreground worker.** `ImportViewModel` hands a `HistoryImportRequest` to `HistoryImportRunner`, one unique WorkManager work (`history-import`) running `HistoryImportWorker` as a `dataSync` service. The screen reads everything back from WorkManager: the request from the tags, the phase from the progress, the report from the output (`HistoryImportWork`). The app's own stores hold nothing about it.
- **An interrupted import is offered again, never resumed.** The worker refuses any attempt but the first, and a `RUNNING` record with no worker in this process also reads as interrupted. The file's read grant is persistable for that, and released when the outcome is dismissed.
- **Photos are stored after the transaction commits**, one at a time through `ProgressPhotoRepository`. One that fails is counted (`photosFailed`). A photo already on the device is recognised by `taken_at`, which is why that is the time the source declared.
- **Templates**: the defaults are not replayed. An imported template with a name already taken gets a numbered one, unless it plans the same exercises, in which case it is a duplicate.

Each source has one parser in `importer/<source>/`, whose class doc lists the layouts it reads: `StrongParser`, `HevyParser`, `FitNotesParser`, `JefitParser`, `FitbodParser`, `StrongLiftsParser`, and `PlainCsvParser` for [Titan's own format](import-csv.md). FitNotes' SQLite backup is answered with `NotRecognised`, because `:core:domain` has no SQLite reader. Writing one:

- One parser reads every file and every layout a source has exported.
- A source with no workout id groups rows by the instant they carry.
- Shared reading is in `importer/`: `CsvReader`, `CsvHeader`, `CsvSections`, `RecordReading` (broken CSV becomes `Malformed`, and the set limit stops a parse), `SourceValues` (numbers, times, dates), the `Source*Unit` enums, `WeightFigure`, and `SuffixedExerciseNames` with `SUFFIXED_CATALOGUE_NAMES`.
- `importer/csv/` holds `readCsv`, which picks a `CsvLayout` from the header (`OnePass`, or `DatedRows` when every date must be seen before a row can be read), and `UnitColumn`, `SetColumns` and `SetRowReading`.
- Year-last dates are read in the order the file's own dates prove (`dayMonthOrder`), never guessed. A source that records only the day starts its workouts at noon (`localDateAtNoon`), the same instant on every import.
- Tests extend `HistoryParserContract`: other formats are not recognised, an empty file is an empty history, and a re-import is a duplicate. A table of catalogue names is tested against `exercises.sql` (`ImporterFixtures.catalogue`).
