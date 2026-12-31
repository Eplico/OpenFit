# OpenFit

A simple, offline workout log for Android, in the spirit of FitNotes and Verifit.

## Features

- **Log sets by day.** Each day is a workout: add exercises and log weight × reps for each set. Swipe left for the next day and right for the previous one (the page follows your thumb), use the arrows, or tap the date to jump anywhere.
- **Cardio and timed exercises.** Each exercise tracks *Reps*, *Time*, *Distance* or *Distance + Time* (metres, km or mi), and its weight can start in your default unit, in kg, in lb, or be *None*. A starter **Cardio** category covers running, treadmill, walking, cycling, stationary bike, rowing, swimming, elliptical, stair climber and jump rope, plus Plank under Core. Distance + time sets show your pace.
- **Your own categories.** Add, rename, reorder or delete categories in Settings → Categories, or create one straight from the new-exercise page. Deleting a category moves its exercises to *Other*.
- **New exercise page.** Name, category, what to track, weight setting, and "Add to today's workout" in one place. Picking a cardio-style measure switches the weight setting to *None* for you.
- **Trophies for personal records.** A small trophy appears beside a set when it's a record for that exercise:
  - **Gold**: the heaviest weight you've done.
  - **Silver**: ties your heaviest weight with more reps than before.
  - **Bronze**: ties your heaviest weight *and* your best reps at it.
  - **Blue**: not your heaviest, but the most reps you've done at that weight.

  Records compare the **calculated weight** in either unit, so 50 kg at a 2× ratio is the same as 100 kg at 1× (or 220.5 lb). Each set is judged against the sets before it, so a trophy stays where it was earned. Trophies show on the Workout screen, while logging, and in the exercise's history. Change their colours in Settings → Trophies. Only rep-based exercises earn them.
- **Set types and drop sets.** Mark each set as *Warm-up*, *Standard*, *To failure* or *Cool-down*. Tap **Drop set** to log the next set as a drop set: it takes about 20% off the set before it (rounded to your weight step), and you can change the number before saving. Standard sets are numbered 1, 2, 3…; the others show **W** (warm-up), **D** (drop, indented under its set), **F** (to failure) or **C** (cool-down). Warm-ups and cool-downs don't earn trophies, and prefill copies your last working set rather than a warm-up or a drop.
- **Machine + plates.** Turn this on for a plate-loaded machine (on the exercise's page; Leg Press and Hack Squat start with it on) to enter the machine's own weight and the plates separately. The set's weight is the two added up, and a drop set takes the weight off the plates.
- **Weight and ratio.** Every set has a *weight* (the number on the stack or the bar) and a *ratio* (default `1`). Logged sets show the **calculated weight** = weight × ratio, which is handy for pulley machines (2:1), single-arm handles (0.5), and so on.
- **kg or lb per set.** Pick kg or lb while logging a set. Switching only changes the label: the number you typed stays as it is (the same goes for m/km/mi distances). Each set is saved and shown in the unit it was logged in. If you don't pick one, a set starts in the unit of your last set of that exercise, or else the exercise's own setting, or else the default unit from Settings.
- **Prefill from your last set.** When you open an exercise, the weight, unit, ratio and reps come from the last set you did of it, exactly as you logged it. The screen also shows which day those numbers came from.
- **Presets.** Save workout days such as "Push", "Pull" or "Legs" and load one to add all of its exercises to a day in one tap. Build presets from scratch, or save any logged day as a preset.
- **GitHub-style calendar.** Every day you trained is filled in, and busier days are darker. The calendar has **Month**, **Year** and **Lifetime** views. Tap a day to open it. The Lifetime view also shows the total weight you've moved (calculated weight × reps over every set, in your default unit).
- **Weekly-goal streak.** Set how many workouts a week you're aiming for (Settings → Weekly goal). The streak counts your workouts and never goes up on rest days. You can rest up to 7 − goal days in each week without losing it; rest more than that and it starts over. Today doesn't count as a rest day until it's over. The calendar shows your streak, best streak, this week's progress and how many rest days you have left.
- **Accent colour.** Pick green, teal, blue, purple, pink, red or orange, or follow your wallpaper colours on Android 12+. The calendar heatmap uses the same colour.
- **Exercise history.** Every past session of an exercise, with an estimated 1RM per day.
- **Spreadsheet export and import.** Settings → *Backup & spreadsheet*:
  - **Save spreadsheet** writes everything to an `.xlsx` file. Pick *Drive* in the file picker to upload it straight to Google Drive.
  - **Share spreadsheet** sends the `.xlsx` to Drive, Sheets, email or any other app.
  - **Import spreadsheet** loads an OpenFit spreadsheet back into the app, including one opened or edited in Google Sheets or Excel. Import only adds data and never deletes: exercises and presets are matched by name, and an exercise that already has sets on a given day keeps them. Importing the same file twice is harmless. If the file uses categories the app doesn't have, you choose whether to add them or file those exercises under *Other*. Use this to move your log to a new phone, or to keep it across reinstalls.
- A starter library of about 80 common exercises (including machine and cable variations like the Bayesian Curl, Hack Squat, Rotary Torso and Wide Grip Cable Rows), all of which can be edited, deleted or added to. Updating from an older version adds the new ones and renames a few old starter names to match (for example *Tricep Pushdown* → *Triceps Pushdown*, *Pec Deck* → *Seated Machine Fly*), keeping their history. Exercises you've deleted aren't brought back, and a rename is skipped if you already have an exercise with the new name. Importing a spreadsheet saved with the old names puts those sets on the renamed exercises.

## Getting the app

**Install:** on your phone, open **<https://github.com/Eplico/OpenFit/releases/latest/download/OpenFit.apk>** (no GitHub account needed) and open the downloaded file. Android asks once to allow installs from your browser. This link always gives the newest release.

**Update:** in OpenFit, go to Settings → Updates → **Check for updates**, then **Download and install**. The first time, Android asks you to let OpenFit install apps. Updates install over the old version and keep all your data.

Every release is signed with the same key, which is what lets updates install in place. The key lives in the repository secret `OPENFIT_KEYSTORE` (a base64-encoded PKCS12 keystore, alias `openfit`). Builds without the secret, such as pull requests from forks, are signed with a throwaway debug key and are never published.

**How releases happen:** every push builds and tests the app on GitHub Actions. When a push to the default branch carries a new `versionName` (in `app/build.gradle.kts`), the workflow publishes it as release `v<versionName>` with `OpenFit.apk` attached, using the commit message as the release notes. Each build's APKs are also kept for 90 days as the `openfit-apk` artifact of its Actions run.

## Spreadsheet format

The exported workbook has three sheets. The first row of each is a header:

| Sheet | Columns |
| --- | --- |
| **Sets** (one row per set) | Date, Exercise, Category, Set, Weight, Unit, Ratio, Calculated Weight, Reps, Time, Distance, Distance Unit, Type, Drop, Machine Weight |
| **Presets** (one row per exercise in a preset) | Preset, Order, Exercise, Category |
| **Exercises** (the exercise library) | Exercise, Category, Measure, Weight, Machine + Plates |
| **Categories** (in display order) | Category |

To import a sheet you made yourself, you only need a **Sets** sheet with *Date* (a real date cell, or text like `2026-09-30`), *Exercise*, and at least one of *Reps*, *Time* or *Distance*, in any order. Other columns are optional:
- *Weight* defaults to 0.
- *Ratio* defaults to 1.
- *Unit* accepts `kg` or `lb` and defaults to your default unit. (Spreadsheets from OpenFit 0.3 and earlier also have a *Workout Unit* column; it's used for sets without a *Unit*.)
- *Time* accepts `25:30` or `1:02:03`; a plain number means minutes.
- *Distance Unit* accepts `m`, `km` or `mi` and defaults to km.
- *Calculated Weight* is ignored on import.
- *Type* accepts `Warm-up`, `Standard`, `To failure` or `Cool-down` and defaults to Standard. *Drop* is `Yes` or empty.
- *Machine Weight* is the machine's own part of *Weight* (which is the whole weight loaded); leave it empty for anything that isn't a machine + plates exercise.
- A row with no weight, reps, time or distance adds the exercise to that day without logging a set.

Without an **Exercises** sheet, an exercise's type is worked out from its sets (for example, time and distance but no reps means *Distance + Time*). Spreadsheets saved by OpenFit 0.1 import as they are.

Rows that can't be read are skipped, and the import summary lists them.

## Building locally

Requirements: JDK 17+ and the Android SDK (API 35), for example through Android Studio.

```bash
./gradlew :core:test            # pure-Kotlin unit tests (units, ratios, heatmap, streaks, spreadsheets)
./gradlew :app:testDebugUnitTest # Robolectric tests: database, migrations, trophies, backup round trip, app smoke tests
./gradlew :app:assembleDebug    # builds app/build/outputs/apk/debug/app-debug.apk
```

## Project layout

| Module | What's in it |
| --- | --- |
| `core/` | Plain Kotlin, no Android: kg/lb and m/km/mi conversion, ratio and calculated-weight math, durations and pace, set descriptions, heatmap grids (month/year/lifetime), the weekly-goal streak, trophy (personal record) rules, accent-colour palette generation, and the `.xlsx` backup format (a small dependency-free reader and writer). Fully unit-tested. |
| `app/` | The Android app: Jetpack Compose + Material 3 UI, Room database, DataStore settings. |

Inside `app/`:

- `data/`: Room entities (`Exercise`, `Category`, `Workout`, `WorkoutExercise`, `SetEntry`, `Preset`, `PresetExercise`), DAOs, database migrations, `WorkoutRepository`, and `SettingsRepository`.
- `ui/workout`: the day view (date navigation, exercise cards, load/save presets).
- `ui/log`: logging sets for one exercise (weight and its kg/lb, ratio, calculated weight, reps, prefill, history).
- `ui/exercises`: exercise picker, the new/edit exercise page, and category management.
- `ui/presets`: preset list and editor.
- `ui/calendar`: the heatmap calendar and streak stats.
- `ui/settings`: accent colour, trophy colours, weekly goal, units, first day of the week, spreadsheet save/share/import.
- `data/BackupManager`: moves data between the database and `.xlsx` files via the system file picker and share sheet.
