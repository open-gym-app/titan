/-!
Pruning to `keep ≥ 1` backups never deletes the one the run wrote, leaves
that many of them, and among the others deletes the oldest first.

Model: a backup is its name, a number that grows with its date. `existing` is
the directory listing, newest first, without duplicates. Assumes nothing else
writes to the directory between the listing and the deletions.
-/

def ordered (existing : List Nat) (written : Nat) : List Nat :=
  existing.filter (· == written) ++ existing.filter (· != written)

def kept (existing : List Nat) (written keep : Nat) : List Nat :=
  (ordered existing written).take keep

theorem written_is_kept (existing : List Nat) (written keep : Nat)
    (onDisk : written ∈ existing) (some : 1 ≤ keep) : written ∈ kept existing written keep := by
  have own : written ∈ existing.filter (· == written) := by simp [onDisk]
  unfold kept ordered
  cases h : existing.filter (· == written) with
  | nil => simp [h] at own
  | cons head tail =>
    have : head ∈ existing.filter (· == written) := by simp [h]
    have same : head = written := by simpa using (List.mem_filter.mp this).2
    obtain ⟨n, rfl⟩ : ∃ n, keep = n + 1 := ⟨keep - 1, by omega⟩
    simp [same]

theorem ordered_length (existing : List Nat) (written : Nat) :
    (ordered existing written).length = existing.length := by
  unfold ordered
  induction existing with
  | nil => rfl
  | cons head tail ih =>
    by_cases h : head = written <;> simp_all <;> omega

theorem as_many_as_asked (existing : List Nat) (written keep : Nat) :
    (kept existing written keep).length = min keep existing.length := by
  simp [kept, ordered_length]

/-- The others stay newest first, so `take` drops the oldest of them. -/
theorem others_newest_first (existing : List Nat) (written : Nat)
    (sorted : existing.Pairwise (· > ·)) :
    (existing.filter (· != written)).Pairwise (· > ·) :=
  sorted.filter _
