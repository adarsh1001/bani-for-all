# Web support: step-by-step plan

Goal: a web version of Bani For All (usable on iPhone from the home screen,
offline) built from the **same codebase** as the Android app, with Compose
Multiplatform's web target (Kotlin/Wasm). One app, two platforms, so features
and design can't drift apart. Background: PR #1 (a separate JavaScript web
app, kept open meanwhile) and the discussion of Dec 14, 2026.

## Rules for every step

- **One step at a time**, each its own commit (or small PR), reviewed before
  the next one starts.
- **The Android app stays the same** at every step: same look, same behavior,
  same package ID (`app.baniforall`), and people's data (`user.db`, settings)
  survives updates. All unit tests pass after every step.
- **Steps that only touch Android groundwork can go to `main`** and ship in a
  normal release. Web-only work stays on a `web` branch until the prototype
  (Phase 3) is approved.
- **Read before changing:** each "Research" item is reading only. Write what
  was learned into this file, under the step, before any code.
- Builds and releases still follow CLAUDE.md (ask first).

## Phase 0: research (no code)

- [ ] **0.1 Room 3 migration guide.** What changes from Room 2.8: artifacts,
      package names, the driver-only API, `suspend` DAO rules, migrations
      (`SupportSQLiteDatabase` → `SQLiteConnection`), `MigrationTestHelper`.
- [ ] **0.2 Compose Multiplatform web status.** Current version, what's Beta,
      known gaps; text rendering of complex scripts (Gurmukhi) in Safari; app
      size; Safari/iOS version requirements.
- [ ] **0.3 Library support on web**, for each: DataStore, Navigation 3
      (and its predictive back), Lifecycle/ViewModel, Material 3 and
      material-icons-extended, Compose resources (fonts, sounds, drawables).
      For each: supported on web, or what replaces it.
- [ ] **0.4 Getting `gurbani.db` (25 MB) into a browser.** Room 3's web
      driver: where the file lives (OPFS?), how to ship and install it once,
      how a data update replaces it, offline caching.
- [ ] **Decision point:** go on to Phase 1? (If a blocker turns up, stop here.)

## Phase 1: Android groundwork (ships on `main`, app unchanged)

- [ ] **1.1 Room 3 for the gurbani database** (read-only, replaced on every
      data update: the low-risk one first). Done when: tests pass, data
      tests read the real `gurbani.db`, the app reads banis/search/Angs on the
      phone.
- [ ] **1.2 Room 3 for `user.db`**, including rewriting migrations 1→2 … 4→5
      and 3→5 to the new API. Done when: every migration test passes, and an
      update over the current release keeps real bookmarks, folders, tracker
      data on the phone (test with a copy of real data first).
- [ ] **1.3 Settings and Recent storage** (`SettingsRepository`,
      `HistoryRepository`): move to the multiplatform version (or the
      replacement chosen in 0.3), keeping existing saved settings and Recent.
- [ ] **1.4 Platform seams:** small interfaces for what only Android does:
      maala sound (SoundPool) and full screen, status bar hiding, opening
      links, keep-screen-on, the database installer. Android behavior
      identical; just moved behind an interface.
- [ ] **1.5 Release** (normal pre-release, phone test, then full release).

## Phase 2: shared module (still Android only)

- [ ] **2.1 Project structure:** a `shared` Kotlin Multiplatform module with
      only the Android target; the `app` module becomes a thin Android shell
      (`MainActivity`, `BaniApp`, the seams' Android side). Build and tests
      run; APK behaves the same.
- [ ] **2.2 Move the 27 Android-free files** (readers, search, Track, keypad,
      `ui/components`, `FirstLetters`, repositories' logic) into `shared`.
- [ ] **2.3 Compose Multiplatform plugin and resources:** fonts, sounds,
      icons from `R.*` to Compose resources.
- [ ] **2.4 Move the remaining screens** (home, bookmarks, settings, maala,
      navigation) into `shared`.
- [ ] **2.5 Tests:** platform-free tests in `shared`; Android-only ones
      (Robolectric, migrations) stay in `app`. Same count, all passing.
- [ ] **2.6 Release** (Android only; must be indistinguishable to users).

## Phase 3: web prototype (on the `web` branch)

- [ ] **3.1 Hello Gurmukhi:** add the web target and render a few gurbani
      lines with `GurbaniLine` and Noto Sans Gurmukhi. Check in Chrome and in
      Safari on the iPhone: shaping, vishraam colors, line breaks. Measure the
      download size.
- [ ] **3.2 Gurbani database in the browser:** install `gurbani.db` once,
      open the Japji Sahib reader from it. Measure first load, later loads,
      offline.
- [ ] **3.3 Decision point with the owner:** go/no-go for the full web app,
      based on 3.1–3.2 (looks, speed, size).

## Phase 4: full web app

- [ ] **4.1 Web side of the seams:** sound (Web Audio), screen wake lock,
      links; haptics and full screen where the browser allows, else nothing.
- [ ] **4.2 `user.db` and settings on the web** (bookmarks, tracker, Recent
      stored in the browser), with the same migrations.
- [ ] **4.3 Every screen on the web**, checked one by one against Android.
- [ ] **4.4 Offline and installable:** web manifest, icons, a service worker
      that caches the app and the database; iPhone "Add to Home Screen".
- [ ] **4.5 Hosting** (GitHub Pages workflow, owner's OK; outward-facing).
- [ ] **4.6 Docs:** README (web section), CLAUDE.md (web rules), NOTICE.
- [ ] **4.7 First web release**, and reply on PR #1 (close it with thanks).

## Findings

(Fill in as steps are done: what was learned, decisions, measurements.)
