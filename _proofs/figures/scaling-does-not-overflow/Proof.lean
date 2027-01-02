/-!
`multiplyDivideRounded` is `value * multiplier / divisor` rounded half up,
computed without forming `value * multiplier`.

Model: natural numbers. The paces it converts keep `multiplier ≤ divisor`, so
the first product is at most `value`, and the second stays under
`divisor * multiplier + divisor`, which the constants of `PaceFormat` keep in a
`Long`.
-/

def scaled (value multiplier divisor : Nat) : Nat :=
  value / divisor * multiplier + (value % divisor * multiplier + divisor / 2) / divisor

theorem is_the_rounded_quotient (value multiplier divisor : Nat) (positive : 0 < divisor) :
    scaled value multiplier divisor = (value * multiplier + divisor / 2) / divisor := by
  unfold scaled
  have split : value * multiplier + divisor / 2 =
      divisor * (value / divisor * multiplier) + (value % divisor * multiplier + divisor / 2) := by
    rw [← Nat.add_assoc, ← Nat.mul_assoc, ← Nat.add_mul, Nat.div_add_mod]
  rw [split, Nat.mul_add_div positive]

theorem whole_part_fits (value multiplier divisor : Nat) (small : multiplier ≤ divisor) :
    value / divisor * multiplier ≤ value :=
  Nat.le_trans (Nat.mul_le_mul_left _ small) (Nat.div_mul_le_self value divisor)

theorem remainder_fits (value multiplier divisor : Nat) (positive : 0 < divisor) :
    value % divisor * multiplier + divisor / 2 ≤ divisor * multiplier + divisor := by
  have := Nat.mul_le_mul_right multiplier (Nat.le_of_lt (Nat.mod_lt value positive))
  omega
