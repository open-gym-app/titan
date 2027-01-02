/-!
`leanMass` is the floor of `weight * lean / 1000` for `lean = 1000 - bodyFat`,
between 0 and the weight, and no step exceeds the weight or a million.

Model: natural numbers, for a weight that is not negative.
-/

def leanMass (weight lean : Nat) : Nat :=
  weight / 1000 * lean + weight % 1000 * lean / 1000

theorem is_the_floor (weight lean : Nat) : leanMass weight lean = weight * lean / 1000 := by
  unfold leanMass
  have split : weight * lean = 1000 * (weight / 1000 * lean) + weight % 1000 * lean := by
    rw [← Nat.mul_assoc, ← Nat.add_mul, Nat.div_add_mod]
  rw [split, Nat.mul_add_div (by omega)]

theorem at_most_the_weight (weight lean : Nat) (part : lean ≤ 1000) :
    leanMass weight lean ≤ weight := by
  rw [is_the_floor]
  exact Nat.div_le_of_le_mul (by rw [Nat.mul_comm]; exact Nat.mul_le_mul_right weight part)

/-- The only product not bounded by the result. -/
theorem remainder_fits (weight lean : Nat) (part : lean ≤ 1000) : weight % 1000 * lean ≤ 1000000 :=
  Nat.mul_le_mul (Nat.le_of_lt (Nat.mod_lt _ (by omega))) part
