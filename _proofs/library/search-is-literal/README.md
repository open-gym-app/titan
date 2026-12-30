# Searching the library takes every character literally

## Statement

`searchByPartialName(query)` returns the exercises whose name contains `query`, where two characters are the same when `LIKE` says so.

## Assumptions

- With `ESCAPE '\'`, `LIKE` reads `\c` as the character `c`, `%` as any text, `_` as any one character, and everything else as itself.
- `REPLACE` replaces every occurrence, left to right, without reading its own output again.
- `LIKE` compares one character with one character, and accepts the escaped pattern of any query no longer than a stored name.
- `CASE` evaluates only the branch it takes.

## Proof

Let `e(c)` be `\\`, `\%` or `\_` for the characters `\`, `%` and `_`, and `c` for any other. The three replacements write `e(c)` for each character `c` of the query:

- the first writes `\\` for each `\`, and is the only one that looks for `\`, so no backslash added later is doubled;
- the second and third each add one backslash before `%` and `_`, and neither character is written by another replacement.

`LIKE` reads each `e(c)` as `c` alone. So the escaped query matches exactly the texts that equal it, and between two `%` it matches the names that contain one. A query longer than the name is in no such text, so skipping `LIKE` for it loses no match. ∎

## Check

`LiteralSearchProof` compares the search with `String.contains` for every query of up to three characters over an alphabet with the three special ones.
