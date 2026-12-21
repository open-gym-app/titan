# Titan species forms

The 12 titan species × 8 forms (hatchling, juvenile, then adult and titan for each of the
Power, Engine and Flow branches) are drawn as pixel blockouts on the dumbbell titan's
64 × 40 rig. A form replaces the pixels of `HEAD` (with `BROW`, `EYE` and `SMILE`), `LEG_L`
and `LEG_R`; every other part of `TitanSpritePixels.kt` moves by the form's anchors. See
`TitanFormArt.kt`.

- `gen.py` draws the forms and writes `forms.json` (and a QA `sheet.png`, not committed).
  It is the species design's own generator, copied as-is.
- `forms.json` holds every form's key (`species.stage[.branch]`, a storage contract), name,
  palette (ink slots `K B S L D W E M`, fixed in both themes), parts as 1-pixel-high runs,
  and anchors (`gearDy`, `faceDy`, `swimLift`, `shadowW`).
- `forms2kt.py` turns `forms.json` into
  `core/ui/src/main/kotlin/com/titan/core/ui/component/titan/TitanFormPixels.kt`, each part
  a compact run string. It refuses a run outside the rig's bounds (x 15..47, y 2..34), an
  unknown ink or part, and an outline that is not the theme's `#1A1A1A`.

To change the art, edit `gen.py` (or replace `forms.json` from the design) and regenerate:

```sh
python3 -I tools/titan-forms/gen.py tools/titan-forms
python3 -I tools/titan-forms/forms2kt.py tools/titan-forms/forms.json \
    core/ui/src/main/kotlin/com/titan/core/ui/component/titan/TitanFormPixels.kt
```

Never edit `TitanFormPixels.kt` by hand: `TitanFormsTest` checks it against `forms.json`,
pixel for pixel, and checks each form's English name against the design's. The names are
string resources (`titan_form_<species>_<stage>[_<branch>]`) in all four locales; a new
species needs its eight names there too.
