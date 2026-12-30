# The next reminder is the first one still to come

## Statement

For a date `d`, let `due(d)` be `d.atTime(timeOfDay).atZone(zone)`. For a weekday `day` and a moment `now`, `nextOccurrence` returns the smallest `due(d)` after `now` among the dates `d` that fall on `day`. Each such date therefore has one reminder, at `timeOfDay` whenever that time exists on the date.

## Assumptions

- `ZoneId` resolves a date and time to one instant: the first of two when the clock repeats the hour, and a time moved forward by the length of the gap when the clock skips it.
- No gap is longer than 24 hours.

## Proof

Let `today` be the local date of `now`, and `c₀ < c₁ < …` the dates on `day` from `today - 1` on, a week apart. The function returns the first `due(cᵢ)` after `now`.

1. `due` increases along dates a week apart: the local times are 168 hours apart, and an offset change moves an instant by at most 24 hours. So the first `due(cᵢ)` after `now` is the smallest among `c₀, c₁, …`.
2. A date on `day` before `c₀` is at most `today - 2`. Its local time is before the start of `today - 1`, and a gap moves it by at most 24 hours, so `due(d)` is not after the start of `today`, hence not after `now`. No earlier date is missed.
3. `due` depends on the date alone, so a second call after `due(d)` cannot return another instant of `d`. In the repeated hour, `due(d)` is the first pass, and a call during the second pass moves on to the next week.
4. A gap moves only the instant of its own date: `cᵢ₊₁` is built from its date and `timeOfDay`, not from `due(cᵢ)`. ∎

## Check

`NextOccurrenceProof` compares the function with an enumeration of dates, in every zone the JDK knows, every hour around each clock change of 2024 to 2030.
