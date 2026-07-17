# Little One — Baby Tracker

A private, offline baby tracker. All data stays on the phone (local Room database).
No accounts, no internet permission, no ads.

## Features
- **Home** — big one-thumb buttons for Feed (with ml picker), Pee, Potty,
  Sleep (start/stop timer), Medicine. Hero card shows time since last feed.
  "Today" summary: feeds, total ml, pee/potty counts, total sleep.
- **History** — everything logged, grouped by day, tap the bin to delete mistakes.
- **Growth** — log weight in kg, see a growth line chart.
- **Vaccines** — IAP (India) schedule checklist with due ages; tick off doses
  and the date is recorded automatically.

## Build & install (10–15 min first time)
1. Install **Android Studio** (Koala or newer) if you don't have it.
2. **File → Open** and select this `BabyTracker` folder.
3. Let Gradle sync (first sync downloads dependencies — needs internet once).
4. Plug in the phone with **USB debugging** enabled, press **Run ▶**.
   - Or **Build → Generate Signed App Bundle / APK → APK** to get an installable
     `app-release.apk` you can share to your wife's phone via any file transfer.

## Tech
Kotlin · Jetpack Compose · Material 3 · Room · Navigation Compose
minSdk 26 (Android 8.0+) · No permissions requested at all.

## Notes
- Vaccine list follows the IAP immunization timetable — always defer to your
  paediatrician's actual plan.
- Follows system light/dark mode automatically (dark mode is easy on the eyes
  for night feeds).
