# Two sessions never share a Health Connect record

## Statement

`clientRecordIdFor`, `caloriesClientRecordIdFor`, `bodyClientRecordIdFor` and `setFigureClientRecordIdFor` give different ids for different row ids or times, and no id of one is an id of another. `setIdOf` reads back the set of an id written for the same metric and session, and refuses one written for another.

## Assumptions

- Row ids are positive, as SQLite's `AUTOINCREMENT` gives them.

## Proof

An id is a fixed prefix, a positive number `n`, a hyphen and a number `t`. After the prefix, `n` is made of digits, so the first hyphen ends it: the text gives back `n`, and what follows gives back `t`. Two equal ids with one prefix have equal numbers.

Across kinds, the prefixes differ, and none is another followed by a digit, so the text cannot be read with both.

A set's id adds its own positive number after a last hyphen. The prefix `setIdOf` looks for ends with the start time and that hyphen. An id of another session differs from it in `n` or `t`, before the hyphen that ends the number, so it does not start with it. ∎

## Check

`RecordIdProof` builds every id over ids and times chosen to run into one another, such as 1 and 11.
