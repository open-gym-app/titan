/-!
A field that still reads what it was shown writes back the stored figure,
although showing it rounds. Any other text is read as typed.

Model: `trim`, `reads` and `parse` are any functions, so the result holds for
every unit, locale and rounding.
-/

variable {Text Figure : Type} [DecidableEq Text]

def edited (trim : Text → Text) (reads : Figure → Text) (parse : Text → Option Figure)
    (text : Text) (stored : Option Figure) : Option Figure :=
  match stored with
  | some figure => if trim text = trim (reads figure) then some figure else parse text
  | none => parse text

theorem untouched_is_kept (trim : Text → Text) (reads : Figure → Text) (parse : Text → Option Figure)
    (figure : Figure) : edited trim reads parse (reads figure) (some figure) = some figure := by
  simp [edited]

theorem typed_is_read (trim : Text → Text) (reads : Figure → Text) (parse : Text → Option Figure)
    (text : Text) (figure : Figure) (changed : trim text ≠ trim (reads figure)) :
    edited trim reads parse text (some figure) = parse text := by
  simp [edited, changed]
