# Editing supersets always leaves a valid grouping

## Statement

`tear`, `split` and a successful `form` or `join` return a grouping that `validate` accepts, given for `split`, `form` and `join` a grouping it accepts. `normalize` changes nothing the second time.

## Proof

`validate` asks for two things: at least two members per group, and members next to each other.

`normalize` drops the ids of groups with one member and renames the others one to one. So its result has no group under two members, and keeps every surviving group at the same positions: members that were adjacent still are. Its groups are numbered from 0 in the order they first appear, so a second run finds nothing to drop and gives each group the number it has.

It remains to show that members are adjacent before `normalize`.

- `tear` gives a new id to a group each time its next member is not adjacent, so each id covers one run of consecutive positions. `fresh` starts above every id in use and only grows, so no run shares an id with another.
- `split` starts from a valid grouping and gives the members after `index` a new id. A run cut in two is two runs.
- `form` returns a grouping only when `validate` accepts it, and `join` returns what `form` does. ∎

## Check

`GroupingProof` runs every grouping of up to six exercises over three ids, with every operation at every position.
