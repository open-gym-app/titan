# A titan's life is the same from any checkpoint

## Statement

Let `life` be `live(seed, from, meals, now)`. For any `later ≥ now`, `live(seed, life.checkpoint, meals, later)` equals `live(seed, from, meals, later)`. Fuel stays between 0 and 100.

## Assumptions

- `from.at` is not after `now`, and `meals` holds every meal from `from.at` on.
- A meal recorded after `life` was computed is not dated before its checkpoint.

## Proof

Between two slot boundaries the loop's state is `(fuel, start)` and the meals still to come. What it does in a slot depends on nothing else: `pick` reads the seed, the slot and the fuel, and the slot follows from `start`. So two runs that reach the same boundary with the same fuel are equal from there on, as long as they see the same meals after it.

The checkpoint is such a state. It is the origin itself, or the fuel at `start == checkpointAt`, a boundary, taken before the slot's own meals. In the stretch an empty tank is skipped, the skipped slots would each pick `REST`, the only activity that needs no fuel, burn nothing and see no meal, so the state at `checkpointAt` is a fuel of 0. A run from the checkpoint keeps the meals from `checkpoint.at` on, which are the ones the first run had left.

The two runs also give the same `recent`, which starts at the last boundary at least 12 hours before `later`, no earlier than the checkpoint. A meal before the checkpoint is over 12 hours old when it is a boundary, so it is not the one being eaten.

Fuel starts within bounds. A meal adds to it up to 100, and a slot takes from it down to 0. ∎

## Check

`CheckpointProof` chains checkpoints over random meals and compares each life with the one computed from the start.
