/-!
Every version handed out is higher than the one before, and at least what was
asked for, even when the clock runs backwards.

Model: integers. Assumes the store keeps its last version. One that is lost
starts over at the clock.
-/

def next (last : Option Int) (atLeast : Int) : Int :=
  match last with
  | none => atLeast
  | some version => max atLeast (version + 1)

theorem is_higher (last atLeast : Int) : last < next (some last) atLeast := by unfold next; simp only; omega

theorem is_enough (last : Option Int) (atLeast : Int) : atLeast ≤ next last atLeast := by
  cases last <;> simp only [next] <;> omega
