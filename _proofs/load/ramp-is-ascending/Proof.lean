/-!
The warm-up ramp only gets heavier, each set by more than the tolerance, and
every set is lighter than the working weight.

Model: `ramp` folds over the scaled weights as `rampUpSets` does, with
`previous` the last weight kept.
-/

def ramp (working : Int) : Int → List Int → List Int
  | _, [] => []
  | previous, weight :: rest =>
    if weight ≤ previous + 1000 then ramp working previous rest
    else if working - 1000 ≤ weight then ramp working previous rest
    else weight :: ramp working weight rest

theorem above_the_previous (working previous : Int) (weights : List Int) :
    ∀ w ∈ ramp working previous weights, previous + 1000 < w ∧ w < working - 1000 := by
  induction weights generalizing previous with
  | nil => simp [ramp]
  | cons head tail ih =>
    intro w member
    unfold ramp at member
    split at member
    · exact ih previous w member
    · split at member
      · exact ih previous w member
      · rcases List.mem_cons.mp member with rfl | later
        · omega
        · have := ih head w later
          omega

theorem is_ascending (working previous : Int) (weights : List Int) :
    (ramp working previous weights).Pairwise (fun a b => a + 1000 < b) := by
  induction weights generalizing previous with
  | nil => simp [ramp]
  | cons head tail ih =>
    unfold ramp
    split
    · exact ih previous
    · split
      · exact ih previous
      · exact List.pairwise_cons.mpr
          ⟨fun w member => (above_the_previous working head tail w member).1, ih head⟩
