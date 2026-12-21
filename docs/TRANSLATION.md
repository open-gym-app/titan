# Translation

The languages the app ships in, the check that keeps the translations in step with the English, and each language's glossary.

## What ships

| Locale | Directory | Who gets it |
| --- | --- | --- |
| English | `values/` | everybody the three below do not cover |
| French | `values-fr/` | every French-speaking device — `fr-FR`, `fr-CA`, `fr-BE`, … |
| Spanish | `values-es/` | every Spanish-speaking device, Spain and Latin America alike |
| Brazilian Portuguese | `values-pt-rBR/` | `pt-BR`, and `pt-PT` too, below |

One `strings.xml` per module per locale, mirroring `values/`. A translated file keeps the base file's
section order and has a one-line header instead of its comments.

The list is declared in three places:

- `localeFilters` in `app/build.gradle.kts` drops every other language from the libraries the app
  packages.
- `generateLocaleConfig` writes Android 13's per-app language list from the directories that exist.
  `res/resources.properties` names `values/` as `en-US` for it.
- `SHIPPED_LANGUAGES` in `DefaultTemplateCatalogueImpl`: a default template counts as deleted only when
  no template carries its name in any shipped language. `DefaultTemplateCatalogueImplTest` fails until
  the list matches `:core:data`'s `values-*` directories.

### Which Portuguese

**Brazilian, with no generic `values-pt`.** The two diverge in this domain (*academia* against
*ginásio*, *você* against *tu*), and Brazil has most of the users. A `pt-PT` device gets Brazilian
Portuguese rather than English: Android 7 and later fall back to the siblings under `pt`. Add `pt-rPT` as
its own issue if a user asks for it.

## The pipeline

### The check

```bash
make translations-check              # every module, every locale
make translations-check LOCALE=fr    # one locale
make translations-check STRICT=1     # exit 1 on any finding
```

`tools/translations/check.py` reads every module's `values/strings.xml` and every
`values-<locale>/strings.xml` beside it, and reports per module and per locale:

| Finding | What it means |
| --- | --- |
| `missing` | a translatable base key with no translation — it falls back to English at runtime, silently |
| `extra` | a key with no base string (a rename that missed a file), or a `translatable="false"` string that got translated anyway |
| `plurals` | a `<plurals>` without a quantity the language selects, or carrying one it never does |
| `placeholders` | a `%1$s` the base does not have (a crash), or one of the base's that the translation dropped (a lost value) |
| `kind` | a `<string>` in one file and a `<plurals>` in the other |

Each plural form is held to the base form of the *same quantity*, and `many` to the base's `other`.

**It warns and never fails**, unless `STRICT=1`. CI writes each finding as an annotation on the pull
request, so a base string is not blocked on its three translations.

`lint.xml` agrees: `MissingTranslation` and `ImpliedQuantity` are warnings, and `ExtraTranslation` stays
fatal.

### Adding a base string

1. Add it to the module's `values/strings.xml`, following CONTRIBUTING.md's *Strings*
   section — a count is a `<plurals>`, an assembled sentence is a format string.
2. Add it to the module's `values-fr`, `values-es` and `values-pt-rBR` files, in the same
   section, with the `many` form on any plural. Hold it to the glossary below.
3. `make translations-check` — it should report nothing.

If you cannot translate it, leave it out of the locale files. Never paste the English: a missing key
falls back to it anyway *and* stays visible in the check.

### What is not translated

`translatable="false"` marks the strings that are marks rather than words, and the check
refuses them in a locale file:

- `app_name` — the product name.
- The drawn glyphs of the empty states and the record star (`*_glyph`): typographic marks the
  design uses in place of icons.
- The dashes that stand in for a reading that was never taken (`—`, `–`).
- The names of the apps a history is imported from (`import_source_*` in `:feature:settings`):
  Strong, Hevy, FitNotes, JEFIT, Fitbod and StrongLifts are their makers' names in every language.
  "Plain CSV" is Titan's own and is translated. The import guides also keep each app's menu labels
  (*Export Strong Data*, *Spreadsheet Export*) in the English those apps' screens show, so the
  words in the guide are the words on the button.

The joins (`%1$s · %2$s`, `", "`) are translatable on purpose: a separator belongs to a locale.

### Plural categories

Every `<plurals>` in every translated file carries `one`, `many` and `other`. All three languages select
`many` for round millions, and Android silently reads `other` when it is absent. The word is the same as
`other` in every case here.

- **French and Portuguese select `one` for 0 as well**: "0 série", "0 dia".
- **Eight base plurals carry no placeholder** (`stat_sets_short`, `pr_unit_reps`, the six
  `settings_count_*`), because the figure is drawn apart from the word. Lint's `ImpliedQuantity` flags
  them in French and Portuguese, where the singular is right for both numbers.

### Gender

- **The rarity bands** (*Rare*, *Epic*, …) name a band and do not agree with the item beside them. All
  three languages use the masculine: *Raro*, *Épico*; *Rare*, *Épique*.
- **"You found a %1$s · %2$s"** cannot know the collectible's gender, so the translations drop the
  article: *Vous avez trouvé : %1$s · %2$s*.

## Glossary

One word per term, throughout the app.

### French

*Vouvoiement* throughout — the app addresses the user as *vous*.

| English | French | Note |
| --- | --- | --- |
| set | **série** | |
| rep | **répétition**, *rép.* in a column | |
| superset | **superset** | the word French gyms use; no translation is current |
| PR, personal record | **record**, *record personnel* in full | the *PR* badge keeps its letters, as the drawn text a Voice Access user reads off it |
| streak | **enchaînement**; *N semaines d'affilée* for a counted one | **not *série*** — *série* is the set, and a French user would read *série de 5 jours* as five sets. *Enchaînement* is the noun (*Protection d'enchaînement*, *Enchaînement sauvé*); a count is phrased *d'affilée* (*5 semaines d'affilée*), which is how French says it |
| rest | **repos** | |
| template | **modèle** | |
| warm-up | **échauffement** | |
| workout, session | **séance** | one word for both; *entraînement* is the activity (*rappel d'entraînement*) |
| exercise | **exercice** | |
| lift, as in "your lifts" | **mouvement** | |
| drop set | **série dégressive** | |
| to failure | **à l'échec** | |
| quest | **quête** | |
| achievement | **succès** | |
| loot | **butin** | |
| collectible | **objet** | |
| plate | **disque** | |
| barbell, bar | **barre** | |
| dumbbell | **haltère** | masculine |
| volume | **volume** | |
| RPE, 1RM, XP | unchanged | |

**The set-type markers.** The set-number cell draws one letter, and in English each is its
label's initial. In French *Échauffement* and *Échec* share one, so the failure set draws
**X** (a mark for "failed" that needs no letter) and the warm-up keeps **É**; the drop set is
**D** (*dégressive*) and the interval **I**. Spanish and Portuguese have no collision:
*C·D·F·I* and *A·D·F·I*.

### Spanish

*Tú* throughout, and generic Spanish (`values-es`, no region): the vocabulary in scope does
not diverge meaningfully between Spain and Latin America, and one file is one file to
maintain. *Serie* and *racha* do not collide, so Spanish is spared the French problem.

| English | Spanish | Note |
| --- | --- | --- |
| set | **serie** | |
| rep | **repetición**, *reps* in a column | |
| superset | **superserie** | |
| PR, personal record | **récord**, *récord personal* in full | |
| streak | **racha** | |
| rest | **descanso** | |
| template | **plantilla** | |
| warm-up | **calentamiento** | |
| workout | **entrenamiento** | |
| session | **sesión** | both words are native; the app keeps the distinction the English draws |
| exercise | **ejercicio** | |
| drop set | **serie descendente** | |
| to failure | **al fallo** | |
| quest | **misión** | |
| achievement | **logro** | |
| loot | **botín** | |
| collectible | **coleccionable** | |
| plate | **disco** | |
| barbell, bar | **barra** | |
| dumbbell | **mancuerna** | |

### Brazilian Portuguese

***Você* throughout** — recorded here because mixing registers across screens is the most
visible way a translation reads as machine-made, and *tu* is what a European file would use.

| English | Portuguese | Note |
| --- | --- | --- |
| set | **série** | |
| rep | **repetição**, *reps* in a column | |
| superset | **bi-set** | the common Brazilian gym term; the literal *superconjunto* is not what anyone says. The badge draws *BS A1* to match. Worth a native lifter's confirmation |
| PR, personal record | **recorde**, *recorde pessoal* in full | |
| streak | **sequência** | |
| rest | **descanso** | |
| template | **modelo** | |
| warm-up | **aquecimento** | |
| workout, session | **treino** | one word for both — *sessão* is not what a Brazilian gym calls one |
| exercise | **exercício** | |
| weight, of a set | **carga** | *peso* is body weight |
| drop set | **drop set** | used as-is in Brazilian gyms |
| to failure | **até a falha** | |
| quest | **missão** | |
| achievement | **conquista** | |
| loot | **item** | *Itens recentes*; *loot* is gamer slang the notification channel should not use |
| plate | **anilha** | |
| barbell, bar | **barra** | |
| dumbbell | **halter** | |
| Health Connect | **Conexão Saúde** | Google's own Brazilian name for it; French *Santé Connect*, Spanish unchanged |

## The store listing

The Play listing is translated too, in `fastlane/metadata/android/` (see its README), with screenshots
captured in each language. The copy is held to the glossary above like any string in the app, and quotes
a screen by the title that screen has in that language.

## Checking a screen

The check proves every key exists, not that a label still fits its button. That needs a device:

```bash
adb shell settings put system font_scale 2.0          # make a11y-font-scale
adb shell am start -a android.settings.LOCALE_SETTINGS # then pick the language
```

French runs some 15–20% longer than English and Spanish 20–25%, so truncation shows up at 2× first. Walk
every screen in docs/ACCESSIBILITY.md's list. A label that fits only in English is a layout defect, not a
reason to shorten the translation. The debug build's `en-XA` pseudolocale, about 30% longer, finds those
before a translation does.
