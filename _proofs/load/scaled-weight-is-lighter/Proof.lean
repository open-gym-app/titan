/-!
Off a bar, `Rack.scale` answers a positive weight no heavier than the one it
scales. On a bar the answer is the loaded bar, positive as well, cut to the
weight in the same way.

Model: integers. `step` is positive because a plate weighs at least 100000 mg
and a custom step at least 1 mg. `target` is `weight * numerator / denominator`.
-/

def floored (target step : Int) : Int := max ((target + 1000) / step * step) step

def scaled (weight loaded : Int) : Int := min loaded weight

theorem floored_is_positive (target step : Int) (hs : 0 < step) : 0 < floored target step := by
  unfold floored; omega

theorem scaled_is_positive (weight loaded : Int) (hw : 0 < weight) (hl : 0 < loaded) :
    0 < scaled weight loaded := by unfold scaled; omega

theorem scaled_is_no_heavier (weight loaded : Int) : scaled weight loaded ≤ weight := by
  unfold scaled; omega

/-- The tolerance lifts a target that is a hair under a step, and never by more than itself. -/
theorem floored_is_near (target step : Int) (hs : 0 < step) (above : step ≤ target) :
    floored target step ≤ target + 1000 ∧ target + 1000 - step < floored target step := by
  unfold floored
  have split := Int.mul_ediv_add_emod (target + 1000) step
  have low := Int.emod_nonneg (target + 1000) (show step ≠ 0 by omega)
  have high := Int.emod_lt_of_pos (target + 1000) hs
  rw [Int.mul_comm] at split
  omega
