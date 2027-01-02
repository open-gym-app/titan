/-!
The paused time of a session starts at 0 and only `bankedPause` and
`pausedBeforePause` change it, neither of which lowers it, so it is never
negative, and a clock that ran forward counts in full. What a clock
set back takes is kept apart, by `bankedSetBack`, so a pause leaves the elapsed
time where it was.

Model: milliseconds are integers. Assumes no pause and no total reaches the
range `Duration` saturates at, about 146 million years.
-/

def banked (total pausedAt now : Int) : Int := total + max (now - pausedAt) 0

def setBack (total pausedAt now : Int) : Int := total + max (pausedAt - now) 0

def beforePause (total back elapsed : Int) : Int := max total (back - elapsed)

theorem never_shrinks (total pausedAt now : Int) : total ≤ banked total pausedAt now := by
  unfold banked; omega

theorem forward_counts_in_full (total pausedAt now : Int) (forward : pausedAt ≤ now) :
    banked total pausedAt now = total + (now - pausedAt) := by
  unfold banked; omega

/-- After any pauses, each a start and an end the clock reported in any order. -/
theorem never_negative (pauses : List (Int × Int)) :
    0 ≤ pauses.foldl (fun total pause => banked total pause.1 pause.2) 0 := by
  suffices ∀ start : Int, 0 ≤ start →
      0 ≤ pauses.foldl (fun total pause => banked total pause.1 pause.2) start from this 0 (by omega)
  induction pauses with
  | nil => intro start h; exact h
  | cons pause rest ih =>
    intro start h
    exact ih _ (Int.le_trans h (never_shrinks start pause.1 pause.2))

/-- The elapsed time read when the workout resumes is the one it was paused at. -/
theorem resumes_where_it_paused (started total back pausedAt now : Int) :
    now - started - banked total pausedAt now + setBack back pausedAt now
      = pausedAt - started - total + back := by
  unfold banked setBack; omega

theorem pausing_never_shrinks (total back elapsed : Int) : total ≤ beforePause total back elapsed := by
  unfold beforePause; omega

/-- A pause is dated no earlier than the start, and still shows the elapsed time the workout had. -/
theorem pauses_where_it_ran (started total back now elapsed : Int)
    (shown : elapsed = now - started - total + back) :
    max now started - started - beforePause total back elapsed + back = elapsed := by
  unfold beforePause; omega
