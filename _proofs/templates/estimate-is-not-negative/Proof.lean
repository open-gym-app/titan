/-!
Taking the last rest off a template's estimate leaves no exercise with a
negative one.

Model: the exercise that rests last rests `each` after every one of its
`rounds`. It plans at least one set, since exercises without sets are left out,
so `rounds ≥ 1`. `each` is not negative: the exercise's own rest is used only
when positive, and the default is held to at least 0.
-/

def lastRest (each : Int) (rounds : Nat) : Int := each * rounds - each

theorem is_one_round_less (each : Int) (rounds : Nat) (planned : 1 ≤ rounds) :
    lastRest each rounds = each * (rounds - 1 : Nat) := by
  obtain ⟨n, rfl⟩ : ∃ n, rounds = n + 1 := ⟨rounds - 1, by omega⟩
  simp [lastRest, Int.mul_add]

theorem is_not_negative (each : Int) (rounds : Nat) (rest : 0 ≤ each) (planned : 1 ≤ rounds) :
    0 ≤ lastRest each rounds := by
  rw [is_one_round_less each rounds planned]
  exact Int.mul_nonneg rest (Int.natCast_nonneg _)
