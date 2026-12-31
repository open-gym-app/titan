/-!
Pruning to `keep ≥ 1` backups never deletes the one the run wrote, leaves
that many of them, deletes the ones dated after it first, and among the others
deletes the oldest first.

Model: a backup is its name, a number that grows with its date. `existing` is
the directory listing, newest first, without duplicates. Assumes nothing else
writes to the directory between the listing and the deletions.
-/

def ordered (existing : List Nat) (written : Nat) : List Nat :=
  existing.filter (· ≤ written) ++ existing.filter (¬ · ≤ written)

def kept (existing : List Nat) (written keep : Nat) : List Nat :=
  (ordered existing written).take keep

theorem written_is_kept (existing : List Nat) (written keep : Nat)
    (sorted : existing.Pairwise (· > ·))
    (onDisk : written ∈ existing) (some : 1 ≤ keep) : written ∈ kept existing written keep := by
  have own : written ∈ existing.filter (· ≤ written) := by simp [onDisk]
  have newestFirst := sorted.filter (· ≤ written)
  unfold kept ordered
  cases h : existing.filter (· ≤ written) with
  | nil => simp [h] at own
  | cons head tail =>
    have inside : head ∈ existing.filter (· ≤ written) := by simp [h]
    have below : head ≤ written := by simpa using (List.mem_filter.mp inside).2
    rw [h] at own newestFirst
    have same : head = written := by
      rcases List.mem_cons.mp own with same | later
      · exact same.symm
      · have := (List.pairwise_cons.mp newestFirst).1 written later
        omega
    obtain ⟨n, rfl⟩ : ∃ n, keep = n + 1 := ⟨keep - 1, by omega⟩
    simp [same]

theorem ordered_length (existing : List Nat) (written : Nat) :
    (ordered existing written).length = existing.length := by
  unfold ordered
  induction existing with
  | nil => rfl
  | cons head tail ih =>
    by_cases h : head ≤ written <;> simp_all <;> omega

theorem as_many_as_asked (existing : List Nat) (written keep : Nat) :
    (kept existing written keep).length = min keep existing.length := by
  simp [kept, ordered_length]

/-- Those not dated after the new one stay newest first, so `take` drops the oldest of them. -/
theorem others_newest_first (existing : List Nat) (written : Nat)
    (sorted : existing.Pairwise (· > ·)) :
    (existing.filter (· ≤ written)).Pairwise (· > ·) :=
  sorted.filter _

/-- One dated after the new one is kept only when all the others are. -/
theorem later_ones_go_first (existing : List Nat) (written keep : Nat)
    (full : keep ≤ (existing.filter (· ≤ written)).length) :
    ∀ backup ∈ kept existing written keep, backup ≤ written := by
  intro backup isKept
  unfold kept ordered at isKept
  rw [List.take_append_of_le_length full] at isKept
  simpa using (List.mem_filter.mp (List.mem_of_mem_take isKept)).2
