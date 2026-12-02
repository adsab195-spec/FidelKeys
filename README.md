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
  Predictor.kt           Layout-independent prediction: per-language dictionaries, bigrams, learning, autocorrect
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

**Typing flow:** tap ለ → ለ is committed and the strip shows ለ ሉ ሊ ላ ሌ ል ሎ ሏ → tap a form to replace it (or just keep typing). Moving the cursor cancels the strip.

## Features map
Language toggle `EN`/`አ` (+ optional space-bar swipe) · independent AM/EN dictionaries · homophone-tolerant Amharic search (ሠላም finds ሰላም, ሱላ finds ሰላም) · English autocorrect with backspace-undo · learned words and bigrams · Ethiopic numerals (`፩` toggle, `፻` converts typed digits, e.g. 2024 → ፳፻፳፬) · double-space → `።` / `.` · space-bar cursor scrub · glide-left backspace · clipboard history · emoji panel with recents · one-handed mode · 17 themes with My/New tabs and filter chips · key height and haptics.
Long-press ሀ አ ደ ገ ጸ for ኀ ዐ ዸ ጘ ፀ. Digits on the English top row via long-press.

## Performance notes
Layouts and theme brushes are built once; keys draw their pressed state in the draw phase (no recomposition per tap); prediction is O(dictionary) on tiny seed lists. For 50k+ word dictionaries replace the scan in `Predictor.LangModel.suggest` with a trie/FST.

## GitHub build
1. Create an **empty** repo named `FidelKeys`, put `update_repo.bat` in this folder, double-click it (type a tag like `v1.0` at the end to publish a Release).
2. Actions builds tests + debug and release APKs. Download from the Release (or the run's artifact).
3. Optional signing secrets: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`. Without them the release APK uses the debug key.

## Privacy
Clipboard history and learned words stay in app-private storage; password fields disable suggestions and learning; clipboard items flagged sensitive are skipped.

## Replace the seed dictionaries
`app/src/main/assets/dict/*.txt` are small seed lists (`word frequency`). Drop in larger corpora for real use.
