/-!
Inside the bounds of `SetValidator`, `paceOf` is the pace to the nearest
nanosecond per centimetre, is never 0, and fits a `Long`.

Model: natural numbers. The bounds are 864000 s and 1000000000 cm.
-/

def paceOf (seconds centimetres : Nat) : Nat :=
  (seconds * 1000000000 + centimetres / 2) / centimetres

/-- Within half of `centimetres` either way, the exact half going up. -/
theorem is_nearest (seconds centimetres : Nat) (moved : 0 < centimetres) :
    2 * (paceOf seconds centimetres * centimetres) ≤ 2 * (seconds * 1000000000) + centimetres ∧
      2 * (seconds * 1000000000) < 2 * (paceOf seconds centimetres * centimetres) + centimetres := by
  unfold paceOf
  have split := Nat.div_add_mod (seconds * 1000000000 + centimetres / 2) centimetres
  have rest := Nat.mod_lt (seconds * 1000000000 + centimetres / 2) moved
  rw [Nat.mul_comm] at split
  omega

theorem is_positive (seconds centimetres : Nat) (timed : 1 ≤ seconds) (moved : 0 < centimetres)
    (bound : centimetres ≤ 1000000000) : 1 ≤ paceOf seconds centimetres := by
  unfold paceOf
  rw [Nat.le_div_iff_mul_le moved]
  omega

theorem fits_a_long (seconds centimetres : Nat) (hs : seconds ≤ 864000) (hc : centimetres ≤ 1000000000) :
    seconds * 1000000000 + centimetres / 2 < 2 ^ 63 := by
  omega
