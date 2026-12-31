# Searching the library takes every character literally

## Statement

`searchByPartialName(query)` returns, by name, the exercises whose name contains `query`, where two letters are the same when they differ only in case or in how their accent is encoded: as one character, or as a letter and a combining accent.

## Assumptions

- `Normalizer.normalize(text, NFC)` gives two texts the same characters exactly when they differ only in how their accents are encoded.
- `String.contains(other, ignoreCase = true)` holds exactly when `other` occurs in the text, comparing one character with one character and ignoring only case.

## Proof

`getAll` returns every exercise by name, and `filter` keeps, in their order, those whose composed name passes `contains` for the composed query. Composing makes the two encodings of an accented letter one character. No character of the query is given another meaning on the way: it is never part of a pattern or of the SQL. ∎

## Check

`LiteralSearchProof` compares the search with a search of the composed lowercase name for the composed lowercase query, for every query of up to three characters over an alphabet with the wildcards of `LIKE`, its escape character, an accented letter in both cases and a combining accent.
