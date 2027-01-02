# Invariant proofs

Properties the code relies on without stating them, each proven and checked against the Kotlin code.

## Layout

```
_proofs/<domain>/invariants.tsv     one line per invariant and function
_proofs/<domain>/<id>/Proof.lean    Lean 4 proof about a model of the code
_proofs/<domain>/<id>/README.md     written proof, when it depends on coroutines, SQL, files or a library
_proofs/<domain>/<id>/*Proof.kt     Kotlin check: runs the code, fails when it breaks the invariant
```

The `proof` column of the index is `lean` or `written`, for an invariant with a `Proof.lean` or a `README.md`. The KDoc of a proven function ends with ``Proof: `<domain>/<id>`.``

A Lean proof covers any input, but of a model: the file states it with its assumptions. The Kotlin check covers the code itself, for the enumerated or random inputs it tries.

## Commands

```sh
make proofs                                # all of the below
make proofs-kotlin                         # Kotlin checks
make proofs-lean                           # references and Lean proofs, downloads Lean on first use (Linux x86_64)
_proofs/proofs.py refs                     # references only
_proofs/proofs.py kotlin _proofs/reminders # Kotlin checks of a domain or an invariant
```

`proofs.py kotlin` compiles each check into the tests of the module its first line names (`// proof:target <module directory>`), so it reaches internal code and the test fixtures. `./gradlew test` and detekt do not see the checks.

## Changing a proven function

Run `make proofs-kotlin`. When the behavior the proof describes changed, adapt the model or the written proof too: a Kotlin check only covers the inputs it tries.

## Adding an invariant

1. Add a line per function to the `invariants.tsv` of the domain, and the `Proof:` line to the KDoc of each function.
2. Prove it in a directory named after its ID, in `Proof.lean`, or in `README.md` when a model would assume what matters.
3. Add a `*Proof.kt` there, and make sure it fails when the code is broken.

## Not covered

- Plate racks whose sizes share too small a step for the search table (over 65536 cells): the loading fits the rack and the target, but may not be the heaviest one. The settings only offer sizes that fit the table.
- `OneRepMaxCalculator`: under Brzycki the estimate falls from 36 to 37 reps, where it changes formula, so more reps do not always mean a higher estimate.
- `PersonalRecordDao.insertIfBetter` compares with the latest record, not the best one. They differ when sets are judged out of the order they were done in.
- Exports have no size limit, imports do (`ExportFormat.MAX_DOCUMENT_BYTES`), so a large enough export cannot be restored.
- Migrations, backup and mapper round trips, and enum names: covered by the module tests on real data, not proven for every input.
- The order `BackupLock` and `SessionLifecycleLock` are taken in: nothing here checks it for every caller.
- `PhotoEncoder`, notifications, WorkManager, Health Connect and Compose screens: their behavior is the platform's.
