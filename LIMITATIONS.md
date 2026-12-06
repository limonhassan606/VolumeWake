# Known device limitations

Honest list of what can and cannot be guaranteed. Android vendors differ a lot.

## Hardware / system limits
1. **A phone that is fully powered off cannot be turned on with the volume keys.** VolumeWake only works
   while Android is running (screen off / Doze / locked is fine). Use the hardware boot combo
   (usually hold Volume Down + plug USB, or Volume Up + Volume Down) for a cold start.
2. **Before the first unlock after a reboot** (Direct Boot) the app starts, but some OEMs delay accessibility
   services and the media session until you unlock once with PIN/pattern.
3. **Secure lock screen:** VolumeWake can *wake* the screen and *lock* it; it cannot bypass your PIN, pattern or biometrics.
4. **Face Unlock / “Lift to wake”** can behave differently when the screen is woken by software; some OEMs treat it as a non-user wake.

## Volume-key delivery with the screen off
5. The accessibility key filter is the reliable path. On some firmware (some ColorOS/OriginOS/MIUI builds) the system stops
   dispatching keys to accessibility services after several minutes of deep sleep. The fallback `MediaSession` path
   then takes over, but it only reports volume "adjust" events: **long-press and "both keys" are less precise**, and
   if the media volume is already at its max/min the key may not generate an event.
6. **Normal volume blocking** (Triggers → block volume change) only works through the accessibility path.
7. While on a **call** or while **other media** plays, triggers are intentionally disabled (configurable).
8. The silent keep-alive audio is an **active media session**: it can occupy the lock-screen media widget and may
   interrupt "audio focus" aware apps. Turn *Keep-alive audio* off if it bothers you (key reliability may drop).

## Android version notes
9. **Android 13+ sideloaded apps** need *Allow restricted settings* before accessibility can be enabled (see README).
10. **Android 14+** requires the foreground-service type to be declared; VolumeWake uses `mediaPlayback`.
11. **Android 15+** may refuse to start `mediaPlayback` foreground services from the BOOT_COMPLETED broadcast.
    VolumeWake then restarts when the accessibility service connects or when you open the app.
12. **Android 12+ exact alarms** are not used; the watchdog uses inexact `setAndAllowWhileIdle`, so a killed service can take up to
    several minutes to come back in deep Doze.

## OEM specifics
13. **Realme / OPPO / OnePlus (ColorOS/OxygenOS):** requires Auto-start *and* "Allow background activity", battery set to *Unrestricted*,
    and the app *locked* in Recents. "Freeze/Deep optimization" features in the Battery menu can still kill it.
14. **Xiaomi / Redmi / POCO (MIUI/HyperOS):** needs Autostart, Battery saver = *No restrictions*, and "Display pop-up windows while running in background" for overlays.
15. **Samsung One UI:** remove VolumeWake from *Sleeping apps / Deep sleeping apps* and set battery to *Unrestricted*.
16. **Vivo / iQOO (Funtouch/OriginOS):** *High background power consumption* and *Autostart* must be allowed.
17. OEM deep links are best-effort: component names change between firmware versions. When a link fails, the app falls back to the app-info page and shows text instructions.

## Optional features
18. **Proximity wave** needs a proximity sensor; some phones only report it while the screen is on. Wake-up sensor variants are preferred, but not every phone has one.
19. **Shake** and **proximity** may cause occasional accidental wake-ups in a pocket; the sensitivity can be lowered.
20. **Double-tap to wake** is a system feature; VolumeWake only gives guidance to the right settings page.
21. **Floating button** uses the overlay permission when granted, otherwise an accessibility overlay; some apps (banking, secure windows) hide overlays.
22. **Screenshot** global action requires Android 9+ and may be blocked by secure content.

## Battery
23. Typical extra drain is shown in-app (Home → Battery impact). The estimates are rule-of-thumb values, not measurements;
    the biggest contributors are *Keep CPU awake* and the keep-alive audio.

## What was not verified by the author
24. The project was written and statically checked without an Android SDK: core logic is unit-tested on a plain JVM (61 tests), and the Kotlin
    sources were compile-checked against stubs. The first real Gradle build happens on GitHub Actions; real-device behaviour (Realme/Doze) has not been tested on hardware.
