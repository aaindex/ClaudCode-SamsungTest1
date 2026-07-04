# ClaudCode-SamsungTest1

Native Android app for Samsung phones that displays live system usage:

- **CPU** — overall and per-core load (estimated from clock-frequency scaling, since Android blocks unprivileged access to `/proc/stat`), plus current GHz per core
- **RAM** — used / total with percentage
- **Storage** — used / total for internal storage
- **Battery** — level, temperature, charging state
- **Network** — live download/upload throughput
- **Uptime** — time since boot

Refreshes every 2 seconds. Dark One UI–style card layout. No special permissions required.

## Tech stack

- Kotlin
- Jetpack Compose (Material 3)
- Min SDK 26 (Android 8.0), target SDK 35

## Build & run

1. Open the project folder in Android Studio
2. Let Gradle sync
3. Connect your Samsung phone with USB debugging enabled
4. Press Run
