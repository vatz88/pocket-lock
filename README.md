# Touch Lock

A tiny Android utility that locks the touchscreen so you can keep media apps like YouTube or Spotify playing in your pocket without accidental taps pausing, skipping, or opening something else.

## Download

Install the signed release APK:

**[releases/TouchLock-1.3.1.apk](./releases/TouchLock-1.3.1.apk)**

1. Download the APK to your phone
2. Open it and allow install from that source if Android asks
3. Open **Touch Lock** → allow **Display over other apps**
4. Tap **Add tile to Quick Settings** (or edit the shade and drag **Touch Lock** in)

## How to use

1. Open YouTube (or any app) and start playback
2. Pull down Quick Settings and tap the **Touch Lock** tile (same panel as Airplane / Hotspot)
3. The screen stays fully visible — no dimming or labels — but every touch is blocked
4. Unlock by **holding anywhere for ~2 seconds** (a halo fills above your finger), tapping the tile again, or **Unlock** in the notification

Volume buttons still work while locked.

## Build from source

Requirements: JDK 17+, Android SDK 34

```bash
# Optional: copy and fill in signing config for a release build
cp keystore.properties.example keystore.properties

./gradlew assembleRelease   # signed release (needs keystore.properties)
./gradlew assembleDebug     # debug build
```

Outputs:

- Release: `app/build/outputs/apk/release/app-release.apk`
- Debug: `app/build/outputs/apk/debug/app-debug.apk`

## Permissions

| Permission | Why |
| --- | --- |
| Display over other apps | Draws the invisible touch-blocking overlay |
| Notifications | Ongoing notification with a one-tap Unlock action |
| Foreground service | Keeps the lock active while you switch apps |

## Notes

- Min SDK 26 / target SDK 34
- Version 1.3.1 — release build is R8-minified and signed
- Quick Settings tile toggles lock like Airplane mode / Hotspot
- Screen stays on while touch lock is active
- Overlay unlock requires a deliberate 2-second hold so fabric cannot release it
