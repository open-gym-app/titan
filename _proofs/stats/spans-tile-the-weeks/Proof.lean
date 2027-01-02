/-!
`RollupRange.of` cuts a range of days into a head, whole weeks and a tail that
share no moment and miss none, and `WeekSpans.cover` holds each of those weeks
in exactly one span.

Model: weeks and milliseconds are integers. `up` and `down` are where the two
loops of a level leave `start` and `end`: at the next multiple of 16, or where
they meet. Span numbers are the level times 65536 plus the block, blocks being
below 16384. A range's bounds fit a `Long`, which `RollupRange` clamps them to.
-/

def up (a b : Int) : Int := min b ((a + 15) / 16 * 16)
def down (a b : Int) : Int := max (up a b) (b / 16 * 16)

/-- One level: a week is in the range iff it is in an edge or its block is among the next level's. -/
theorem level_covers (a b w : Int) (h : a ≤ b) :
    (a ≤ w ∧ w < b) ↔
      (a ≤ w ∧ w < up a b) ∨ (down a b ≤ w ∧ w < b) ∨ (up a b / 16 ≤ w / 16 ∧ w / 16 < down a b / 16) := by
  unfold down up; omega

/-- The edges and the next level's blocks hold no week twice. -/
theorem level_is_disjoint (a b w : Int) :
    ¬((a ≤ w ∧ w < up a b) ∧ (down a b ≤ w ∧ w < b)) ∧
    ¬((a ≤ w ∧ w < up a b) ∧ (up a b / 16 ≤ w / 16 ∧ w / 16 < down a b / 16)) ∧
    ¬((down a b ≤ w ∧ w < b) ∧ (up a b / 16 ≤ w / 16 ∧ w / 16 < down a b / 16)) := by
  unfold down up; omega

/-- The next level starts from a range the two theorems above apply to again. -/
theorem next_level_is_a_range (a b : Int) : up a b / 16 ≤ down a b / 16 := by
  unfold down up; omega

/-- An edge adds at most 15 spans. -/
theorem edges_are_short (a b : Int) : up a b - a ≤ 15 ∧ b - down a b ≤ 15 := by
  unfold down up; omega

/-- Two spans with one number are one span. -/
theorem numbers_are_unique (l m x y : Int) (hx : 0 ≤ x ∧ x < 16384) (hy : 0 ≤ y ∧ y < 16384)
    (h : l * 65536 + x = m * 65536 + y) : l = m ∧ x = y := by omega

def weekMillis : Int := 604800000
def opens (week : Int) : Int := week * weekMillis - 259200000
def clamp (week : Int) : Int := max 1 (min week 16384)
def firstWeek (day : Int) : Int := clamp ((day + 9) / 7)
def endWeek (day : Int) : Int := clamp ((day + 3) / 7)

/-- With whole weeks in the range, a moment is in it iff it is in the head, the weeks or the tail. -/
theorem range_is_cut_in_three (s e t : Int) (h : firstWeek s < endWeek e) :
    (s * 86400000 ≤ t ∧ t < e * 86400000) ↔
      (s * 86400000 ≤ t ∧ t < opens (firstWeek s)) ∨
      (opens (firstWeek s) ≤ t ∧ t < opens (endWeek e)) ∨
      (opens (endWeek e) ≤ t ∧ t < e * 86400000) := by
  unfold opens firstWeek endWeek clamp weekMillis at *; omega

/-- The week of a moment, as SQLite computes it, is the one it falls in. The rollup asks from week 1 on,
where its division agrees with Lean's. -/
theorem week_of_a_moment (t k : Int) :
    (t + 259200000) / weekMillis = k ↔ opens k ≤ t ∧ t < opens (k + 1) := by
  unfold opens weekMillis at *; omega
