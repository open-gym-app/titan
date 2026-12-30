/-!
Every branch of `NextLoadEngine.suggest` prescribes a weight and a rep count
that `SetValidator` admits.

Model: `weight` and `reps` are the judged ones, which `judge` takes only from
sets inside the bounds; a bodyweight set has no weight to bound. `heavier` is
whatever `Rack.increase` answers and `target` whatever `Rack.scale` loads before
its `coerceAtMost(weight)`. Assumes `target` is positive, which holds because it
is a loaded bar or at least one step, and that `RepRange` stays in 1 to 10000.
-/

def maxReps : Int := 10000
def maxWeight : Int := 10000000000

structure Suggestion where
  weight : Int
  reps : Int

def loggable (s : Suggestion) : Prop :=
  0 < s.weight ∧ s.weight ≤ maxWeight ∧ 1 ≤ s.reps ∧ s.reps ≤ maxReps

def addRep (weight reps : Int) : Suggestion :=
  if reps < maxReps then ⟨weight, reps + 1⟩ else ⟨weight, reps⟩

def increase (weight reps low : Int) (heavier : Option Int) : Suggestion :=
  match heavier with
  | some h => if h ≤ maxWeight then ⟨h, low⟩ else addRep weight reps
  | none => addRep weight reps

def deload (weight target low : Int) : Suggestion := ⟨min target weight, low⟩

theorem add_rep_is_loggable (weight reps : Int) (hw : 0 < weight ∧ weight ≤ maxWeight)
    (hr : 1 ≤ reps ∧ reps ≤ maxReps) : loggable (addRep weight reps) := by
  unfold addRep loggable
  split <;> simp_all <;> omega

theorem increase_is_loggable (weight reps low : Int) (heavier : Option Int)
    (hw : 0 < weight ∧ weight ≤ maxWeight) (hr : 1 ≤ reps ∧ reps ≤ maxReps)
    (hl : 1 ≤ low ∧ low ≤ maxReps) (up : ∀ h, heavier = some h → weight < h) :
    loggable (increase weight reps low heavier) := by
  unfold increase
  split
  · next h =>
    have := up h rfl
    split
    · next fits => exact ⟨by simp; omega, fits, hl.1, hl.2⟩
    · exact add_rep_is_loggable weight reps hw hr
  · exact add_rep_is_loggable weight reps hw hr

theorem deload_is_loggable (weight target low : Int) (hw : 0 < weight ∧ weight ≤ maxWeight)
    (ht : 0 < target) (hl : 1 ≤ low ∧ low ≤ maxReps) : loggable (deload weight target low) := by
  unfold deload loggable
  simp only
  omega

theorem repeat_is_loggable (weight high : Int) (hw : 0 < weight ∧ weight ≤ maxWeight)
    (hh : 1 ≤ high ∧ high ≤ maxReps) : loggable ⟨weight, high⟩ :=
  ⟨hw.1, hw.2, hh.1, hh.2⟩
