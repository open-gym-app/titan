# Replaying a stretch of sessions in one pass writes the records replaying them one by one does

## Statement

For the sessions finished in a stretch and a set of exercises, `PrDetectionUseCase.replay` over `getPerformedBetween` leaves `personal_record` with the rows, ids included, that detecting each session in turn, for those exercises, does.

## Assumptions

- `personal_record.id` is `AUTOINCREMENT`: a row inserted later has a greater id than any before it.
- `getBestByTypeOnce` answers with the best record of a kind, as `PersonalRecord.rankedFigure` ranks them, and with one that has no figure only when none has.
- Nothing else writes while the delete's transaction runs.

## Proof

**Same candidates, in the same order.** Detecting a session takes its completed sets that are not warm-ups, in the order of position and set number, groups them by exercise in order of first appearance, and draws candidates from each group. `getPerformedBetween` reads those sets for all the sessions, ordered by session first, and groups them by session and exercise. The store reads the stretch in slices of finish time, which follow one another without overlap, and finish time is what the sets are ordered by first, so the slices end to end are the whole. A group's candidates depend only on the id, the figures and the completion time of its sets, the exercise's type and the formula, which are the same for every session.

**Same decisions.** Candidates are judged in that order against `best`, which starts as `getBestByTypeOnce` answers. It has to stay that answer after each decision:

- a rejected candidate changes nothing;
- an accepted one beats the best on file, or finds none with a figure, so it is the best.

The decision depends only on the candidate and the current record.

**Same rows.** The accepted candidates are inserted in the order they were accepted, so they get the same ids. ∎

## Check

`ReplayProof` deletes sessions of random histories, with ties, sets achieved out of order and exercises of every type, with the use case and with the replay it replaced, and compares the whole table.
