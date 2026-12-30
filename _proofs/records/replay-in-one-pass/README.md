# Replaying a stretch of sessions in one pass writes the records replaying them one by one does

## Statement

For the sessions finished in a stretch and a set of exercises, `PrDetectionUseCase.replay` over `getPerformedBetween` leaves `personal_record` with the rows, ids included, that detecting each session in turn, for those exercises, does.

## Assumptions

- `personal_record.id` is `AUTOINCREMENT`: a row inserted later has a greater id than any before it.
- Of two records of a kind achieved at the same moment, `getLatestByTypeOnce` answers with the greater id: it walks the index on `(exercise_id, achieved_at)` backwards, and SQLite orders equal keys by rowid.
- Nothing else writes while the delete's transaction runs.

## Proof

**Same candidates, in the same order.** Detecting a session takes its completed sets that are not warm-ups, in the order of position and set number, groups them by exercise in order of first appearance, and draws candidates from each group. `getPerformedBetween` reads those sets for all the sessions, ordered by session first, and groups them by session and exercise. The store reads the stretch in slices of finish time, which follow one another without overlap, and finish time is what the sets are ordered by first, so the slices end to end are the whole. A group's candidates depend only on the id, the figures and the completion time of its sets, the exercise's type and the formula, which are the same for every session.

**Same decisions.** Candidates are judged in that order against `latest`, which starts as `getLatestByTypeOnce` answers. It has to stay that answer after each decision:

- a rejected candidate changes nothing;
- an accepted one becomes the latest if it was achieved after the current one, or at the same moment, its id being greater. Otherwise the current one stays, as the query orders by `achieved_at` first.

The decision depends only on the candidate and the current record. An unreadable current row stays the current one until something achieved no earlier is accepted, as in the store.

**Same rows.** The accepted candidates are inserted in the order they were accepted, so they get the same ids. ∎

## Check

`ReplayProof` deletes sessions of random histories, with ties, sets achieved out of order and exercises of every type, with the use case and with the replay it replaced, and compares the whole table.
