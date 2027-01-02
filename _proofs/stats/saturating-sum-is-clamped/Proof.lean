/-!
Summing figures that are not negative with `saturatingPlus` gives the true sum,
or the largest `Long` when the true sum exceeds it. The order does not matter.

Model: integers, with `top` for `Long.MAX_VALUE`.
-/

def top : Int := 2 ^ 63 - 1

def plus (a b : Int) : Int := min (a + b) top

theorem sum_is_clamped (figures : List Int) (positive : ∀ f ∈ figures, 0 ≤ f) (start : Int) :
    figures.foldl plus (min start top) = min (figures.foldl (· + ·) start) top := by
  induction figures generalizing start with
  | nil => rfl
  | cons head tail ih =>
    have hp := positive head (by simp)
    have step : plus (min start top) head = min (start + head) top := by unfold plus; omega
    simp only [List.foldl_cons, step]
    exact ih (fun f h => positive f (by simp [h])) (start + head)

theorem order_does_not_matter (a b : List Int) (same : a.foldl (· + ·) 0 = b.foldl (· + ·) 0)
    (pa : ∀ f ∈ a, 0 ≤ f) (pb : ∀ f ∈ b, 0 ≤ f) : a.foldl plus 0 = b.foldl plus 0 := by
  have zero : min (0 : Int) top = 0 := by decide
  have ha := sum_is_clamped a pa 0
  have hb := sum_is_clamped b pb 0
  rw [zero] at ha hb
  rw [ha, hb, same]
