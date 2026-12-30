/-!
Whatever is added to or taken off a rest, the time left stays positive and
within the total, as `RestTimerState` requires, or the rest is finished.

Model: durations are integers. `running` and `frozen` rests adjust alike. Finite
durations only, since `moveTo` ignores any other.
-/

def adjust (remaining total delta : Int) : Option (Int × Int) :=
  if remaining + delta ≤ 0 then none else some (remaining + delta, total + delta)

def fits (rest : Int × Int) : Prop := 0 < rest.1 ∧ rest.1 ≤ rest.2

theorem still_fits (remaining total delta : Int) (h : remaining ≤ total) (rest : Int × Int)
    (adjusted : adjust remaining total delta = some rest) : fits rest := by
  unfold adjust at adjusted
  split at adjusted
  · simp at adjusted
  · simp at adjusted; subst adjusted; unfold fits; simp; omega

/-- Time passing changes the remainder alone, and never raises it. -/
theorem ticking_fits (remaining total passed : Int) (h : remaining ≤ total) (forward : 0 ≤ passed) :
    max (remaining - passed) 0 ≤ max total 0 := by omega
