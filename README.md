# SquareSwype

**SquareSwype** is a **100% offline, privacy-first Android keyboard (IME)** built around **ClearFlow-style 5-row orthogonal swipe grids** across **7 languages**: English, Hebrew, Arabic, German, Russian, French, and Spanish.

It enforces privacy at the OS level—declaring **zero `INTERNET` or `ACCESS_NETWORK_STATE` permissions** and `android:allowBackup="false"`—so your keystrokes, personal words, clipboard history, and voice dictation never leave your device.

---

## Features

### 1. ClearFlow-Optimized Multilingual Swipe Layouts
Inspired by Gboard's **ClearFlow US** layout (*Smith, Bi & Zhai, CHI 2015 / Stony Brook University*), SquareSwype replaces wide 3-row layouts with compact 5-row square grids plus a dedicated wide bottom spacebar and a single bottom-row `🌐` language switcher:

| Language | Grid | Keys | Highlights |
| :--- | :---: | :---: | :--- |
| **English (`ClearFlow US`)** | `4-6-6-6-4` | 26 | Exact ClearFlow US letter layout (`qwcj` / `yohevu` / `xrtalb` / `fsindz` / `pmgk`) |
| **Hebrew (`ClearFlow HE`)** | `4-5-5-4-4` | 22 | Smart **Auto-Sofit** (`כ/מ/נ/פ/צ` → `ך/ם/ן/ף/ץ`), long-press final forms, **5,760+ words** incl. Israeli slang, and dynamic **`אותיות קישור` (`משה וכלב`)** clitic prefix decoding (`מ, ש, ה, ו, כ, ל, ב` + compound prefixes) |
| **Arabic (`ClearFlow AR`)** | `5-7-6-7-5` | 30 | Includes dedicated **`ة`** & **`ى`**, centered **`ال`** core, **Auto-Hamza** restoration (`أ/إ/آ/ؤ/ئ`), and long-press Hamza/`لا`/Harakat |
| **German (`ClearFlow DE`)** | `4-6-6-6-4` | 26 | Optimized for German bigrams (`en, er, ch, de, st, in`) with **Auto-Umlaut / `ß`** restoration (`uber → über`, `strase → straße`) |
| **Russian (`ClearFlow RU`)** | `5-7-6-7-6` | 31 | Optimized Cyrillic grid with **Auto-`ё`/`ъ`** restoration, `₽`/`«»` symbols, and full Cyrillic Shift |
| **French (`ClearFlow FR`)** | `4-6-6-6-4` | 26 | Optimized for French bigrams (`es, le, de, en, re, te, on`) with **Auto-Accents / `ç` / `œ`** restoration |
| **Spanish (`ClearFlow ES`)** | `5-6-6-6-4` | 27 | Dedicated **`ñ`** key, **Auto-Accents** (`á/é/í/ó/ú`), and `¿`/`¡` quick shortcuts |

Use **Settings → Active Languages** to toggle which languages cycle when tapping `🌐`.

### 2. Fast On-Device SHARK2 Gesture Engine & Custom Dictionary
- Multi-channel **SHARK2** (Location + Shape + Exact Endpoint Precision + Frequency Prior) swipe decoder running 100% locally in Kotlin.
- **Add Custom Words**:
  - Tap **`+ word`** directly in the keyboard toolbar whenever you tap-type a new word.
  - Manage single or batch words per language in the **Dictionary** tab—automatically synced to the live system keyboard.

### 3. Smart Backspace Word Deletion, Cursor Navigation & Input Field Detection
- **Swipe left from `⌫`** to delete entire words one by one with live back-and-forth word scrubbing and a **1-tap `Undo` chip**.
- **Spacebar Cursor Tracking**: Slide left or right across the **Spacebar** to smoothly move the text cursor character-by-character.
- **Cursor Arrow Pad**: Tap the toolbar **`✛` Cursor Arrows** button for press-and-hold **`◀ ▲ ▼ ▶`** navigation, **Start / End of line**, **Word Left / Right**, **Select** mode toggle, and **Copy / Cut / Paste**.
- **Smart Field & Inline Email/URL Detection** *(toggleable in Settings)*: Automatically detects Email, Web/URL, and Number input fields from Android `EditorInfo`—and dynamically detects emails (`user@…`) or web addresses (`https://…`, `www.…`, `domain.com`) while typing inside any text field—offering contextual `@` / `/` / `.com` keys, quick domain chips, and auto-switching numeric fields to the 3×4 Numpad.
- Optional **Hold Backspace deletes whole words** toggle in **Settings**.

### 4. Thumb-Key-Style One-Handed Mode, Adaptive Themes & Long-Press Tuning
- **One-Handed Mode**: 1-tap toolbar toggle docks the keyboard left or right (configurable **66%–90%** width, default **78%**) with live side-gutter buttons to **Expand (`⤢`)**, **Flip Side (`←`/`→`)**, and **Resize (`+`/`−`)**, plus a **Bottom Thumb Lift (`0–36 dp`)** slider and automatic full-width expansion in landscape.
- **8 Keyboard Themes + System Dark/Light Auto-Switching**: **System Dynamic** (Material You), **AMOLED Black**, **Midnight Indigo**, **Emerald Forest**, **Warm Sunset**, **Crisp Daylight**, **Mint Light**, and **Warm Sand**. Enable **Auto-switch with System Dark / Light mode** to pick independent Dark and Light themes that follow Android's system appearance automatically.
- **Most-Used Core Key Markers & Letter Frequency Heatmap**: Highlights the top 9 high-frequency anchor letters per language (**Tinted**, **Outline**, or **Off**) plus an optional **Usage Frequency Heatmap** shading every key proportionally to its language frequency.
- **1-Tap Keyboard Settings (`⚙`) & Configurable Long-Press Duration (`180–800 ms`)**: Open Settings directly from the top-left of the keyboard toolbar and tune popup, backspace-hold, and spacebar timing in **Settings**.

### 5. Mandatory Local Clipboard & Strictly Offline Voice
- **Local Clipboard Manager**: Inline keyboard drawer with history, **Pin/Unpin**, one-tap **Paste**, **Select All / Copy / Cut / Paste** quick actions, and Android `EXTRA_IS_SENSITIVE` protection so passwords and OTPs are never saved.
- **Strictly Offline Voice Dictation**: Inline waveform overlay powered exclusively by Android's `SpeechRecognizer.createOnDeviceSpeechRecognizer()` (API 33+, zero cloud fallback), plus a local **ONNX** model import slot in **Settings**.
- **Offline Hebrew dictation on any Android version (nightly)**: import the [ivrit.ai streaming Zipformer](https://huggingface.co/ivrit-ai/zipformer2-66m-streaming-he) (`sherpa-onnx/` folder: `encoder.int8.onnx`, `decoder.int8.onnx`, `joiner.int8.onnx`, `tokens.txt`, ~70 MB) through **Settings → Local ONNX Slot → Import ONNX Files**. Hebrew dictation then streams the mic through [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) on the phone and commits each phrase as you pause. The app still has no `INTERNET` permission: download the files with your browser, then import them.

---

## Privacy Guarantees

- **Zero network permissions** in `app/src/main/AndroidManifest.xml` (only `RECORD_AUDIO` and `VIBRATE`).
- `android:allowBackup="false"` prevents local clipboard history and personal words from syncing to cloud backups.
- All dictionaries, gesture decoding, clipboard storage, and settings remain strictly in app-private storage.

---

## Building & Testing

### Prerequisites
- Android Studio (AGP 9.5+ / JDK 11+ / Android SDK 37)
- Android device or emulator running Android 8.0+ (API 26+; API 33+ for system on-device speech recognition)

### Run Unit Tests
```bash
./gradlew :app:testDebugUnitTest
```

### Build & Install Debug APK
```bash
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### Enable System-Wide
1. Open **SquareSwype** on your device (includes an embedded in-app test pad you can swipe on immediately).
2. Tap **1. Enable SquareSwype ClearFlow** to turn it on in Android Input Method settings.
3. Tap **2. Switch** to set it as your active keyboard.
4. Optionally tap **3. Grant** for offline microphone dictation.

---

## Project Structure

```text
app/src/main/
├── assets/dicts/                 # Bundled offline frequency dictionaries (en, he, ar, de, ru, fr, es)
├── res/xml/method.xml            # Android IME metadata & 7 language subtypes
└── java/com/example/squareswype/
    ├── MainActivity.kt           # Companion app: Setup/Sandbox, Layouts, Dictionary, Settings
    ├── data/
    │   ├── ClearFlowLayouts.kt   # 7 ClearFlow grids + language-specific symbol layers
    │   ├── KeyboardLanguage.kt   # Language metadata & script/diacritic normalizers
    │   └── KeyboardPreferences.kt# Local offline preferences
    ├── engine/
    │   ├── OfflineDictionary.kt  # Bundled + local synced personal dictionary
    │   └── Shark2Decoder.kt      # Multi-channel SHARK2 decoder + Hebrew clitic synthesis
    ├── clipboard/
    │   └── LocalClipboardManager.kt
    ├── voice/
    │   ├── OfflineVoiceEngine.kt # Strict on-device ASR + local ONNX slot
    │   └── HebrewZipformerEngine.kt # sherpa-onnx streaming Hebrew ASR (ivrit.ai Zipformer)
    ├── ime/
    │   ├── SquareSwypeImeService.kt
    │   ├── KeyboardController.kt
    │   └── ClearFlowKeyboardView.kt
    └── ui/theme/
        └── KeyboardThemes.kt     # 8 keyboard color palettes
```

---

## License

SquareSwype is licensed under the **GNU General Public License v3.0 or later (`GPL-3.0-or-later`)** — see [LICENSE](LICENSE) for details.

- The English **ClearFlow US** layout is in the public domain (*Stony Brook University / ClearFlow*).
- The Hebrew, Arabic, German, Russian, French, and Spanish ClearFlow layouts, offline dictionaries, and clean-room Kotlin SHARK2 + Hebrew clitic decoder are original to SquareSwype.

