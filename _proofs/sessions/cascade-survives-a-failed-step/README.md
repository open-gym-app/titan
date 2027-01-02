# The cascade in one transaction writes what its steps write on their own

## Statement

For every store and finished session, `SessionCompletionPipeline` run in one transaction leaves the store, and returns the progression, that running each step on its own does: a step that fails takes back no other step's writes.

## Assumptions

- A transaction that throws leaves the store as it was, `sqlite_sequence` included, and a read inside one sees the writes made before it in it.
- Nothing else writes between the steps. The session lock and Room's single writer keep other finishes, imports and edits out; a write that lands between two steps today lands before or after all of them.
- The steps write only to the database.
- A write refused inside a transaction dooms it: it is rolled back at its end, or at once, as on a full disk. After that, a write would be committed on its own.
- Whether a step fails does not depend on what the loot step rolls.

## Proof

1. **No step fails.** Each step reads what the ones before it wrote, inside the transaction as outside it, so it computes the same and writes the same. The transaction commits all of it.
2. **A step fails.** No step retries a refused write inside the transaction, so the first one is thrown out of the transaction with nothing written after it. The transaction is rolled back, and the store is as it was before the first step. `runSteps` then runs on its own from that store, which is the other side of the statement. Its loot is rolled anew, from the same distribution, and the first roll was never seen.
3. **The transaction itself fails**, at its start or its commit: as 2.
4. **The caller holds the transaction** (`inTransaction`): the first refused write is thrown through the caller in the same way, as in `ImportHistoryUseCase`. Nothing is stored.

`AwardXpUseCase.each` has the same shape. `addEachXp` folds over the row what `addXp` does to it, so one write leaves the row, and gives the awards, that the writes one by one do. If it is refused nothing was written: outside a transaction the awards are banked one by one up to the first refused, and inside one the refusal is thrown.

A process killed during the cascade is outside the statement: it leaves none of the cascade's writes, where it left those of the steps already run. `CatchUpRewardsUseCase` then runs the cascade again at the next launch. ∎

## Check

`CascadeProof` finishes the sessions of random histories both ways, over two databases, while triggers refuse the writes of each table in turn, and those of combined awards, with and without rolling the transaction back at once, and compares every table and progression. It banks random awards in one write and one by one, with and without a refusal partway.
