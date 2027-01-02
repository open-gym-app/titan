/-!
The segments of a session lie one after the other inside it, and each lasts at
least a millisecond, whatever times the sets carry.

Model: sets are placed last first, as `SetSegments.of` does. `position` is a
set's place from 0, `later` the start of the segment after it, or the end of the
session. A session with `n` sets kept lasts at least `n` milliseconds, which
`takeLast` ensures, so `sessionStart + position + 1 ≤ later` holds at the last
set, and `step_keeps_room` carries it down to the first.
-/

def finish (completed later earliest : Int) : Int := max (min completed later) (earliest + 1)

def start (completed later earliest length : Int) : Int :=
  max (finish completed later earliest - length) earliest

theorem segment_is_placed (completed later earliest length : Int) (room : earliest + 1 ≤ later)
    (long : 1 ≤ length) :
    earliest ≤ start completed later earliest length ∧
      start completed later earliest length < finish completed later earliest ∧
      finish completed later earliest ≤ later := by
  unfold start finish; omega

/-- The set before starts from `earliest - 1`, and still has room. -/
theorem step_keeps_room (completed later earliest length : Int) : (earliest - 1) + 1 ≤ start completed later earliest length := by
  unfold start finish; omega

theorem last_set_has_room (sessionStart sessionEnd kept : Int)
    (fits : kept ≤ sessionEnd - sessionStart) : sessionStart + (kept - 1) + 1 ≤ sessionEnd := by omega
