# The rollup is what the history adds up to

## Statement

After every committed transaction, for every week `w` the rollup holds (`WeekSpans.FIRST_WEEK until END_WEEK`):

- `training_week` has the row that aggregating the sessions finished in `w` gives, or none without such a session;
- `exercise_span` has, for `w` and each block above it, the rows that aggregating the completed sets of those sessions by exercise gives.

So each query of `WorkoutSetDao` and `WorkoutSessionDao` that reads the rollup returns what reading the sets would.

## Assumptions

- SQLite fires an `AFTER` trigger for every row a statement changes, foreign key actions included, in the statement's transaction. A row deleted by a `REPLACE` conflict fires none: no writer of the three history tables uses it.
- A deleted session is gone before the triggers of its cascaded rows look it up, and a cascaded set's exercise before the set's.
- Volumes add up exactly below 2^53, as `TOTAL` does everywhere else.

## Proof

Call a week *right* when its rows are as stated. Recomputing (`training_week_refreshed`) deletes the rows of a week and inserts the aggregate of the raw rows, then does the same for its block of 16 weeks from the 16 weeks, and for its block of 256 from the 16 blocks. Aggregating is a sum, a count or a maximum, which can be taken in parts, so a recomputed week is right, and its blocks are if the other weeks were.

1. The aggregates of `w` read `is_in_progress`, `completed_at`, `created_at` and `id` of a session, `id`, `session_id` and `exercise_id` of its exercises, and `session_exercise_id`, `weight`, `reps`, `is_completed` and `set_type` of its sets. The `AFTER UPDATE OF` lists and their `WHEN` name exactly those, so any other update leaves every week right.
2. A session inserted, deleted or updated can change only the week it is in and the week it was in. Both are recomputed. Its rows deleted with it look up a session that is gone and do nothing, which the session's own trigger makes up for: it runs after them.
3. An exercise or a set changes only the week of its session, before and after. Both are recomputed, unless the session is not finished, and then it is in no week. An exercise deleted takes its sets with it, and its own trigger recomputes the week after them.
4. `withRollupDeferred` drops the triggers, and recomputes every week from the raw rows before it creates them again, in one transaction. If it fails, the triggers and the rows are both rolled back.
5. `withRollupPostponed` keeps the triggers of 1 to 3 and only replaces what a recomputation does: it notes the week. By 1 to 3 every week the block changed is noted, so the others are still right, and their blocks need only the noted ones. It then recomputes the noted weeks, or all of them, in the same transaction. If it fails, the noting trigger, its table and the rows are all rolled back.
6. `MIGRATION_4_5` computes every week, and a new database has none.

By induction over the transactions, every week is right after each. The queries add up disjoint spans that hold each week once (`stats/spans-tile-the-weeks`), and read the raw rows for the rest. ∎

## Check

`RollupProof` makes random writes of every kind, through the DAOs and in raw SQL, and compares the kept rollup with one computed from nothing after each, and after batches of them under `withRollupPostponed`. `HistoryImportCascadeTest` does so after a real import. `ReferenceQueryTest` compares every query with the one it replaced.
