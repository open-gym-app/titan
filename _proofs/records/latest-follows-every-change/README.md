# What the screens show of the records follows every change to them

## Statement

Once the records, the last finished session, the names of the exercises holding records and their pace tags stop changing, `LatestPersonalRecordUseCase` has emitted the newest record on file, and `PersonalRecordsViewModel` has invalidated every page read before the last change.

## Assumptions

- Room emits an observed query again after each committed transaction that wrote one of its tables, also when the result is equal to the last one. It may merge the emissions of close transactions, but emits after the last.
- `observeRecordCount` combines a query over each of these inputs of `getRecordsPage`, and `combine` emits after the last emission of each. The last session, the names and the tags pass only when they differ from the last value, and none of them is changed and changed back between two emissions.
- A read started after a transaction committed sees that transaction.

## Proof

Two sets of records can have the same count: a transaction that deletes one record and inserts another leaves it unchanged. So the count cannot tell whether the records changed, only its emissions can.

1. `LatestPersonalRecordUseCase` maps every emission of `observeRecordCount` to a read of the first record, and compares only the records read. The last emission comes after the last transaction, so its read sees the final table. When that record equals the one emitted before, nothing is emitted, and the last value is still the newest record.
2. `PersonalRecordsViewModel` invalidates the live source on each emission, the first included: a page can be read before it, and a transaction commit in between. A page read before the last transaction was read before the last emission, so it is invalidated after it was read. ∎

## Check

`LatestRecordProof` runs random transactions on a Room database, some of which replace the only record, and waits after each for the newest record. The invalidation is covered by `PersonalRecordsViewModelTest`.
