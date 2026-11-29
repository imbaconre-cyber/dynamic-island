# Dynamic Island

A clean, lightweight Dynamic Island overlay built for a Samsung Galaxy A21s (Android 12) with a top-left punch-hole camera.

No Play integrity checks, no account, no internet permission.

## Features

- Always-on black pill aligned to the camera cutout
- Notification previews: tap the pill to expand, auto-collapses after 3.5s
- Media session display with album art and progress
- In-app sliders for X/Y position, collapsed size, corner radius, and expanded size
- Boot receiver restarts the overlay after reboot
- Foreground service keeps it alive

## Defaults for SM-A217F

- X offset: `0 dp`, Y offset: `2 dp`
- Collapsed: `132 x 40 dp`, radius `20 dp`
- Expanded: `320 x 120 dp`

The camera cutout is at `x=0..50 dp`, `y=0..39 dp`. The pill starts at the very left edge and sits just below the top.

## Install / setup via ADB

```sh
ADB=/data/user/0/oc.app/files/engine/adb
$ADB -s localhost:37855 install -r app-debug.apk
$ADB -s localhost:37855 shell pm grant com.example.dynamicisland android.permission.SYSTEM_ALERT_WINDOW
$ADB -s localhost:37855 shell appops set com.example.dynamicisland SYSTEM_ALERT_WINDOW allow
$ADB -s localhost:37855 shell cmd notification allow_listener com.example.dynamicisland/com.example.dynamicisland.IslandNotificationListener
$ADB -s localhost:37855 shell cmd deviceidle whitelist +com.example.dynamicisland
$ADB -s localhost:37855 shell am start -n com.example.dynamicisland/.MainActivity
```

Then press **Start** in the app.

## Build

Pushes to `main` trigger GitHub Actions. Download the `dynamic-island-debug` artifact and install `app-debug.apk`.
