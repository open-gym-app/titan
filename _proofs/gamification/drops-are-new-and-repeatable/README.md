# A drop is an item not owned yet, the same every time

## Statement

`Drops.roll(event, owned)` returns nothing or an item outside `owned`, and the same for the same event and items. `ItemOrigin.of` reads back from an event's key the event that wrote it.

## Assumptions

- `Random(seed)` gives the same numbers on every device, as `kotlin.random` documents for a version of Kotlin.
- An achievement id is not empty.

## Proof

`roll` reads the event's key, `owned` and constants alone, and draws from a generator seeded by the key, so it is a function of its arguments. The item comes from `candidates`, which leaves out every key in `owned`. `first` finds one: `ticket` starts below the sum of the weights, and the loop takes every weight off it, so it falls below 0 by the last candidate.

The two kinds of key start with `level:` and `achievement:`, and neither prefix starts the other. `of` tests the prefix, removes it, and gets back the text that followed: the level, whose decimal form `toIntOrNull` reads, or the id. ∎

## Check

`DropsProof` rolls every level event and achievement while the items run out, and reads every key back.
