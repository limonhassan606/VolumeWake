# VolumeWake

Use your **Volume Up / Volume Down** buttons instead of a broken power button.
VolumeWake turns the screen on, locks it, toggles it, or opens the power menu from a
volume-key gesture — even with the screen off.

* Kotlin · Jetpack Compose · Material 3 · min SDK 28 (Android 9) · target SDK 34
* No internet permission, no ads, no tracking (see [PRIVACY.md](PRIVACY.md))
* Known device limits: [LIMITATIONS.md](LIMITATIONS.md)

---

## Build the APK on your phone only (no computer, no Android Studio)

GitHub builds the app for you. You need a free GitHub account and a phone browser.
Tip: in Chrome choose **⋮ → Desktop site** — GitHub's upload pages are easier to use that way.

You received two files: **`VolumeWake-project.zip`** and **`build.yml`**.

### 1. Create the repository
1. Open <https://github.com> and sign in (or sign up).
2. Tap **+ → New repository**.
3. Name it `VolumeWake`. Keep it **Public** (public repos get unlimited free build minutes) or Private.
4. Tick **Add a README file** (this creates the `main` branch). Tap **Create repository**.

### 2. Upload the project
1. In the repository, tap **Add file → Upload files**.
2. Choose **`VolumeWake-project.zip`** — upload the zip itself, *do not unzip it*.
   (The build unpacks it automatically.)
3. Tap **Commit changes**.

### 3. Add the build workflow
GitHub's web uploader hides folders that start with a dot, so add this one by typing it:
1. **Add file → Create new file**.
2. In the file-name box type exactly: `.github/workflows/build.yml`
   (typing each `/` creates the folders).
3. Open the supplied `build.yml`, copy everything, and paste it into the big text box.
4. Tap **Commit changes**.

*(If you have a computer, you can instead unzip the project and upload everything, including
the `.github` folder; the zip step is then skipped automatically.)*

### 4. Run the build
Committing `build.yml` on `main` starts the build by itself. To start it by hand:
**Actions** tab → **Build VolumeWake** → **Run workflow** → **Run workflow**.

The first run takes about 5–8 minutes. A green tick means success.

### 5. Download and install
1. **Actions** → tap the finished run → scroll to **Artifacts** → tap **VolumeWake-APK**.
   GitHub downloads a zip.
2. Open your file manager, extract the zip, and tap `app-debug.apk`.
3. Allow **Install unknown apps** for your file manager/browser when Android asks.
4. Open **VolumeWake** and follow the **Setup Guide**.

---

## First-run setup (important)

The in-app **Setup Guide** shows a green tick / red cross for every item and opens the right
settings page for you.

1. **Accessibility** — turn on *VolumeWake* under Accessibility → Installed/Downloaded apps.
   This is what lets the app lock the screen and hear volume keys when the screen is off.
2. **Android 13+ “Restricted setting” (sideloaded APKs).** If the accessibility switch is greyed out
   or says *“For your security, this setting is currently unavailable”*:
   **Settings → Apps → VolumeWake → ⋮ (top-right) → Allow restricted settings**, then go back and
   enable accessibility. (Realme/ColorOS: *App info → ⋮ → Allow restricted settings*.)
3. **Battery** — set VolumeWake to *Unrestricted / Don't optimize* (the app asks the system for the exemption).
4. **Auto-start** — allow auto-start / “Allow background activity” (OEM instructions are in the app for
   Realme, OPPO, Xiaomi, Samsung, Vivo).
5. **Notifications** — allow them; the small persistent notification keeps the service alive.
6. **Overlay** *(optional)* — only for the floating power button.
7. **Lock in recent apps** — open Recents, long-press the VolumeWake card, choose *Lock*.
8. Tap **Test it now** (Setup Guide, last step; also offered on Home): the phone locks itself and the screen wakes 8 s later.

### Using it
Pick triggers under **Triggers**: single press, double press, long press, or both keys together,
each mapped to *Screen on / Screen off / Toggle / Power menu / Screenshot*.
The default is **double-press = toggle** and **both keys = power menu**.
Then flip the big switch on **Home**.

---

## Optional: signed release APK

The workflow's *release* job runs only when all four repository secrets exist
(**Settings → Secrets and variables → Actions → New repository secret**):

| Secret | Value |
|---|---|
| `KEYSTORE_BASE64` | your `.jks` keystore, base64-encoded (`base64 -w0 my.jks`) |
| `KEY_ALIAS` | key alias |
| `KEY_PASSWORD` | key password |
| `STORE_PASSWORD` | keystore password |

If any is missing the job is skipped (not failed). The result is uploaded as **VolumeWake-Release-APK**.
The debug APK needs none of this and is fine for personal use.

## Project layout

```
app/src/main/java/com/volumewake/app/
  core/      pure-Kotlin logic (TriggerEngine, schedules, detectors, settings model) — unit-tested
  data/      DataStore settings + usage stats
  service/   foreground service, accessibility service, media-session fallback, boot/watchdog, actions
  setup/     live status checks + OEM guides
  tile/ widget/   Quick Settings tiles and home-screen widget
  ui/        Compose screens, ViewModels (MVVM), theme
tools/generate_icon.py   regenerates the vector icon + 512 px Play Store PNG
store/play_store_icon_512.png
.github/workflows/build.yml
```

* Unit tests: `gradle :app:testDebugUnitTest` (also run by the workflow as a separate job, so a test
  failure never blocks the APK download).
* Translations: all UI text is in `app/src/main/res/values/strings.xml`; copy it to `values-xx/` and translate.
* Rounded font: the app uses one typography constant (`ui/theme/Type.kt`). Drop a rounded font
  (e.g. Nunito) into `res/font/` and set the `Rounded` constant to it — none is bundled.

## How it works (short)

| Need | Mechanism |
|---|---|
| Hear volume keys with screen off | Accessibility key filter (primary) + a `MediaSession` with silent looping audio (fallback) |
| Turn screen on | `PowerManager` wake lock with `ACQUIRE_CAUSES_WAKEUP` |
| Turn screen off / power menu | `GLOBAL_ACTION_LOCK_SCREEN` / `GLOBAL_ACTION_POWER_DIALOG` |
| Survive Doze & killers | Foreground service (`START_STICKY`), alarm watchdog, boot receiver (direct-boot aware), crash guard |
| Backup wake | Proximity wave, shake, charger plugged in — sensors are registered only while the screen is off |
