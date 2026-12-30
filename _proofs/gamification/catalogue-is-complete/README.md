# The catalogues hold what the game asks them for

## Statement

Every rarity an egg can hatch into has a species, every food has a positive fuel, and no two entries of a catalogue share the key they are stored under. So hatching and feeding never fail on the catalogue, and a stored key names one entry.

## Proof

The catalogues are constants, so each claim is a finite check: the species of each rarity in `HatchRates.WEIGHTS`, the fuel of each entry of kind `FOOD`, and the size of each set of keys against the size of its list. The check below does it on the catalogues themselves. ∎

## Check

`CatalogueProof` goes through every entry.
