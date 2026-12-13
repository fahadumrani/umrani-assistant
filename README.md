# Umrani Assistant

Siri-like Android voice assistant built for Fahad. Native Kotlin + Jetpack
Compose, white light theme with teal and orange accents.

## What it does

- Voice commands for phone tasks: calls (make, answer, reject, end), SMS,
  alarms, timers, torch, volume, brightness, open apps, music, navigation,
  prayer times, battery and time.
- No-touch Wi-Fi / Bluetooth / hotspot / mobile data / airplane mode /
  location switching through Shizuku, with one-tap system-dialog fallbacks
  when Shizuku is not running.
- Notifications read aloud and voice replies.
- SOS: say "madad" or press the button to SMS emergency contacts with a
  location link. SOS works in any voice.
- Lock-screen assistant surface with a Siri-style sound-wave animation
  drawn in code (teal to green to orange).
- Settings for voice, language (English, Urdu, Sindhi, Pashto, Punjabi),
  wake word, lock screen and battery saver.
- Gemini API key stored encrypted on the phone only.

## Build

GitHub Actions builds the debug APK on every push
(`.github/workflows/build-apk.yml`) and publishes it as a release.
Locally: JDK 21, Android SDK 36, `gradle assembleDebug`.

## Setup on the phone

1. Install the APK and grant the permissions it asks for.
2. Add a free Gemini API key in Settings (optional for offline tasks).
3. For no-touch toggles, install Shizuku, start it via wireless debugging,
   then allow permission on the app's Shizuku screen. Restarting the phone
   means starting Shizuku again.
4. Enable notification access to hear and reply to notifications.

---

## Features

- Wake word: "Hi"
- Voice commands (calls, SMS, alarm/timer, torch)
- Wi-Fi, Bluetooth, hotspot and mobile data controls via Shizuku
- SOS setup
- PIN and voice registration screens
- Offline voice commands

## How it works

A native Android voice assistant. The wake-word service listens for the word "Hi", then speech recognition turns commands into phone actions such as calls, SMS, alarms, torch and connectivity toggles. Shizuku is used for system-level controls where permitted.

## How to run

Build the APK with Android Studio or the GitHub Actions workflow, install it on the phone, grant the requested permissions, and enable the wake word in Settings.
