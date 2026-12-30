# The bar is loaded as heavy as the target and the rack allow

## Statement

Let `capacity` be half of the target less the bar, plus half the tolerance. `solve` uses no more plates than the rack holds, and puts at most `capacity` on each end. When the search table holds, that is when `min(capacity, all plates of one end) / step` is at most 65536, no other choice of plates within `capacity` is heavier, and none as heavy uses fewer plates.

## Proof

`step` divides every plate weight, so the weight of any choice is a whole number of steps, and cell `c` stands for exactly `c` steps. The cells reach `min(capacity, all plates of one end) / step`, so every choice within `capacity` has a cell.

By induction over the sizes, after `admit` has run for a size, `reachable[c]` is the fewest plates of the sizes so far that weigh `c` steps, or `UNREACHABLE`. It is 0 for `c = 0` alone before the first. For the next size, a choice that weighs `c` holds `taken` of it, from 0 to `pairs`, and the rest weighs `c - taken * weight`; the loop tries them all and keeps the smallest total. `counts[c]` is the `taken` of that total.

`load` takes the last reachable cell, the heaviest choice. `readBack` walks the sizes backwards from it. At each one, `counts` gives how many of that size the best choice for the cell holds, and the cell of the rest was filled from the sizes before. So the plates returned weigh the cell and are the fewest that do, and each count is at most `pairs`.

The greedy branch takes at most `pairs` of each size and at most what remains of `capacity`, so the first two claims hold there too. It is not always the heaviest choice: the statement leaves it out.

No product overflows. A plate weighs at most 10⁸ mg, there are at most 20 pairs of each of 12 sizes, and `taken * weight` is computed once past a cell of 65536 at most. ∎

## Check

`LoadingProof` compares the solver with every choice of plates on random racks, and checks stock and capacity on racks too fine for the table.
