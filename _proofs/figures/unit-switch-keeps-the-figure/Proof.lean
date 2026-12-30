/-!
A figure typed in one unit system and logged in the other is stored within half
of the last digit shown, plus half a storage unit, of what was typed.

Model: figures are integers in a unit fine enough to make both the last digit
shown (`digit`) and the storage unit (`unit`) whole, such as 0.0001 mg, where
0.01 lb is 45359237. Showing rounds to a multiple of `digit`, storing to a
multiple of `unit`, both to the nearest. Assumes the `Double` arithmetic of the
formats rounds to the same multiples, which the Kotlin check samples.
-/

def nearest (step x : Int) : Int := (2 * x + step) / (2 * step) * step

theorem nearest_is_near (step x : Int) (positive : 0 < step) :
    2 * (nearest step x - x) ≤ step ∧ 2 * (x - nearest step x) ≤ step := by
  unfold nearest
  have split := Int.mul_ediv_add_emod (2 * x + step) (2 * step)
  have low := Int.emod_nonneg (2 * x + step) (show 2 * step ≠ 0 by omega)
  have high := Int.emod_lt_of_pos (2 * x + step) (show 0 < 2 * step by omega)
  have same : 2 * step * ((2 * x + step) / (2 * step)) =
      2 * ((2 * x + step) / (2 * step) * step) := by
    rw [Int.mul_assoc, Int.mul_comm step]
  omega

theorem logged_is_what_was_typed (digit unit typed : Int) (hd : 0 < digit) (hu : 0 < unit) :
    2 * (nearest unit (nearest digit typed) - typed) ≤ digit + unit ∧
      2 * (typed - nearest unit (nearest digit typed)) ≤ digit + unit := by
  have shown := nearest_is_near digit typed hd
  have stored := nearest_is_near unit (nearest digit typed) hu
  omega
