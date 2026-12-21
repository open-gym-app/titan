# Demo dataset

Five months of a made-up lifter's training, as the JSON export a phone writes from Backup &
restore (docs/export-schema.md). The store listing's screenshots are taken from it.

The exports are generated, not committed. `titan-demo.sha256` holds their checksums.

| File | What it is |
| --- | --- |
| `titan-demo-en-US.json` | The history, as an English phone would have exported it |
| `titan-demo-fr-FR.json`, `-es-ES`, `-pt-BR` | The same history from a French, Spanish or Brazilian Portuguese phone, with the default templates named in that language |

## The lifter

- An intermediate on a push/pull/legs split, three evenings a week from May to the end of
  September 2026, with the weekly workout goal set to three.
- 60 sessions from the default templates. About one planned day in ten is missed, so the streak
  breaks now and then, and a protection saves it once.
- A weekly weigh-in, drifting down by a couple of kilograms.
- Loads and reps follow the app's own next-target line, with the odd rep missed. Personal records,
  XP, quests, achievements, loot and calories come from the real post-session cascade.
- The sessions of the last thirty days also hold an average and a highest heart rate.

The last session is a push day on Monday 28 September. "Now", for everything generated from the
dataset, is Wednesday 30 September, 17:40 UTC.

## Regenerating

```sh
make demo-data            # generate the four exports and update their checksums
make store-screenshots    # the same, then re-capture fastlane/metadata/android/*/images/phoneScreenshots/
```

Both run as Robolectric tests over the real app in `:app` (`app/src/test/.../store/`):

- `DemoDatasetTest` builds the history on a fresh database for each locale (`DemoHistory`) and
  exports it. On every `make test` it checks that each export matches its committed checksum and
  restores through the real import. It fails when a change to the schema, the seed, the default
  templates or the post-session cascade changes the export.
- `StoreScreenshotTest` restores each export, pins the app's clock to the demo's "now", drives the
  app to six screens and writes them at 1080 × 1920, without alpha. It runs only through `make`.

When the checksums change, commit them together with the new screenshots. To see what changed,
run `make demo-data` on both commits and compare the files.

## Restoring it on a phone

Run `make demo-data`, copy a file to the device and pick it in Settings › Backup & restore ›
Restore. The restore **replaces everything on the phone**. Set the device's date to 30 September
2026 first, or every dated screen will measure from the real date.
