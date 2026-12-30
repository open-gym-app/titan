# Searching the library takes every character literally

## Statement

`searchByPartialName(query)` returns, by name, the exercises whose name contains `query`, where two letters are the same when they differ only in case.

## Assumptions

- `String.contains(other, ignoreCase = true)` holds exactly when `other` occurs in the text, comparing one character with one character and ignoring only case.

## Proof

`getAll` returns every exercise by name, and `filter` keeps, in their order, those whose name passes `contains`. No character of the query is given another meaning on the way: it is never part of a pattern or of the SQL. ∎

## Check

`LiteralSearchProof` compares the search with a search of the lowercase name for the lowercase query, for every query of up to three characters over an alphabet with the wildcards of `LIKE`, its escape character and an accented letter in both cases.
