/-!
Of the 100 hatch rolls, each rarity takes exactly its weight and none is left
over. Of the 1000 drop rolls, each takes its weight and 800 drop nothing.

Model: `band` walks the weights as both Kotlin loops do. The rarities are
numbered from 0, commonest first.
-/

def band (roll : Nat) : List Nat → Option Nat
  | [] => none
  | weight :: rest => if roll < weight then some 0 else (band (roll - weight) rest).map (· + 1)

def share (total : Nat) (weights : List Nat) (rarity : Option Nat) : Nat :=
  ((List.range total).filter fun roll => band roll weights == rarity).length

def hatch : List Nat := [50, 28, 15, 6, 1]
def drop : List Nat := [100, 60, 30, 8, 2]

theorem hatch_shares : [some 0, some 1, some 2, some 3, some 4].map (share 100 hatch) = hatch := by decide

theorem hatch_always_gives : share 100 hatch none = 0 := by decide

set_option maxRecDepth 20000 in
theorem drop_shares : [some 0, some 1, some 2, some 3, some 4].map (share 1000 drop) = drop := by decide

set_option maxRecDepth 20000 in
theorem drop_gives_nothing_otherwise : share 1000 drop none = 800 := by decide
