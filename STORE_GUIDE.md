# FidelKeys – app description and store distribution guide

## About the app
**FidelKeys** is a free, ad-free Amharic keyboard for Android and iOS.
- Full fidel grid: every letter, including ሐ ሠ ዐ ኀ ፀ, is a real key. Tap a letter, then pick its vowel order from the strip.
- **Smart phonetic typing**: type `dehina negn` and get ደህና ነኝ. It uses an Amharic dictionary and next-word data to choose the right spelling.
  Rules: `hA hu hi ha he h ho` = ሀ ሁ ሂ ሃ ሄ ህ ሆ · `kE` = ከ · `kua` = ኳ · double a letter for its strong twin: `tt pp kk zz cc ss` = ጠ ጰ ኸ ዠ ጨ ጸ.
  Raw Latin text is always one tap (first suggestion) or one backspace away.
- Word prediction and next-word suggestions, smart punctuation, key popups, haptics, key sound, number row, toolbar toggles, quick settings panel.
- Themes, a Custom Theme Studio (colors, gradients, photo backgrounds with crop/blur/opacity), clipboard history, emoji.
- Private: typing stays on the device. No accounts, no analytics, no network access needed.

**Short description (80 chars):** Amharic keyboard with smart phonetic typing, prediction and custom themes.

**Keywords (iOS, 100 chars):** amharic,ethiopia,fidel,keyboard,ግዕዝ,አማርኛ,phonetic,transliteration,ethiopic,themes

## Android – Google Play
1. **Developer account**: one-time US$25 fee at play.google.com/console. New personal accounts must run a closed test with at least 12 testers for 14 days before production (check the current rule in Play Console).
2. **Signing**: create an upload keystore once and keep it safe:
   `keytool -genkey -v -keystore upload.jks -alias upload -keyalg RSA -keysize 2048 -validity 10000`
   Turn on **Play App Signing** when creating the app. Google holds the final signing key.
3. **Build an AAB** (Play needs a bundle, not an APK): `./gradlew :app:bundleRelease` with your keystore in the release signing config. Store the keystore (base64) and passwords as GitHub Secrets if you build in CI.
4. **Store listing**: title, short and full description (above), 512x512 icon, 1024x500 feature graphic, at least 2 phone screenshots.
5. **Policies for keyboards**:
   - A **privacy policy URL** is required. State that nothing typed leaves the device.
   - **Data safety form**: if nothing is collected or shared, answer "no data collected".
   - Complete the content rating questionnaire, target audience and the ads declaration (no ads).
6. **Release path**: Internal testing → Closed testing → Production. Review usually takes from a few hours to several days.
7. Bump `versionCode` for every upload.

## iOS – Apple App Store
The project is in `ios/` (SwiftUI container app + keyboard extension, generated with XcodeGen from `ios/project.yml`).
1. **Apple Developer Program**: US$99 per year. You need a Mac with Xcode for the final signing and upload (or a CI service with a macOS runner).
2. **Identifiers** (developer.apple.com → Certificates, Identifiers & Profiles):
   - App ID `app.fidelkeys.ios` and extension ID `app.fidelkeys.ios.keyboard`.
   - App Group `group.app.fidelkeys` enabled on both IDs (it shares the settings between app and keyboard).
   Change these names in `ios/project.yml`, `Prefs` (Settings.swift) and the two `.entitlements` files if you use your own prefix.
3. **Open the project**: `cd ios && xcodegen generate && open FidelKeys.xcodeproj`. Pick your Team under Signing & Capabilities for both targets.
4. **Test on a device**: Settings → General → Keyboard → Keyboards → Add New Keyboard → FidelKeys.
5. **Archive and upload**: Product → Archive → Distribute App → App Store Connect. Use **TestFlight** first for testers.
6. **App Store Connect listing**: name, subtitle, description, keywords, support URL, privacy policy URL, screenshots (the current required iPhone sizes are listed in App Store Connect), age rating.
7. **Privacy**: the keyboard does not request Full Access (`RequestsOpenAccess` is false), so Apple's "App Privacy" answer is "Data Not Collected". Full Access is needed only for haptics. If you enable it, explain in the description that nothing is sent anywhere.
8. **Review notes**: tell the reviewer how to enable the keyboard (step 4) and that the app works without network access. Keyboard apps must also include a visible way to switch keyboards (the 🌐 key does this).
9. Review usually takes 1-3 days.

## iOS port status (be aware)
The iOS code is a first version: Amharic and English layouts, phonetic conversion, dictionary suggestions, quick settings, key popups, haptics and sound. It has **not been compiled or tested on a device** by the author of this change. Not yet ported: custom themes and the Theme Studio, clipboard history, emoji panel, bigram next-word data. Expect to fix a few compile errors on the first Xcode build.
