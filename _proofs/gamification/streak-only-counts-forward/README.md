# A streak grows one week at a time and never counts a session twice

## Statement

For a stored state with `0 ≤ currentStreak ≤ longestStreak` and any session, `advance` returns a state where:

1. `0 ≤ currentStreak ≤ longestStreak`, and `longestStreak` did not fall;
2. `currentStreak` rose by at most 1, and only by a session that met its week's goal for the first time;
3. nothing changed when the session finished at or before the last one counted;
4. the protections left are between 0 and the monthly allowance, and one was spent exactly when the result is `Protected`.

## Proof

3 is the early return. Otherwise `decide` gives the new streak `s'` from the old one `s`, with `added` 1 when the session reaches the goal and 0 when not. `s'` is `s + added` in the first two branches (`Counted` keeps `s`, with `added = 0`) and `added` in the last. All are at least 0 and at most `s + 1`, and `added` is 0 for a week already met, which gives 2. `longestStreak` becomes `max(longest, s')`, which gives 1.

For 4, `replenishedFor` leaves the allowance or what remains of it, never more. `consumedAt` runs only for `Protected`, which `decide` returns only when `canCover` holds, and that requires one left. ∎

## Check

`StreakProof` runs random sessions, in and out of order, with every weekly goal.
