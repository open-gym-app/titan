/-!
Counting no further than the highest threshold of a metric unlocks what the
whole count does.

Model: a metric's achievements are the list of their thresholds, and one is
unlocked when the count reaches it, as in `Achievement.isUnlockedBy`. `enough`
is `enoughOf`. The queries count at most `enough` rows, which is the smaller of
it and the whole count.
-/

def enough (thresholds : List Nat) : Nat := thresholds.foldr max 0

theorem threshold_is_within_enough (thresholds : List Nat) (t : Nat) (h : t ∈ thresholds) :
    t ≤ enough thresholds := by
  induction thresholds with
  | nil => cases h
  | cons head tail ih =>
    simp only [enough, List.foldr] at *
    cases h with
    | head => exact Nat.le_max_left _ _
    | tail _ later => exact Nat.le_trans (ih later) (Nat.le_max_right _ _)

theorem capped_count_unlocks_the_same (thresholds : List Nat) (count t : Nat) (h : t ∈ thresholds) :
    t ≤ min count (enough thresholds) ↔ t ≤ count := by
  have := threshold_is_within_enough thresholds t h
  omega
