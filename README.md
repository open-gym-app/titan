<p align="center">
  <a href="https://open-gym-app.github.io">
    <img src="fastlane/metadata/android/en-US/images/featureGraphic.png" alt="Titan" width="640" />
  </a>
</p>

<h1 align="center">Titan</h1>

<p align="center">
  A workout tracker for Android that runs entirely on your phone.<br />
  No account, no ads, no internet permission.
</p>

<p align="center">
  <a href="https://github.com/open-gym-app/titan/actions/workflows/ci.yml"><img src="https://github.com/open-gym-app/titan/actions/workflows/ci.yml/badge.svg?branch=main" alt="CI status" /></a>
  <a href="https://github.com/open-gym-app/titan/releases"><img src="https://img.shields.io/github/v/release/open-gym-app/titan?include_prereleases&label=release" alt="Latest release" /></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white" alt="Android 8.0 or later" />
  <a href="LICENSE"><img src="https://img.shields.io/github/license/open-gym-app/titan" alt="GPL-3.0 licence" /></a>
</p>

<p align="center">
  <a href="#install">Install</a> &nbsp;&bull;&nbsp;
  <a href="#features">Features</a> &nbsp;&bull;&nbsp;
  <a href="#build-from-source">Build</a> &nbsp;&bull;&nbsp;
  <a href="#documentation">Documentation</a> &nbsp;&bull;&nbsp;
  <a href="#contributing">Contributing</a>
</p>

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1_home.png" alt="Home: level, training week and quests" height="380" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2_active_session.png" alt="A running workout with a target for the next set" height="380" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4_exercise_progression.png" alt="Barbell squat progression: estimated one-rep max and volume per session" height="380" />
  <img src="feature/titan/src/test/screenshots/com.titan.feature.titan.inventory.InventoryPreviewsKt.InventoryBackdropsPreview.Inventory,_backdrops_W390dp_H900dp.png" alt="A titan in its gear above the inventory of backdrops" height="380" />
</p>

## Install

Titan has no stable release yet. Pre-release APKs, each with a SHA-256 checksum, are on the
[releases page](https://github.com/open-gym-app/titan/releases). The Google Play version is in closed
beta, and [F-Droid](https://github.com/open-gym-app/titan/issues/210) is planned.

The features below are those of the `main` branch. The latest APK can be behind it; to get all of them,
[build from source](#build-from-source).

## Features

### Train

- **Log sets** by weight, reps and RPE, or by time and distance, with supersets, a background rest timer and a plate calculator.
- **Start from a template**: 17 are included, and you can edit them or write your own.
- **Get a target for every set**, based on your history, goal and experience, plus a suggested warm-up and cool-down. Nothing is logged until you accept it.
- **Search more than 800 exercises**, with instructions and the muscles each one works, or add your own.
- **Set reminders** for the days and time you train.

### Follow your progress

- **Records and charts**: personal records, estimated one-rep max and progression for every exercise.
- **Stats and calendar**: volume, frequency and time trained, from the last 7 days to all time.
- **Body tracking**: weight, body fat, measurements and progress photos.
- **XP, levels, quests and achievements**, all earned by training.
- **Your titan**: a companion hatched from an egg. Workouts drop its food and unlock its gear and places to live.

### Own your data

- **Offline**: Titan does not request Android's `INTERNET` permission, so it cannot open a network connection. It has no analytics or crash reporting. See the [privacy policy](release/PRIVACY.md).
- **Backup**: export everything except progress photos to one JSON file and restore it on any device, or turn on a weekly automatic backup.
- **Import** from Strong, Hevy, FitNotes, JEFIT, Fitbod and StrongLifts, or from a spreadsheet in [Titan's CSV format](docs/import-csv.md). Imports add to your history and never replace it.
- **Health Connect**, off by default: share workouts (with their sets, if you agree to it), weight and body fat with other apps, and read theirs, including calories and heart rate from a watch.

Titan has light and dark themes and metric and imperial units, and is available in English, French,
Spanish and Portuguese. It is checked against [TalkBack and large fonts](docs/ACCESSIBILITY.md).

### Planned

- [Template and challenge marketplace](https://github.com/open-gym-app/titan/issues/52)
- [Gym map](https://github.com/open-gym-app/titan/issues/50)
- [iOS support](https://github.com/open-gym-app/titan/issues/162)

## Build from source

You need JDK 17 and the Android SDK with platform 37. Android Studio can install both.

```sh
git clone https://github.com/open-gym-app/titan.git
cd titan
./gradlew installDebug    # build and install on a connected device
```

To build the APK without a device, run `./gradlew assembleDebug`. It is written to `app/build/outputs/apk/debug/`.

| Command | What it does |
| --- | --- |
| `make test` | Runs the unit tests and checks the UI against the reference screenshots |
| `make lint` | Runs detekt and Android lint |
| `./gradlew checkArchitecture` | Checks the dependencies between modules |
| `make screenshots` | Re-records the reference screenshots after a UI change |
| `make help` | Lists every other target |

## Project structure

Titan is written in Kotlin with Jetpack Compose, Room, Hilt and Coroutines.

| Module | Contents |
| --- | --- |
| `app` | Application, navigation and dependency wiring |
| `core/domain` | Models, use cases and repository interfaces, in pure Kotlin |
| `core/data` | Room database, repositories, Health Connect and the bundled exercise library |
| `core/ui` | Design system and shared components |
| `core/testing` | Shared screenshot and accessibility test support |
| `feature/*` | One module per area: `onboarding`, `home`, `session`, `history`, `progression`, `titan`, `settings` |
| `benchmark` | On-device benchmarks and the Baseline Profile generator |

## Documentation

The user guide and FAQ are at **[open-gym-app.github.io](https://open-gym-app.github.io/docs/intro)**.
The technical reference is in this repository:

| Document | Covers |
| --- | --- |
| [ARCHITECTURE.md](docs/ARCHITECTURE.md) | Modules, dependency rules, navigation and dependency injection |
| [PERSISTENCE.md](docs/PERSISTENCE.md) | Database schema, migrations and query performance |
| [ACCESSIBILITY.md](docs/ACCESSIBILITY.md) | Accessibility requirements and how they are checked |
| [TRANSLATION.md](docs/TRANSLATION.md) | Supported languages, glossary and translation checks |
| [export-schema.md](docs/export-schema.md) | Backup file format |
| [import-csv.md](docs/import-csv.md) | CSV import format, with example files |

## Contributing

Report bugs and suggest features in the [issues](https://github.com/open-gym-app/titan/issues/new/choose).
Read [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request, and
[TRANSLATION.md](docs/TRANSLATION.md) before changing a translation.

## Licence

Titan is licensed under the [GNU General Public License v3.0](LICENSE).

The exercise library and its images come from
[free-exercise-db](https://github.com/yuhonas/free-exercise-db). [NOTICE.md](NOTICE.md) lists the
third-party content bundled with the app.
