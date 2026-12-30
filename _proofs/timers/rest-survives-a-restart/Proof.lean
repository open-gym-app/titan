/-!
A running rest written down as a deadline and read back `away` milliseconds
later has exactly that much less left, or is finished once nothing is left. It
never has more than its total, even after the clock was set back.

Model: whole milliseconds as integers. The remainder is cut to milliseconds
when it is written. Assumes the deadline does not pass `Long.MAX_VALUE`, where
the code holds it.
-/

def deadline (now remaining : Int) : Int := now + remaining

/-- What is left when read back, or `none` for a finished rest. -/
def readBack (deadline total now : Int) : Option Int :=
  if deadline - now ≤ 0 then none else some (min (deadline - now) total)

theorem less_what_passed (now remaining total away : Int) (fits : remaining ≤ total) (forward : 0 ≤ away)
    (left : away < remaining) :
    readBack (deadline now remaining) total (now + away) = some (remaining - away) := by
  unfold readBack deadline
  split
  · omega
  · congr 1; omega

theorem finished_after_the_deadline (now remaining total away : Int) (over : remaining ≤ away) :
    readBack (deadline now remaining) total (now + away) = none := by
  unfold readBack deadline
  split
  · rfl
  · omega

theorem within_the_total (stored total now left : Int) (positive : 0 < total)
    (h : readBack stored total now = some left) : 0 < left ∧ left ≤ total := by
  unfold readBack at h
  split at h
  · simp at h
  · simp at h; omega
