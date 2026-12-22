# FidelKeys · አማርኛ + English keyboard (Android, Jetpack Compose IME)

## Run it
1. Open the folder in **Android Studio (Koala+)**, let Gradle sync (JDK 17).
2. Run the `app` configuration on a device/emulator (API 26+).
3. In the app: **Setup → Open keyboard settings** → enable FidelKeys → **Choose keyboard**.
4. Core tests (no Android needed): `gradle :core:test` (or run from Android Studio).

## Architecture
```
core/  (pure Kotlin/JVM, unit-tested, portable to iOS/KMP/web)
  Fidel.kt               fidel vowel orders, labiovelars, homophone folding, Ethiopic numerals
  KeyModel.kt            KeyAction / KeyDef / KeyboardState + pre-built Layouts (Amharic, English, Symbols)
  Predictor.kt           Layout-independent prediction: indexed per-language dictionaries (binary-search prefix lookup), bigrams, learning, autocorrect
  KeyboardController.kt  the typing brain, talks to the editor through the TextSink interface
  Themes.kt / Settings.kt  theme specs (ARGB data), catalog, filters, settings model
app/   (Android shell)
  ime/FidelImeService.kt InputMethodService + ComposeView host, InputConnection <-> TextSink bridge
  ui/KeyboardView.kt     keyboard, toolbar, suggestion bar, vowel strip, gestures
  ui/Panels.kt           emoji + clipboard panels
  ui/ThemePreview.kt     live mini keyboard preview, ui/AppScreens.kt Setup / Themes / Settings
  SettingsStore, Engine, ClipboardHistory
```

## Fidel vowel mapping (the key data structure)
Unicode stores each fidel row as 8 consecutive code points, so the vowel strip is arithmetic:

| offset | +0 | +1 | +2 | +3 | +4 | +5 | +6 | +7 |
|---|---|---|---|---|---|---|---|---|
| order | ä | u | i | a | e | ə | o | wa |
| ለ (U+1208) | ለ | ሉ | ሊ | ላ | ሌ | ል | ሎ | ሏ |

`Fidel.forms(base)` returns those 8. Labiovelars (ቈ ቊ ቋ ቌ ቍ, ኰ…, ጐ…, ኈ…) are a separate table behind the `ʷ` button.

**Typing flow:** tap ለ → ለ is committed and the strip shows ለ ሉ ሊ ላ ሌ ል ሎ ሏ → tap a form to replace it. The strip then stays open: tap the same or another form again to append it (ሙ ሙ ሙ...). Typing any other key or moving the cursor closes it.

## Features map
Language toggle `EN`/`አ` + swipe the language name on the space bar (hold, then drag, moves the cursor) · independent AM/EN dictionaries · homophone-tolerant Amharic search (ሠላም finds ሰላም, ሱላ finds ሰላም) · English autocorrect with backspace-undo · learned words and bigrams · Ethiopic numerals (`፩` toggle, `፻` converts typed digits, e.g. 2024 → ፳፻፳፬) · double-space → `።` / `.` · space-bar cursor scrub · glide-left backspace · clipboard history · emoji panel with recents · **emoji by name** (type `fire` on the English layer and 🔥 appears in the suggestion bar; all ~1,900 emoji, names and keywords from Unicode CLDR; tap to replace the word; switch off in Settings; emoji the phone's font can't draw, e.g. newer ones on Android 10, are hidden) · one-handed mode · 64 themes (flat, gradient, raised-3D, glass/outline, denim-stitched, round typewriter keys, dark textured themes with key shadows, and per-key rainbow palettes), all in the default My Themes folder, with filter chips · optional 1-0 number row · scrollable suggestion bar · key height and haptics.
Long-press ሀ አ ደ ገ ጸ for ኀ ዐ ዸ ጘ ፀ. Digits on the English top row via long-press.

## Emoji names
`core/.../EmojiIndex.kt` searches `assets/dict/emoji.tsv` (emoji, name, keywords). Regenerate with `tools/build_emoji.py` (needs `npm i emojibase-data`).
Exact name/keyword matches are shown right after the typed word, words that merely start with it come last. Tests: `EmojiIndexTest`.

## Fonts
Fidel are drawn with a bundled **Noto Sans Ethiopic** (Regular + Medium, `res/font/`), so they look the same on every phone. SIL Open Font License 1.1, text in `licenses/NotoSansEthiopic-OFL.txt`.

## Performance notes
Dictionaries are frozen into sorted arrays (by word, homophone key and vowel-less skeleton key), so lookups are a binary search plus a scan of the matching range (about 1-3 ms for a single-letter prefix and microseconds beyond that, measured on a desktop JVM with 140k Amharic words). Loading happens on a background thread (`Engine`) and is swapped in atomically; learned words carry over. Heap cost of the full Amharic dictionary is roughly 30 MB.
Layouts and theme brushes are built once; keys draw their pressed state in the draw phase (no recomposition per tap); prediction is O(dictionary) on tiny seed lists. For 50k+ word dictionaries replace the scan in `Predictor.LangModel.suggest` with a trie/FST.

## GitHub build
1. Create an **empty** repo named `FidelKeys`, put `update_repo.bat` in this folder, double-click it (type a tag like `v1.0` at the end to publish a Release).
2. Actions builds tests + debug and release APKs. Download from the Release (or the run's artifact).
3. Optional signing secrets: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`. Without them the release APK uses the debug key.

## Privacy
Clipboard history and learned words stay in app-private storage; password fields disable suggestions and learning; clipboard items flagged sensitive are skipped.

## Dictionaries (generated)
`app/src/main/assets/dict/*.txt` are **generated** by `tools/build_dicts.py` from the Ge'ez Frontier Foundation data repository and the Amharic dictionary collection; hand-written seed lists live in `tools/seed/` and are merged in so everyday words keep their rank.

```
python3 tools/build_dicts.py --ge-ez <path>/data-master --dicts <path>/dictionaries-master
```
| output | contents |
|---|---|
| `am_words.txt` | ~140k Amharic words: KBT headwords + 600k words of definition/example prose (usage counts), DTW, Amsalu, NMSU-Say, Academy S&T and professional terms, every conjugated form from the Armbruster / Bender-Fulas verb tables, abbreviation expansions, both spellings of each homonym pair |
| `am_bigrams.txt` | ~22k next-word pairs (count >= 2, top 8 per word) mined from the KBT prose |
| `en_words.txt` | ~11k English words: seed list + English headwords of the bilingual dictionaries |

Amharic matching tolerances (data-driven, see `Fidel.homophoneKey`): ሀ/ሐ/ኀ/ኸ, ሰ/ሠ, አ/ዐ, ጸ/ፀ and the labialized ቈ ኰ ጐ ኈ vs ቆ ኮ ጎ ኆ all fold together, so typing ኾነ (old orthography) finds ሆነ, and only one spelling per homophone group is shown in the suggestion bar (the one you typed wins).

**Limits to know about:** the sources contain no chat/news text, so frequencies come from dictionary prose and skew formal; the seed lists and on-device learning correct this over time. The KBT text uses the older orthography (ኾነ); the build normalises the ኸ-series to ሀ-series so suggestions use modern spelling. Check the licence terms of the source dictionaries before publishing an APK that embeds word lists derived from them.


## iOS
See `ios/` (SwiftUI app + keyboard extension, XcodeGen) and the "Build iOS" GitHub workflow. Store submission steps for Google Play and the App Store are in `STORE_GUIDE.md`.
