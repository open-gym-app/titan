/-!
A figure typed in one unit system reads in the other within half of the last
digit shown, plus half a storage unit, of what was typed, and is logged as
exactly the figure that was typed.

Model: figures are integers in a unit fine enough to make both the last digit
shown (`digit`) and the storage unit (`unit`) whole, such as 0.0001 mg, where
0.01 lb is 45359237. Showing rounds to a multiple of `digit`, storing to a
multiple of `unit`, both to the nearest. Assumes the `Double` arithmetic of the
formats rounds to the same multiples, which the Kotlin check samples. A field is
its text and, once filled in, the figure and text it was filled in with.
-/

def nearest (step x : Int) : Int := (2 * x + step) / (2 * step) * step

theorem nearest_is_near (step x : Int) (positive : 0 < step) :
    2 * (nearest step x - x) ≤ step ∧ 2 * (x - nearest step x) ≤ step := by
  unfold nearest
  have split := Int.mul_ediv_add_emod (2 * x + step) (2 * step)
  have low := Int.emod_nonneg (2 * x + step) (show 2 * step ≠ 0 by omega)
  have high := Int.emod_lt_of_pos (2 * x + step) (show 0 < 2 * step by omega)
  have same : 2 * step * ((2 * x + step) / (2 * step)) =
      2 * ((2 * x + step) / (2 * step) * step) := by
    rw [Int.mul_assoc, Int.mul_comm step]
  omega

theorem shown_is_near_what_was_typed (digit unit typed : Int) (hd : 0 < digit) (hu : 0 < unit) :
    2 * (nearest unit (nearest digit typed) - typed) ≤ digit + unit ∧
      2 * (typed - nearest unit (nearest digit typed)) ≤ digit + unit := by
  have shown := nearest_is_near digit typed hd
  have stored := nearest_is_near unit (nearest digit typed) hu
  omega

structure Field where
  text : String
  shown : Option (Int × String)

def readField (parse : String → Option Int) (field : Field) : Option Int :=
  match field.shown with
  | some (value, text) => if field.text = text then some value else parse field.text
  | none => parse field.text

def switch (parse : String → Option Int) (format : Int → String) (field : Field) : Field :=
  match readField parse field with
  | some value => ⟨format value, some (value, format value)⟩
  | none => ⟨field.text, none⟩

theorem logged_is_what_was_typed (parse parse' : String → Option Int) (format : Int → String)
    (field : Field) (value : Int) (typed : readField parse field = some value) :
    readField parse' (switch parse format field) = some value := by
  unfold switch
  rw [typed]
  simp [readField]
