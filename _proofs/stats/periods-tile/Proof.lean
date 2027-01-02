/-!
`preceding` of a snapped period ends the day before it, is as long, and is
snapped itself. `trailing` spans exactly the weeks asked for and holds its last
day.

Model: days since 1970 as integers, `monday d` as in `weeks-open-on-monday`.
-/

def monday (d : Int) : Int := d - (d + 3) % 7

theorem preceding_tiles (first last : Int) :
    let start := monday first
    let stop := monday last + 6
    let length := ((stop - start) / 7 + 1) * 7
    let before := start - length
    length = stop - start + 1 ∧ (start - 1) - before = stop - start ∧ monday before = before ∧
      monday (start - 1) + 6 = start - 1 := by
  simp only [monday]
  omega

theorem trailing_spans_the_weeks (weeks last : Int) :
    let start := monday last - (weeks - 1) * 7
    let stop := monday last + 6
    stop - start + 1 = weeks * 7 ∧ monday start = start ∧ last ≤ stop ∧ monday last ≤ last := by
  simp only [monday]
  omega
