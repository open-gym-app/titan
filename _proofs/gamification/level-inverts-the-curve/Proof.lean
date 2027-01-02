/-!
The loops of `levelForTotalXp` end on the only level whose cost is within the
total while the next one's is not, whatever estimate they start from.

Model: `cost` is `xpRequiredForLevel`, on natural numbers. Assumes it never
falls from one level to the next and is 0 at level 1, which the Kotlin check
verifies for every level up to `MAX_LEVEL`. The level found is then the highest
affordable one.
-/

theorem cost_is_monotone (cost : Nat → Nat) (rises : ∀ n, cost n ≤ cost (n + 1)) {a b : Nat}
    (h : a ≤ b) : cost a ≤ cost b := by
  induction h with
  | refl => exact Nat.le_refl _
  | step _ ih => exact Nat.le_trans ih (rises _)

/-- Where both loops stop: affordable, and the next level is not. -/
def settled (cost : Nat → Nat) (total level : Nat) : Prop := cost level ≤ total ∧ total < cost (level + 1)

theorem settled_is_the_highest (cost : Nat → Nat) (rises : ∀ n, cost n ≤ cost (n + 1))
    (total level other : Nat) (h : settled cost total level) (affordable : cost other ≤ total) :
    other ≤ level := by
  refine Nat.le_of_not_lt fun above => ?_
  have := cost_is_monotone cost rises (show level + 1 ≤ other from above)
  unfold settled at h
  omega

theorem settled_is_unique (cost : Nat → Nat) (rises : ∀ n, cost n ≤ cost (n + 1))
    (total a b : Nat) (ha : settled cost total a) (hb : settled cost total b) : a = b :=
  Nat.le_antisymm (settled_is_the_highest cost rises total b a hb ha.1)
    (settled_is_the_highest cost rises total a b ha hb.1)

/-- More points never mean a lower level. -/
theorem level_is_monotone (cost : Nat → Nat) (rises : ∀ n, cost n ≤ cost (n + 1))
    (less more a b : Nat) (h : less ≤ more) (ha : settled cost less a) (hb : settled cost more b) : a ≤ b :=
  settled_is_the_highest cost rises more b a hb (Nat.le_trans ha.1 h)
