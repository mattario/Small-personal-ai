# Pocket Academic

An offline-first study app for notes, self-tests, mistake retesting, and basic
statistics. On Android, it also provides a local GGUF chat runtime.

## Current Android capabilities

- ARM64-only Android build (minimum Android 8.0 / API 26); inference uses llama.cpp
  on CPU with a 2,048-token context and up to four threads.
- Import a compatible GGUF model from device storage. Models are not bundled or
  downloaded. The app copies imported models into private storage and checks
  available RAM before loading; the estimate is approximate, and large models
  may still exceed a device's practical memory.
- Chat history and model metadata persist in a local SQLite database. The
  existing notes, quizzes, mistakes, and stats continue to use IndexedDB.
- PDF, DOCX, TXT, Markdown, and CSV documents can be imported. Text is
  extracted locally, split into page-aware chunks, and indexed in SQLite.
  The default chat prompt retrieves the top local excerpts and asks the model
  to cite them. Retrieval is lexical—not semantic—and may miss paraphrases or
  scanned text.
- A deterministic math engine evaluates arithmetic, parentheses, powers,
  roots, logarithms, trigonometry, and basic constants. Proposed answers can
  be checked independently and are persisted in SQLite.
- A deterministic binomial calculator reports exact or cumulative probabilities
  for independent, equal-probability trials (up to 1,000 trials). It does not
  cover other distributions or dependent events.
- Deterministic finance calculations include future value, present value,
  equal end-of-period loan payments, and net present value. Rates are per-period;
  NPV cash flows begin at time zero. Results are calculations, not financial
  advice.
- Source-derived fill-in-the-blank questions can be generated from indexed
  documents. Answers are checked against the source term deterministically;
  two consecutive correct attempts mark a question mastered.
- Android inference does not require a cloud API or network connection. The
  llama.cpp source is fetched during an Android build; model inference itself
  is local.

Independent verification of free-form natural-language answers against trusted
documents is **not implemented**. Assistant responses now include a persisted,
local lexical-overlap report against the exact excerpts retrieved for that
answer. The report shows possible matching passages per claim, but does not
verify that a passage supports or contradicts a claim; it is not an independent
fact-check. Answers with no matching excerpts should be reviewed manually. OCR
for scanned PDFs is also **not implemented**.
The model has not been retrained on user data; chat history is not model memory.
Do not treat generated answers or the lexical-overlap report as verified facts.

## Development

```sh
npm install
npm run dev
```

```sh
npm test
npm run build
```

## Android APK

The Android app is built with Capacitor. Install Node.js 24, the Android SDK,
and Java 21 or newer, then build a debug APK with:

```sh
npm run android:apk
```

The APK is written to `android/app/build/outputs/apk/debug/app-debug.apk`.
GitHub Actions also builds the debug APK on pushes and pull requests; download
it from the workflow run's `study-assistant-debug-apk` artifact. The Android
build requires the Android SDK, NDK 27.2.12479018, CMake 3.22.1, and Java 21.