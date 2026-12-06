# VolumeWake — Privacy statement

**VolumeWake collects nothing and sends nothing.**

* The app declares **no `INTERNET` permission**. It is technically unable to use the network.
* No ads, no analytics, no crash-reporting service, no accounts, no tracking identifiers.
* Settings and the optional usage counters are stored only on your device. Settings backup files
  are created only when *you* export them, to a location *you* choose.

## Why VolumeWake needs the Accessibility permission

Android only lets an app lock the screen, open the power menu, or see hardware keys while the
screen is off through an **Accessibility Service**. VolumeWake uses it for exactly three things:

1. Receive **Volume Up / Volume Down key events** (to detect your gesture).
2. Run the global actions **Lock screen**, **Power menu**, **Screenshot**, **Recents**.
3. Draw the optional floating power button.

VolumeWake does **not** read the screen, window content, text you type, passwords, or other apps.
Its accessibility configuration requests no window content and no accessibility events
(`app/src/main/res/xml/accessibility_service_config.xml`) — you can verify this in the source.
Key events are inspected only to recognise the configured volume gestures; they are never stored or transmitted.

## Other permissions

| Permission | Used for |
|---|---|
| Foreground service (media playback) | Keeping the listener alive in Doze; shows the persistent notification |
| Wake lock | Turning the screen on; keeping timers accurate during a gesture |
| Receive boot completed | Starting again after a restart |
| Ignore battery optimizations | Stopping the system from freezing the service |
| Post notifications | The persistent service notification (required on Android 13+) |
| Draw over other apps | Optional floating power button |
| Vibrate | Optional haptic feedback |
| Proximity / motion sensors (no permission needed) | Optional wave / shake wake — readings are processed in memory and discarded |

## Notes for store distribution

Google Play restricts Accessibility use to apps whose core purpose is accessibility. VolumeWake is
intended for personal sideloading (GitHub APK). Publishing it on Play would require a policy review
and a prominent in-app disclosure.
