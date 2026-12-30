# A packed CSV record is the list of its fields

## Statement

`PackedRecord(fields)` has the size of `fields` and the same text at each index.

## Assumptions

- The fields together hold fewer than 2³¹ characters, which the size limit of an import ensures.

## Proof

`text` is the fields one after the other, and `ends[i]` the length of the first `i + 1` of them. Field `i` therefore takes the characters from `ends[i - 1]`, or 0 for the first, up to `ends[i]`, the range `get` returns. An empty field is an empty range. ∎

## Check

`PackedRecordProof` compares every record of up to four fields drawn from five texts with the list it came from.
