/-!
`renumber` leaves an exercise's sets numbered `from`, `from + 1`, ... in the
order given, and rewrites only the rows whose number changes. Running it again
rewrites nothing.

Model: a set is its number. `after` is the table once the returned rows are
written over the old ones.
-/

def rewritten (start : Nat) (sets : List Nat) : List (Nat × Nat) :=
  (sets.zipIdx start).filter fun row => row.1 ≠ row.2

def after (start : Nat) (sets : List Nat) : List Nat :=
  (sets.zipIdx start).map fun row => if row.1 ≠ row.2 then row.2 else row.1

theorem is_contiguous (start : Nat) (sets : List Nat) : after start sets = List.range' start sets.length := by
  unfold after
  induction sets generalizing start with
  | nil => rfl
  | cons head tail ih =>
    simp only [List.zipIdx_cons, List.map_cons, List.length_cons, List.range'_succ]
    rw [ih (start + 1)]
    by_cases h : head = start <;> simp [h]

theorem second_run_rewrites_nothing (start length : Nat) :
    rewritten start (List.range' start length) = [] := by
  induction length generalizing start with
  | zero => rfl
  | succ n ih =>
    have rest := ih (start + 1)
    unfold rewritten at *
    rw [List.range'_succ, List.zipIdx_cons, List.filter_cons]
    simp only [ne_eq, not_true_eq_false, decide_false, Bool.false_eq_true, ite_false]
    exact rest
