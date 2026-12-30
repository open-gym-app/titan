/-!
The SQL bucket `d - (d + 3) % 7` of a day since 1970 is the Monday that opens
its week, so the database and `TrainingWeek.startOf` cut the same weeks.

Model: days are integers. Day 0 was a Thursday, so `d` is a Monday when
`(d + 3) % 7 = 0`. SQLite truncates toward zero where Lean's `%` does not; they
agree on `d ≥ 0`, which the queries require.
-/

def bucket (d : Int) : Int := d - (d + 3) % 7

theorem is_a_monday (d : Int) : (bucket d + 3) % 7 = 0 := by unfold bucket; omega

theorem opens_the_week (d : Int) : bucket d ≤ d ∧ d < bucket d + 7 := by unfold bucket; omega

theorem is_the_only_one (d m : Int) (monday : (m + 3) % 7 = 0) (week : m ≤ d ∧ d < m + 7) :
    m = bucket d := by unfold bucket; omega
