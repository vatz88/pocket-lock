# Pocket Lock

A tiny Android utility that locks the touchscreen so you can keep media apps like YouTube or Spotify playing in your pocket without accidental taps pausing, skipping, or opening something else.

## How to use

1. Open YouTube (or any app) and start playback.
2. Open **Pocket Lock** and grant **Display over other apps** when asked.
3. Tap **Lock touch**. A dim overlay covers the screen and blocks every touch.
4. Unlock by **long-pressing the bottom strip for ~2 seconds**, or by tapping **Unlock** in the notification.

Audio keeps playing while the overlay is up. Volume buttons still work for adjusting volume.

## Build & install

Requirements:

- Android Studio Ladybug+ / JDK 17+
- Android SDK 34

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Or open the project in Android Studio and run it on a phone or emulator (API 26+).

## Permissions

| Permission | Why |
| --- | --- |
| Display over other apps | Draws the full-screen touch-blocking overlay |
| Notifications | Shows an ongoing notification with a one-tap Unlock action |
| Foreground service | Keeps the lock active reliably while you switch apps |

## Notes

- Min SDK 26 / target SDK 34
- The overlay is intentional and visible so you always know touch is locked
- Unlock requires a deliberate 2-second hold so fabric in a pocket cannot release it
