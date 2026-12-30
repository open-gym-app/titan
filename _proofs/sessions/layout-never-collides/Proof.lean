/-!
While `rewriteLayout` runs, no two exercises of a session hold one position, so
the unique index on it never refuses a reorder.

Model: positions are integers and stored ones are not negative. The new
positions of the rows rewritten differ from one another and from those of the
rows left alone.
-/

def parked (position : Int) : Int := -(position + 1)

theorem parked_is_out_of_the_way (position stored : Int) (hp : 0 ≤ position) (hs : 0 ≤ stored) :
    parked position ≠ stored := by unfold parked; omega

theorem parked_apart (a b : Int) (apart : a ≠ b) : parked a ≠ parked b := by unfold parked; omega

/-- Moving a row to its new place meets neither the rows moved before it nor those still parked. -/
theorem unparked_apart (target moved waiting : Int) (ht : 0 ≤ target) (hw : 0 ≤ waiting)
    (apart : target ≠ moved) : target ≠ moved ∧ target ≠ parked waiting := by
  unfold parked; omega
