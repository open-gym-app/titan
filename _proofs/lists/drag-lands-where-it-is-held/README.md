# A dragged row lands where it is held

## Statement

`dragTo` reports a move from the slot of the held row to the slot between the measured rows it is held between, or no move when that is its own slot. This holds however many rows of the list are not measured.

## Assumptions

- The rows next to the held one are measured up to where it is held, as a `LazyColumn` lays them out. Rows measured out of sight, such as a pinned one, may leave gaps in the indices.
- The measured rows are drawn in the order of their indices, so their centres increase with the index.

## Proof

Let `from` be the index of the held row and `target` its middle under the finger.

When `target` is below the middle of its slot, `dragTo` counts the rows after `from` whose centre is at or above `target`. Centres increase with the index, so these are the `n` rows right after the held one, and the row lands after them, at `from + n`. Every row before `from` has a centre above the slot's, so none of them changes places.

Otherwise it counts the rows before `from` whose centre is at or below `target`. These are the `n` rows right before the held one, and the row lands before them, at `from - n`. No row after `from` changes places.

Each counted row has its own index in the list, so the slot is one of the list's and the final `coerceIn` does not change it. Rows that are not measured, or lie past `target`, are not counted.

A centre equal to `target` counts in both directions, so a row changes places once its neighbour's middle is reached. When `target` stays short of both neighbours' middles, `n` is 0 and nothing is reported. ∎

## Check

`DragProof` drags every row of every measured stretch of a list to every half row, both ways.
