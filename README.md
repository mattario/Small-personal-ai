# Study Assistant

An offline-first study app for notes, self-tests, mistake retesting, and basic statistics.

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
it from the workflow run's `study-assistant-debug-apk` artifact.