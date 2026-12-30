# A dragged row lands where it is held

## Statement

`dragTo` reports a move from the slot of the held row to the slot between the measured rows it is held between, or no move when that is its own slot. This holds however many rows of the list are not measured.

## Assumptions

- The measured rows are consecutive, as a `LazyColumn` lays them out: their indices are `first` to `last`, the held one among them.
- They are drawn in the order of their indices, so their centres increase with the index.

## Proof

Take the measured rows without the held one, in order. Their centres increase, so the ones above `target` on screen come first, and `passed` is their number. Placing the held row after them puts it at position `passed` among the measured rows. The first measured row has index `first`, the least of the measured indices, and the list has `first` rows before it. So the slot in the whole list is `first + passed`, which is what `dragTo` computes.

`passed` is between 0 and `last - first`, so the slot is one of the measured ones and the final `coerceIn` does not change it.

A centre equal to `target` counts as passed on the way down and not on the way up, so in both directions a row changes places once its neighbour's middle is reached. When `target` stays short of both neighbours' middles, `passed` counts exactly the rows before the held one, the slot is its own, and nothing is reported. ∎

## Check

`DragProof` drags every row of every measured stretch of a list to every half row, both ways.
