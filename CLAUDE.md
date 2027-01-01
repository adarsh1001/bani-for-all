# Bani For All

Offline, open-source (MIT) Android app for reading gurbani: first-letter shabad
search and one-tap daily banis. Kotlin, Jetpack Compose, Material 3 (Material You),
Room, Navigation 3, DataStore. minSdk 31 (Android 12). v1 is feature-complete
(Dec 2026).

## Workflow rules

- **Never run a Gradle build without asking first.** That includes `assemble*`,
  `install*` and `compile*`, and also `tools/build-db/build_db.py`. The owner
  batches edits before testing. When edits are done, summarize them and ask.
- The owner tests by installing an APK on their phone, usually the **release**
  build (it's smoother than debug). Paths:
  `app/build/outputs/apk/release/app-release.apk`, `app/build/outputs/apk/debug/app-debug.apk`.
- After a build, confirm the APK has the change (e.g. the dex is newer than the
  edited source). Identical APK sizes between builds are common and misleading.
- **Commit finished fixes, but never publish a GitHub release unless the owner
  asks.** Fixes accumulate on `main` and ship together in the next release.
  Local release builds for testing are fine.
- **Leave the bundled database alone** unless the owner asks: build features
  from new queries over the existing schema and data. If a feature truly needs
  a schema or data change, say so and ask first.
- Build environment (the shell may not have it set):
  `export JAVA_HOME=$HOME/opt/android-studio/jbr ANDROID_HOME=$HOME/Android/Sdk`
- **Mockups only when the owner asks for one** (since Dec 2026; before
  that every UI change got one first). Otherwise go straight to code.
  Mockups live on the project's design canvas (the "keypad canvas",
  https://claude.ai/artifact/8dGF36Z1TD9qnDL8zDUfeK; every mockup so far is
  there, one row per topic). When making one, read the canvas's `SKILL.md`
  and re-read `project/canvas.json` before writing; never overwrite the
  owner's hand edits or drawings without saying so.
- **Test device: the owner's Samsung Galaxy S25+** (1080x2340 px, ~384dp
  wide, 120 Hz, One UI's own Material You palette, which is more vivid than
  the AOSP one). Don't use the emulator: it crashed here, and the owner
  tests on the real phone. Screenshots from it are 1080x2340, so pixel
  measurements compare directly (e.g. against Samsung's own apps).
- **Typical loop:** the owner asks for a change, then "commit and release";
  each round is a new pre-release (bump `versionCode`/`versionName`, build,
  verify, commit, push, release, check). The owner tests after.
- **Code comments speak as "we"** (we're both working on it): "we chose",
  "our spec", never "the owner" or "the user" for the maintainer. "User"
  is fine for whoever uses the app ("user data"). This file (CLAUDE.md) is
  the exception: it records decisions as the owner's.
- **Keep subagents short and focused.** A read-only investigation agent once
  ran 11 minutes and ~175k tokens before the owner stopped it; investigate
  directly, or give agents a tight scope.

## Tests

- **Feature tests** in `app/src/test` (since 0.1.33), one or more per main
  feature: search (first letters, ranking, filters, Angs, Recent), banis
  (Nitnem, More banis, morning Next), readers (a shabad's ⋮ and what Share sends, marker joining, vishraams, the top line on whole pixels, a shabad's Previous/Next,
  Sukhmani's 24 pages, reader defaults, auto-scroll speeds, the screen staying on), bookmarks
  (and sharing a folder, and opening a shared file), Track (and its haptics), backup (export/import),
  translations (import only our exact files, delete, opening a file; the
  reader's two choices, what each scripture offers, the settings sheet), the search mode switch's haptic, the simran maala (its rules, and
  its screen driven by swipes), and every user.db migration. **When a feature changes or a
  new one lands, add or update its tests in the same change.**
- They run on the computer under **Robolectric** (no phone, no emulator):
  `./gradlew testDebugUnitTest` (a Gradle run: ask first, like builds).
  Gurbani tests read the real bundled `gurbani.db` through Android's own
  SQLite (`TestData`); the app's bundled SQLite driver is phones-only.
  User-data tests use an in-memory `UserDatabase`; migration tests use
  Room's `MigrationTestHelper` with the exported schemas, which are added
  to the **debug** build's assets (Robolectric only sees the tested app's
  assets; the release APK never has them).
- To make this possible the repositories take their database as a
  parameter (`GurbaniRepository(context) { db }`, `BookmarksRepository { db }`,
  `TrackRepository { db }`), and the maala's rules live apart from its
  drawing (`ui/maala/MaalaLogic.kt`).
- Test libraries (test build only, never in the APK): JUnit 4 (EPL-1.0),
  Robolectric (MIT), androidx.test, Room testing, Compose UI test,
  kotlinx-coroutines-test (Apache-2.0).

## Hard constraints

- **Fully offline.** No network permissions. The manifest strips them, and
  `checkXNoNetwork` in `app/build.gradle.kts` fails the build if any appear.
- **MIT-compatible dependencies only.** Apache-2.0, MIT, BSD and OFL are fine;
  no GPL. Check the license before adding any library, font or data.
- **Gurbani text is never altered.** Shabad OS's terms forbid adding, deleting or
  altering words. Display-only choices (hiding vishraam marks, display names) are fine.
  Since Dec 19, 2026 the database holds their text byte for byte, marks
  included (owner: no change between their data and ours; a test checks).
- **Never assemble or compose banis.** Use only banis exactly as Shabad OS defines them.
- **SGPC (Rehat Maryada) versions in Nitnem** where banis differ by tradition:
  Nitnem's Rehras is RHRS ("Rehras Sahib") and its Chaupai is BNCP (Benti
  Chaupai Sahib), as is. The Taksal RHRT and CPDT were hidden
  (`GurbaniRepository.HIDDEN_BANIS`) until the home redesign (Dec 2026), when
  the owner brought them back **in More banis only**, under Shabad OS's own
  names ("Rehras Sahib (T.)", "Chaupai Sahib (T.)", no display override).
  Nitnem never changes.
- **Variable fonts only get a weight setting.** Never simulate bolding (e.g. stroke tricks).

## Data pipeline (`tools/build-db/build_db.py`)

- Source: TOML files in the `shabados/shabados` monorepo (`database/collections`),
  pinned in `tools/build-db/shabados.lock.json`. The owner wants the **latest**
  data. Never use the archived `shabados/database` releases (4.8.7 is from 2022).
- `--update` moves the pin to the latest main. Without it, the script rebuilds
  from the pin. It uses a sparse clone in `~/.cache/bani-for-all/shabados`.
- The schema comes from Room's export (`app/schemas/.../1.json`), so the bundled
  DB matches Room exactly. The script also sets `user_version` and the identity
  hash. **After changing `data/db/Entities.kt`: compile the app first (to export
  the schema), then rebuild the data.**
- Output: `app/src/main/assets/db/gurbani.db` plus `gurbani.version`, a content
  hash. Builds are deterministic. On launch, `DatabaseInstaller` copies the asset
  to `gurbani-<version>.db` and deletes older copies, so new data replaces old
  data on app update. User data must therefore **never** go in this database.
- **Stores the text exactly as Shabad OS writes it** (owner, Dec 19, 2026:
  no change at all between their data and ours), Sant Lipi marks included:
  variation selectors on yayya (︀ਯ half, ︁ਯ open), a joiner where bindi
  comes before bihari (ਸਗਲਂ‍ੀ), a VS after bindi, subscript numerals in 36
  headings: 3,892 lines carry marks. Only Sant Lipi draws them, so the app
  uses it for all Gurmukhi. Until 1.7.0 we converted them to standard
  Unicode for Noto (`SANT_LIPI_TO_UNICODE`, from their `gurmukhi`
  library), which lost forms (the open yayya became a plain ਯ); removed.
  First letters ignore the marks (`MARKUP`), so search is unchanged.
- Where a line has 2 primary readings (681 Dasam Granth lines, DGDG vs DDTK), it
  takes the first listed.
- First-letter rules must stay identical in `build_db.py` and `data/FirstLetters.kt`.

## Display decisions

- **Font: Sant Lipi** (Shabad OS's, variable wght 100-900, OFL, no Reserved
  Font Name; `res/font/sant_lipi.ttf`, 56 KB, copied from their repo's
  `apps/android/app/src/main/assets/SantLipi-VF.ttf` at our data pin; credits
  in NOTICE.md, `licenses/OFL-SantLipi.txt`), since Dec 19, 2026 (owner,
  after the canvas row "Gurbani font: Noto Sans Gurmukhi vs Sant Lipi"):
  **every Gurmukhi text in the app uses it** (readers, teeka, search incl.
  results, Recent, hint and keypad, home, bookmarks, Track, settings), via
  `gurmukhiFont()` / `GurmukhiFont` in `ui/theme/Type.kt`: never draw
  gurbani in another font, as only Sant Lipi knows Shabad OS's marks (see
  Data pipeline). Its FE00/FE01 are real glyphs its GSUB acts on (200D doesn't
  work on Android before a bihari, see Gotchas; no
  cmap 14); Shabad OS's own Android app (Compose) loads it the same way. It
  has no Latin letters: English in mixed text (the search hint) falls back
  to the system font. It draws the subscript numerals as small ੨ under the
  word, as in the saroop. Before: Noto Sans Gurmukhi (0.1-1.7.0; Sant Lipi
  had been rejected as "too fancy"), now kept only for the app icon
  (`tools/icon/NotoSansGurmukhi.ttf`). Lohit was worse. Open Gurbani Akhar and Satluj (as used by STTM) have
  **no license**, so they can't be used without the holders' permission. Other OFL
  options (all on Google Fonts): Google Sans, Noto Serif Gurmukhi, Tiro, Mukta
  Mahee, Anek, Baloo Paaji 2.
- **Sant Lipi looks smaller than Noto did**, so after 1.9.3 the owner set
  one size, **21sp** (`GurmukhiSmallStyle`), for all Gurmukhi outside the
  reader's text and search results: Recent, an Ang result's line, the search
  box, home's Recent searches,
  the reader's bani title,
  Track's pankti and its wheel, the bookmark long-press menu, and the
  translation's name on Reader settings' Translation page. Exceptions: the
  Nitnem and More banis pages (names and numbers), **23sp**
  (`GurmukhiNameStyle`; owner: 25 in 1.9.7 was a bit much, 21 until 1.9.6: the English under them is only
  helper text and must look clearly smaller, also at Large app text), home's
  bookmark cards (19) and the Gurmukhi in the search hint (20; both
  owner, after 1.9.4), the translation's name
  in Settings > Translations and in the Reader settings menu (18) and home's new-user tip (14, inside an
  English sentence). The reader's text was never part of this.
  Search's Recent is as thick as home's (500, not the reader's 400; owner).
- **A bani's English name sits 14dp under its Gurmukhi one** on the Nitnem
  and More banis pages and in the reader's title, Sukhmani Sahib's included
  (`BaniNames`; owner, after 1.9.5; 12dp in 1.9.5, before that ~16, ~20 in Sukhmani): from the
  bottom of the Gurmukhi letters to the top of the English capitals, placed
  by baselines, not line boxes.
- **Search results and bookmarked shabads: the source sits as far under the
  gurbani as in home's Recent searches** (`HitText`, `sourceGap`; owner,
  after 1.9.6), measured from the last baseline, at every app text size.
  Before, it shrank at Medium and Large: when laying out text Compose skips
  `AppTextScale`'s proportional conversion for Android's non-linear one, so
  big text (gurbani) and its line height barely grow. Owner: gurbani's
  size there is right as it is, don't make it grow the full 1.15x / 1.3x.
- Bani display-name overrides are in `GurbaniRepository.display()`: "Rehras Sahib"
  (no "(S.)"), "Japji Sahib", "Tav Prasad Savaiye" (no "(Sravag Sudh)"), and BNCP
  as "Chaupai Sahib" / ਚੌਪਈ ਸਾਹਿਬ (owner: as in gutkas and other apps; was
  "Benti Chaupai Sahib"). All other names come from Shabad OS.
- Home page = owner's design "A" (mockups on the keypad canvas; `ui/home/`).
  It replaced design "B2" (a Nitnem card with its 8 banis as buttons, shown
  in 0.1.11-0.1.15): the owner preferred tiles that each open a page, and
  plain surfaces to Material You container colors on the tiles.
  - Four tiles, two per row: **Nitnem** ("7 daily banis": Ardaas isn't counted, it's a
    prayer, not a bani, owner; the page still lists all 8), **More banis**
    ("22 banis"; named "Other banis" until 0.1.18, and code names still
    say "Other"), **Bookmarks** ("Saved shabads"), **Track** ("Paath progress";
    "Paath/Daswand" until 0.1.40, "Progress" / "Paath and daswand" until 0.1.19; code names still say
    Progress; no "Coming soon" on the tiles, owner). Each is
    `surfaceContainerHigh` (as the recent-search rows), with a 44dp circle
    of `primary` at 16% holding a `primary` icon (the title's color), the
    name (titleMedium) and a short line (bodySmall, onSurfaceVariant), left
    aligned. Don't use primaryContainer etc. on home: newer Android palettes
    make them vivid (a light blue in dark mode, periwinkle in light).
  - Nitnem opens a page of its 8 banis in reading order: Japji, Jaap, Tav
    Prasad Savaiye, Chaupai (BNCP), Anand, Rehras, Sohila, Ardaas
    (`GurbaniRepository.NITNEM`; RHRS and BNCP, never the Taksal versions),
    like a gutka's contents page (owner's mockup D, "Nitnem page: banis,
    not folders" on the keypad canvas, 0.1.24): rows with its place
    (੧-੮, `primary`), the Gurmukhi name over the English one, and a
    time-of-day icon at the end (sun: Japji to Anand; twilight: Rehras;
    moon: Sohila; praying hands for Ardaas, owner's choice, our own vector
    `PrayingHands.kt`), thin dividers, no cards. Tiles (0.1.18-0.1.23)
    looked like home's, so like folders that open to more (owner).
    More banis lists every other bani: ASKV, SHZR, TPDK (Tav Prasad
    Savaiye, Deenan Ki), ARTI, SKMI, SLK9 first (`OTHER_BANIS_FIRST`), then Shabad OS's order, RHRT/CPDT included.
    **Pins (owner, Dec 2026; mockup A, "More banis: pin the ones you do"
    on the keypad canvas):** a pin on every More banis row; pinned banis
    move to a group on top, in the order pinned, and leave the list below
    (never shown twice). The titles "Pinned" and "Other banis" show only
    once something is pinned. Long names wrap beside the pin, never under
    it. Pinning and unpinning glide the row to its new place (450 ms,
    `animateBounds`) while the titles fade (owner: jumping was abrupt);
    the list is one flat run of keyed entries so a row stays the same row
    when it changes group. Saved in settings (`pinned_banis`, so it's in Backup). Nitnem has
    no pins (people would pin everything, and it's already easy to find
    your way in), and so home has no pinned row ("why can't I pin Japji
    Sahib?").
    Bookmarks opens the Bookmarks page (see "Bookmarks"); Track (code:
    Progress) opens the Track page (see "Track"). Both lists are kept in memory once home reads
    them (`cachedNitnemBanis`, `cachedOtherBanis`), so their pages show the
    list on the first frame instead of popping it in while sliding in.
  - **Recent searches**: the latest 3 from search history (source · Ang, the source's full name as in search,
    "Sri Guru Granth Sahib"; only the search filter pills use short names, owner),
    "See all" opens search; opening one records it again, as in search. A new
    user (no history) gets a "Find any shabad" tip with a Search button
    instead; nothing shows until history has loaded. Latest bookmarks (cards
    to swipe sideways, with their folder) come with the bookmarks feature.
  - Search FAB: smooth corners too (`SquircleShape(28.dp)`); light mode `primary` / `onPrimary` (the title's color); dark
    mode the default `primaryContainer`, as before the redesign (`primary`
    is a pale lavender there, too light for the owner). Dark/light is read
    from the theme's background luminance.
  - Smooth "squircle" corners on home (`ui/components/SquircleShape.kt`,
    superellipse, exponent 4; plain arcs showed a seam where the curve
    starts): 38 for tiles, the tip card and the recent group's outer
    corners, 10 where recent rows meet (owner tuned it: 28 too flat, plain
    28dp arcs too round). Nested corners: inner = outer - 1.75 x padding.
    Spacing on a 4dp grid: 16dp page margins, 12dp within a group, 24dp
    between groups, section titles 16dp in.
  - **Text never overflows a tile** (owner's rule): `FitColumnsGrid`
    measures every label at the real text size (app text size x phone font
    size) and drops the whole grid to one per row only when a label needs
    more than 2 lines or a single word doesn't fit. (A one-line-only rule was
    too strict: on a 384dp-wide Galaxy S25+ a long name missed by ~5dp and
    the whole grid went one per row.) Minimum heights, never fixed ones; a
    row's tiles share the tallest one's height.
- **Reader settings** (⋮ in the reader's top bar, see "Shabad
  menu"; it was an Aa icon until 1.5.0, a gear until 1.8.4, and "the Aa sheet" below means its Text page): owner's design
  A, "Reader settings: one button for text and translation" on the keypad
  canvas (Dec 2026). A menu in the sheet: **Text** (everything that was the
  Aa sheet except Scroll speed), **Translation**, and in banis **Scroll
  speed**, each its own page inside the sheet with a back arrow. No
  Transliteration item until it exists.
- Text page: size, thickness (real font weight 300-800), line
  spacing (lineHeight multiplier), vishraam colors. Defaults, chosen by the owner:
  size 38, weight 400, line spacing 1.3, Standard color, vishraam colors
  off (tuned for Sant Lipi on the S25+, after 1.9.1; with Noto they were
  36, 450, 1.4). Color
  vishraams' explanation is behind a (?) beside its title, a tooltip on tap
  (`HelpTip`; owner, 0.1.40: as a caption it took 3 lines).
  **Vishraam colors** (`vishraamColor` in `GurbaniLine.kt`; owner, Dec
  2026): heavy pauses in the wallpaper's primary hue, lighter ones in its
  tertiary hue, but at stronger steps of Android's tonal palettes than
  Material's roles: tone 70 in dark mode (`system_accent1_300`,
  `system_accent3_300`), 50 in light (`_500`). The roles (`primary`,
  `tertiary`: 80 dark, 40 light) were barely visible, worst in Tinted
  text. Owner wants them to follow the wallpaper, so no fixed colors;
  they differ by phone (Samsung's palette is more vivid than Pixel's).
- Text color (Aa sheet, between Line spacing and Color vishraams; owner-approved
  mockup on the keypad canvas): Standard (default, `onSurface`), Soft
  (`onSurfaceVariant`), Tinted (`onPrimaryContainer`). Each is a Material You
  role, so it has light and dark versions and follows the wallpaper; never
  hardcode colors. 3 cards showing ੳਅੲ in that color on the page background,
  radio + name under each, and a caption for the selected one. Applies to the
  reader only (gurbani plus its top bar: title, back arrow, Aa icon), never
  search results or Recent (owner: the setting is confined to the reader,
  though search does follow size, thickness and spacing) (`TextColor`,
  `text_color` setting). Tinted shares
  its hue with the heavy-vishraam color (primary's); the owner accepted that.
  Since the stronger vishraam steps, they differ in tone (90 vs 70 in dark);
  if heavy pauses still blend in, giving them another hue in Tinted is the
  next idea.
  The page background is `colorScheme.background` in both modes (light is a
  tinted near-white, not #FFFFFF).
- **Shabad menu** (`ui/reader/ShabadMenu.kt`; owner's idea, design A of
  "Shabad: one button for bookmark, share and settings" on the keypad
  canvas, Dec 19, 2026): ⋮ replaces the gear (a third icon for Share wouldn't fit). It opens the reader settings sheet with Bookmark and Share side by
  side on top, in place of its title; 52dp high, lower than the settings
  rows (owner: 88dp was too big). The sheet's rows, cards and these
  buttons have home's smooth corners (`groupShape`, `SquircleShape`; owner:
  plain arcs looked sharp beside home), and so do the Settings pages. **Bookmark is in the title bar too**, left
  of ⋮ (owner, after 1.9.0): a shortcut, and filled it shows at a glance
  that the shabad is saved. It stays in the sheet as well (Share alone
  looked odd). 1.9.0's small mark beside the Ang is gone: scriptures
  without Angs had nowhere to show it. Banis and Angs have neither, but show the same ⋮
  (owner: consistent), opening only the settings, under their title; Play
  stays beside it in banis. **Share sends two lines** (owner's copy,
  after 1.9.2): "View shabad from Sri Guru Granth Sahib, Ang 212–213:",
  then `https://shabados.com/g/<shabad ID>/`, Shabad OS's page for it
  (checked for all ten scriptures). The Ang is left out for sources without
  Angs. 1.9.0-1.9.2 sent only the link, but their site gives chat apps no
  preview. No gurbani in it. Plain text through Android's share sheet; no
  internet permission.
- App settings (`ui/settings/`): a menu of four pages, Appearance,
  Translations, Backup and About (owner-approved mockups on the keypad
  canvas linked below; Backup and Translations came later, without one).
  - Appearance: theme Auto (default; follows the phone) / Light / Dark, shown as
    3 cards with mini previews in the real Material You colors (`theme_mode`
    setting, `ThemeMode`). The app's dark/light comes from `MainActivity`, which
    also sets the system bar icons to match; use the `darkTheme` passed down,
    never `isSystemInDarkTheme()` directly. AMOLED black (dark mode only, so
    disabled in Light, choice kept; sets the `background` and `surface` roles
    to black, and `surfaceContainerHigh`, used by the home cards, to the darker
    `surfaceContainerLow`, the settings panel's tone).
  - Text size (app readability, owner's design): Default (1×, exactly as
    before), Medium (1.15×), Large (1.3×), a segmented row at the end of
    Appearance (`AppTextSize`, `app_text_size`). Android's own font size
    steps; 1.5× and 2× (0.1.7) were far too big, and the owner prefers names
    to numbers. Multiplies every text size proportionally on every
    screen **except the readers** (home, search incl. results/Recent/pills/
    buttons, Settings, Appearance, About), via a scaled `LocalDensity`
    (`ui/components/AppTextScale.kt`, applied per entry in `BaniNavHost`).
    The Gurmukhi keypad opts out (`WithoutAppTextScale`): no keyboard changes,
    ever. Any box holding text must grow with it: top bars use
    `appTextGrowth()`, no fixed heights around text. Stacks on Android's own
    font size, which still applies everywhere, reader included.
  - About: app icon, name, version (`BuildConfig.VERSION_NAME`), "100%
    offline" (owner: "Works offline" undersold it) and "No ads, no tracking" tags, an Open source card (MIT, link to
    the repo) and a Shabad OS card (all gurbani comes from their database, link
    to `shabados/shabados`, data version from `shabados.lock.json` via
    `BuildConfig.SHABAD_OS_*`). Links open in the browser (no network
    permission needed). GitHub mark from Octicons (MIT); no Shabad OS logo (its
    license is unknown: ask them before using it).
  - Settings rows' lines: Appearance "Theme, AMOLED black, text size"
    (owner, after 1.9.7: without AMOLED black it looked empty); Backup says **"progress"**, never "trackers", on its page and in
    its messages too (owner, after 1.9.6; the file's section is still `tracker`).
  - **Backup** (`BackupScreen`, `data/BackupRepository.kt`; owner's spec,
    Dec 2026): Export writes one JSON file, Import reads one, both through
    Android's own file picker (`CreateDocument` / `OpenDocument`: no
    permission, the app touches only the file picked). Sections:
    `settings` (every stored setting by name, `SettingsRepository.backupKinds`;
    a test fails if a new setting is missing from it), `history`,
    `bookmarks` (folders with their shabads, the next folder color),
    `tracker` (daily paaths with ISO dates of their ticks, sehaj paaths,
    counters, the next paath color). Only Shabad OS IDs, never gurbani.
    Header: `format` "bani-for-all-backup", `formatVersion` (1), app
    version, export time. **Import rules (owner):** replace, not merge; a
    section missing from the file is left alone, a section present but empty
    empties it (our exports always have every section, so a full backup
    restores everything); the whole file is checked first and a bad one
    changes nothing; bookmarks and trackers are replaced in one transaction
    (`UserDao.restore`); unknown settings are skipped; ticks older than 7
    days are dropped; a newer `formatVersion` is refused ("update the
    app"). A confirmation lists what's replaced and what stays. The page
    says the file is plain text, readable by anyone who has it.
  - **Translations** (`TranslationsScreen`, `data/TranslationsRepository.kt`;
    owner's spec, Dec 19, 2026; its icon is our own ੳ to A,
    `GurmukhiToEnglish.kt`, the ੳ a bit bigger than the A, not Material's Japanese one): teekas and translations as add-on files,
    never bundled. The page explains that the app has no internet, so each
    comes as a file: Download (opens our release in the browser), then
    come back and Import (file picker). Sections by script ("Gurmukhi"
    for now, one card per translation with a few lines about it, like
    About); once imported, "On this phone" lists it with its file size
    and Delete (confirm dialog). Success is a toast. Files come from our
    repo `adarsh1001/bani-for-all-translations` (built from the same
    Shabad OS pin, one SQLite per translation: `meta` + `lines(line_id,
    text)`; credits in its NOTICE.md). **Only our exact released files
    are accepted** (owner: a tampered file must never look like it came
    from us): each is hardcoded in `CATALOG` by byte size and SHA-256,
    and its download link is pinned to that release (never `latest`); a
    new release of a file needs an app update with the new hash. Kept in
    `noBackupFilesDir/translations` (out of Android's phone backup).
    **SQLite, not zip** (owner: a zip is too generic to open with the
    app): tapping the downloaded file and picking our app ("Translations"
    in the Open with list) imports it at once. The filter takes
    `application/vnd.sqlite3`, `application/x-sqlite3` and
    `application/octet-stream` (GitHub serves it as the last), so we're
    offered for unknown files too (accepted, as with JSON). An opened
    file starting with `{` goes to Bookmarks, anything else to
    Translations (`isTranslationFile` in `BaniNavHost`). First and only
    file so far: the Faridkot Wala Teeka (NKFT, public domain; Punjabi).
    **In the reader** (owner's spec, Dec 2026): **two choices, like Scroll
    speed**: shabads and Angs (from search, Ang search, Recent, Bookmarks)
    share one (`translation_shabads`), banis (Nitnem, More banis, Sukhmani
    Sahib) another (`translation_banis`); owner: people read translations
    with what they search, and do paath without. One translation at a time
    per choice (a one-of list with Off). Each translation lists the
    scriptures it covers (`Translation.sources`, NKFT = SGGS), and each
    reader knows its scriptures (`ReaderContent.sourceIds`: a bani's are its
    lines'), so Reader settings > Translation shows one of
    (`translationChoice`): **Choose** (one on the phone covers it), with a
    "For shabads and Angs" / "For banis" tag; **Download** (none on the
    phone, one published: "Add a translation… Go to Translations", never
    naming a translation, owner: it must scale); **Unavailable** (nothing
    published covers it: the menu row grayed out, "None for Sri Dasam
    Granth yet"). Mixed banis (Rehras Sahib, Aarti, Ardaas) show it under
    the lines that have it, nothing elsewhere, with a note; when a Dasam
    Granth translation comes, "one at a time" must become one per
    scripture (owner). Display: under each line in full (owner: no
    collapsing), Sant Lipi at a fixed weight 400, 0.7 x the
    gurbani size (`TRANSLATION_SIZE`, follows the size slider; owner: 0.5
    in 1.6.0 was too small), fixed line height
    1.35 (1.5 until 1.6.1), `onSurfaceVariant` at 78% (faded as a layer, see Gotchas). **It must read as
    belonging to the line above** (owner): the translation sits 2dp
    under its gurbani line's box (until 1.8.0 that box's bottom was trimmed
    with `Trim.LastLineBottom`; since Sant Lipi both are sized by
    `evenLines`, see Gotchas); the
    gap after it (12dp plus the next line's spacing) is unchanged; not affected by thickness, spacing or
    text color. `☬` (Shabad OS's mark where the teeka moves on) shows as a
    line break, display only, and verse numbers are kept whole as in
    gurbani (`translationText`, `keepMarkersTogether`); the teeka has no
    space before them ("ਹੈ॥੨੧॥", 17,566 of 17,884), so the word moves with
    its number. **Turning one on or off keeps your place**
    (owner): the top-most line showing when it was picked is scrolled back
    to the top once the text has changed (`keepPlace`). Auto-scroll speed
    is unchanged (owner: nobody auto-scrolls with a translation on).
- One-handed page titles (home, Settings, Appearance, Translations, Backup; **not** About, not
  search, not the readers), after Samsung's One UI, owner-approved mockup on
  the keypad canvas: the first item's visible top is 34.1% down the screen
  on every page (`CONTENT_TOP_FRACTION` in `ui/components/BigTitle.kt`;
  matched to Samsung's Settings app from the owner's S25+ screenshots,
  799px of 2340; it was 27.5% before), and the title is large
  (34sp, Samsung's Settings title size from the same screenshots; SemiBold,
  `primary`) and centered horizontally and
  vertically halfway between the very top of the screen and the top of the
  first item (owner drew it: not centered in the header alone). It's the
  first item of the scrolling content (`BigTitle`), since Material's large
  top bar can't center it; scrolling moves it under the small top bar, where
  `SmallTitle` (titleLarge, SemiBold, `primary`) fades in at the left.
- The readers hide the status bar (`HideStatusBar()` in
  `ui/components/StatusBar.kt`; owner: its icons distract). Only the status
  bar, never full screen: with the navigation bar hidden too, the first back
  swipe would only reveal the bars. Every top bar uses `TopBarInsets`, which
  keep the status bar's height while it's hidden, so the reader's title stays
  clear of the notch and pages seen during a back swipe don't shift when it
  returns. Use `TopBarInsets` on any new top bar.
- **The screen stays on in every reader**, scrolling or not (owner, after
  1.9.8; until then only while auto-scroll ran): `Modifier.keepScreenOn()`
  in `ReaderContentScreen`, so all readers have it. No permission needed.
- **Morning Nitnem, Next** (owner, 0.1.27): Japji, Jaap, Tav Prasad
  Savaiye and Chaupai Sahib end with a Next button to the following bani
  (`GurbaniRepository.MORNING_NITNEM`, `nextInMorningNitnem`); Anand Sahib,
  the last, has none. Only Next: no Previous, no Go to, nothing remembered
  (unlike Sukhmani Sahib). It turns the page in place like Ang pages
  (`BaniReaderScreen`, `key(id)`), so Back returns to the Nitnem page.
  Same button style as the Ang/ashtpadi Next, end-aligned, wrap-content so
  "Tav Prasad Savaiye" doesn't wrap.
- **Auto-scroll** (banis only: Nitnem, More banis, Sukhmani Sahib; never
  shabads or Angs; `ui/reader/AutoScroll.kt`, owner's spec, mockups "Banis:
  auto-scroll" on the keypad canvas, 0.1.27): Play left of Aa scrolls the
  page by itself; Pause (in a tonal circle) while it runs. Touching or
  flinging the page works as usual, auto-scroll waits and carries on from
  there. Moves the list with `dispatchRawDelta` (no scroll lock: a touch
  always wins; doesn't show the scroll handle or hide the title bar). Stops
  at the end; Sukhmani Sahib stops at the end of each ashtpadi, never turns
  the page itself (owner). Not saved: every
  opening starts still. **Speed** (Aa sheet, "Scroll speed", banis only):
  words a minute, turned into pixels from the lines on screen, so one speed
  fits every bani, text size and spacing (owner: no per-bani speeds). 10
  steps named by Japji Sahib's time (2,150 words): 22, 20, 18, 16, **15**
  (default), 13, 12, 10, 9, 8 minutes (`ReaderSettings.SCROLL_SPEEDS`,
  `scroll_speed` setting, the step index); caption "Japji Sahib in about N
  min". Owner set the range: slowest 22 min, fastest 8.
- Reader scroll handle (`ui/reader/ReaderScrollbar.kt`; owner picked mockup
  3a **without** a bubble: no Ang, line preview or percent, all considered
  and rejected). A pill at the right edge over the list, no track: 6x56dp
  onSurfaceVariant while scrolling, 10x64dp primary while held; 32dp-wide
  touch area. Shows only on the person's own scrolling (not the jump to a
  search result), hides 1.5 s after it stops, never while held, and can't be
  grabbed while hidden. Excluded from the back gesture while showing. Track =
  the whole text (bottom = last line); position is estimated from the average
  height of the lines on screen, with exact ends. All readers (banis,
  shabads, Ang pages); hidden when the text fits on one screen.
- Predictive back (`ui/navigation/Transitions.kt`): the current page always
  slides out to the right, whichever edge the swipe starts from (as Google's and
  Samsung's apps do; the owner first asked for "out through the swiped edge",
  then changed it), and the previous page slides in from the left (parallax),
  linear, `SPEED = 2`. Opening a page is the mirror image (owner: the old
  short slide plus quick fade looked like a jarring flicker): the new page
  slides in fully from the right over the current one, which drifts a
  quarter-screen left and dims; the back button plays the exact reverse.
  300 ms, Material's emphasized easing (`forwardTransition`,
  `backTransition`). Opening and the back button move the pages
  themselves by fractions of a pixel (`NavSlide`, a `graphicsLayer`
  translation on every page via `navSlideDecorator`; the specs tell it
  which motion is starting through `NavMotion`); Compose's own slides step
  in whole pixels, which jittered in the curve's slow end. The back swipe
  keeps Compose's slides (linear, no slow end). Navigation 3 scrubs one timeline
  with gesture progress. Keep transitions short: a leaving screen catches taps
  while it animates.
- Search: results from 3 letters (`MIN_QUERY_LENGTH`). With an empty box, search
  shows **Recent**: the last 10 shabads opened from search (`HistoryRepository`,
  its own DataStore file, most recent first, deduplicated by shabad). Only opened
  shabads are stored, never search terms. Entries are Shabad OS shabad and line
  IDs; lines missing after a data update are skipped. Search reopens in the
  last-used input mode (Gurmukhi keypad or English), saved in settings
  (`search_mode`); the input isn't drawn until it's loaded, to avoid a flip.
- Search ranking (owner's choice): scripture by scripture in `sources.ord`
  order (SGGS first); within each, lines that start with the letters, then
  other matches, each by `l.ord` (= Ang order in SGGS). Cap stays 100: the
  owner says nobody scrolls far. Filter pills (All + each source, not saved,
  reset by switching input mode) narrow letter results only, never Recent.
- Ang search: digits only (0-9 or ੦-੯), no 3-letter minimum, exact match,
  SGGS and Dasam Granth only (`ANG_SOURCES`; Ganj Nama's pages 1-10 left out).
  Digits mixed with letters aren't searched. Pills hide while digits are typed.
  An Ang opens as a whole page (`AngRoute`/`AngScreen`) with Previous/Next at
  the bottom that turn the page in place (Back returns to search). Only Ang
  pages get Previous/Next. Angs are never recorded in Recent. No index on
  `lines.page`; queries scan, ~20 ms.
- **Shabads: Previous and Next** (owner, Dec 19, 2026, as Sikhi To The
  Max has): the shabad reader (from search, Recent, Bookmarks) ends with
  two arrow buttons, **icons only** (`ShabadTurnButtons`; owner: no English
  words of ours at the end of gurbani; Ang pages name the Ang, Nitnem the
  next bani, a shabad has no short name; "Previous/Next shabad" for
  TalkBack only), to the neighbouring shabads
  in Shabad OS's own order (`shabads.ord`, one run 0-12,723 matching line
  order; `GurbaniDao.shabadAt`), **across scriptures** (Raag Mala's Next is
  Sri Dasam Granth's first shabad); hidden only at the very first and last.
  Turns in place like Ang pages (Back returns to search); a shabad reached
  this way opens at its top, nothing highlighted, and is **never recorded
  in Recent** (Recent is only what was searched for). The bookmark button
  follows the shabad on screen. Short or long, every shabad is a stop (we
  follow Shabad OS's division). Never in banis; Ang pages keep their own
  Ang Previous/Next. The teeka's lead-ins to the next shabad stay where
  Shabad OS puts them (owner: no reordering of ours; STTM shows them the
  same way).
- Sukhmani Sahib (SKMI) only is paged, one ashtpadi per page
  (`ui/reader/SukhmaniScreen.kt`; owner-approved mockups on the keypad canvas).
  The 24 pages come from the bani's own lines, split at each `ਸਲੋਕੁ ॥` heading
  (page 1 also holds `ਗਉੜੀ ਸੁਖਮਨੀ ਮਃ ੫ ॥`): no DB change. If the headings
  aren't found it falls back to one page. It opens at the ashtpadi last
  opened (`sukhmani_ashtpadi` setting, page number only, never the scroll),
  from its top, with a "Continuing from ashtpadi N" snackbar offering "Start
  from 1". Top bar: the Gurmukhi name over "Sukhmani Sahib" and, beside
  it, **"Ashtpadi N ▾" as a small filled pill that is the Go to button**
  (grid of 24, 6 per row; `AshtpadiButton`; owner's design A, "Sukhmani
  Sahib: the ashtpadi as the Go to button" on the keypad canvas, 0.1.35). Not padded to
  Material's 48dp touch height (that left a big gap under the Gurmukhi
  title, owner, 0.1.36): the pill alone is the tap target.
  It replaced a separate Go to icon: with Play and Aa, three icons pushed
  "Ashtpadi N" onto a second line. No "of 24" (owner: everyone knows).
  No progress line under the top bar (there was one until 1.9.4; owner: a
  good idea, but distracting), so the first line sits 4dp below the bar as
  in the other readers (`TITLE_GAP`). Previous/Next
  after the last line, like Ang pages. Owner's rule: it resets to 1 **only**
  when the last line of ashtpadi 24 has been fully on screen
  (`onReachedEnd`), never just for opening or passing through 24; finishing
  isn't announced (a "complete" note was removed: **no sentences of ours in
  the reader**, only controls). Last page: "‹ Ashtpadi 23" and
  "Ashtpadi 1", no arrow (owner, Dec 19, 2026; was "Start from 1", a
  sentence of ours). Previous/Next buttons (here and on Ang pages) use Material's
  icon-button padding, 16dp on the icon side (`ICON_START_PADDING`,
  `ICON_END_PADDING`); with 24dp both sides "Ashtpadi 23" wrapped on the
  left button. No progress on the home card (owner: not now). All other
  banis stay one page.
- Search keyboard: hides on any user scroll of the list (or the keypad's hide
  key) and stays hidden (saved across a trip to a shabad) until the field is
  tapped, the mode is switched or the query cleared. The system keyboard
  (English) rises only once the page has stopped sliding (`pageSettled()`
  in `Transitions.kt`): rising during the slide it resized the page every
  frame, and opening search in English looked jittery (owner, 0.1.39).
  The cursor always sits after the last letter, also when coming back from
  a shabad (owner, 0.1.40; a String-valued `BasicTextField` put it at the
  start): `QueryField` keeps its own `TextFieldValue` and moves the cursor
  to the end on outside changes (Clear, the keypad).
- Gurmukhi keypad (owner picked "design A" of 3): two vargs side by side per
  row (4 letter rows), a quieter Gurmukhi digit row on top, and hide + delete
  keys beside ਯਰਲਵੜ. Rounded-square keys, panel with rounded top corners.
  Key sizes match the owner's English keyboard: letters 50dp (24sp), digits
  42dp (20sp), 8dp between rows. Every key clicks (`KeyboardTap` haptic) as
  the finger goes down, like a phone keyboard; holding delete clears the
  whole query with the long-press click (owner, 0.1.34).
  Mockups of the 3 options vs the old keypad (private canvas):
  https://claude.ai/artifact/8dGF36Z1TD9qnDL8zDUfeK
- Search text sizes (owner's choice), as fractions of the reader's
  **default** size 38: results 0.65× with source · Ang underneath; Recent
  21sp, line only (`RESULT_SIZE`, `RECENT_SIZE`; 19sp until 1.9.3); an Ang
  result's first line is the same.
  Search never follows the reader settings (owner: reader settings apply to
  the reader only); it uses the defaults (`SEARCH_TEXT`). Recent rows have 12dp
  above and below the text (`RECENT_ROW_PADDING`); result rows 8dp (`RESULT_ROW_PADDING`; 4dp until
  0.1.23).
- Search bar (owner's design B, mockup "Search: a rounder search bar" on
  the keypad canvas, 0.1.20): one `surfaceContainerHigh` pill at the top
  with back, the box, Clear and a small ੳਅੲ / ABC switch; no title bar,
  no separate mode row; scripture filter pills fully round. Always one
  line: it grows taller with text size, never to 2 lines. The empty box's
  hint cycles every 2 s (owner's copy): "First letters" -> "E.g. ncr" ->
  "Or Ang" -> "E.g. 123" (Gurmukhi mode: ਨਛਰ, ੧੨੩). Keep the steps short:
  0.1.22's two longer hints ("First letters, e.g. ncr") barely fit
  beside the switch at the default text size. Each step shrinks to fit
  (min 12sp) before it ellipsizes (`CyclingHint`).
  The bar, the switch and the filter pills are `PillShape`, not
  `CircleShape` (owner, after 1.9.6): round tips, but the straight edges
  ease into them, so no corner shows where the roundness ends (as home's
  squircles; that curve itself would make pills boxy). The reader's pills
  too (owner, after 1.9.7): Sukhmani's "Ashtpadi N" and every
  Previous/Next button (`PageTurnButtons.kt`).
  The switch said ਗੁਰਮੁਖੀ until 1.9.6; ੳਅੲ is Gurmukhi's "ABC", drawn at
  17sp so its letters are as tall as ABC's at 14sp (owner: they must look
  the same size).
  The ੳਅੲ / ABC switch clicks (`VirtualKey` haptic, the same as
  ticking a daily paath, owner; `SegmentTick` until 1.9.2) when the mode
  changes, not when the side already on is tapped (owner).
- English search example is `ncr` (ਨਹੀ ਛੋਡਉ ਰੇ ਬਾਬਾ; shows c = ਛ), in the
  search hint (Gurmukhi mode: ਨਛਰ), the home page's new-user tip and `README.md`; keep them
  in sync. Not `snkp`: Sat Naam
  Karta Purakh is everywhere, so its results all look the same.

- **Bookmarks** (`ui/bookmarks/`, `data/BookmarksRepository.kt`,
  `data/user/UserDatabase.kt`), owner's spec:
  - **Shabads only** (opened in `ShabadScreen`: from search, home's recent
    searches or a folder), never banis or Angs. Bookmark in the
    reader's ⋮ (see "Shabad menu"): outlined = not saved, tap opens "Save to folder" (folders, then
    "New folder" last; only "New folder" when there are none); filled =
    saved, tap removes it in one step with a "Bookmark removed" toast.
  - One folder per shabad (the bookmarks table's key is the shabad ID);
    flat folders, no nesting. The saved line is the one searched for (else
    the shabad's first), shown in lists and highlighted on opening.
  - Bookmarks page (home tile): folders as a file manager's grid view
    (owner's idea, after Nautilus; mockup "Bookmarks: file-manager folders,
    VIBGYOR colors" on the keypad canvas): 3 per row, a big drawn folder
    (`FolderIcon.kt`: darker back with the tab, lighter front) with its name
    (up to 2 lines) and "N shabads" under it, no card behind; "New folder"
    last as a dashed outline with +; an empty state with a Search button.
    **Folder colors (owner's rule, 0.1.40):** the person picks one of the
    7 VIBGYOR colors (violet, indigo, blue, green, yellow, orange, red)
    when making a folder, with the same swatch row as daily paaths
    (`ColorChoice` in `ui/components/Rainbow.kt`), and can change it later. A new
    folder is offered the color after the last folder made
    (`counters.next_folder_color` in user.db). Until 0.1.39 colors were
    given automatically in creation order; folders made then keep them.
    Each folder stores its color (`folders.color`, 0-6). Muted, fixed tones (not the
    wallpaper's), deeper in light mode. The "Save to folder" sheet and
    home's Recent bookmarks cards show each folder's icon in its color.
    New and edited folders use one sheet (`FolderSheet`: name with a
    folder icon in the chosen color, the color row, Cancel/Create).
    Long-press a folder: Edit name and color, Delete (confirm dialog: deletes its
    bookmarks too). A folder's page lists its shabads newest first, each
    its saved line with source and Ang, exactly as a search result shows them
    (both use `HitText`; owner, Dec 2026: without the source, as in the
    1.3.0 preview, it looked empty);
    long-press: Move to another folder (or a new one), Remove bookmark.
    Owner chose edit/move and the delete confirmation.
  - **Sharing a folder** (owner's idea, Dec 2026): long-press a folder,
    Share (not on an empty one) opens Android's share sheet with a JSON file
    named after the folder (`ShareFolder.kt`; a `FileProvider` over
    `cache/shared` only, no permission). Import: the download icon in the
    Bookmarks top bar, and a button in the empty state; then a confirmation
    with the folder's icon, name and counts. The file is one folder of the
    backup format (`exportFolder`, `parseFolder`, `importFolder` in
    `BackupRepository`, same code as a backup's folders), `format`
    "bani-for-all-folder", version 1: name, color, shabads in order, **no
    dates**. **Import only adds** (owner): always a new folder, never merged
    with one of the same name; shabads already bookmarked are left out and
    stay where they are, and the person is told how many; if that's all of
    them, nothing is added, not even a folder. A shared folder opened in
    Settings > Backup is refused and points to Bookmarks, and a backup
    opened in Bookmarks points to Settings. **Opening
    the file from a chat** (owner, Dec 16, 2026): tapping it in WhatsApp and
    picking our app goes to Bookmarks and imports it at once, no
    confirmation (it only adds); a toast names the folder and how many
    shabads were left out, and the dialog shows only when there's nothing
    to add. An `ACTION_VIEW` filter for `application/json`, `content://`
    only: Android can't match our files alone, so we're offered for every
    JSON file (accepted), labeled "Bookmarks" in the list; other files,
    backups included, are refused with the usual messages. `MainActivity` is
    `singleTask` for this (one instance; `onNewIntent`), and ignores the old
    intent when recreated or reopened from recent apps (`fileToOpen`).
  - Home: the Bookmarks tile shows the count; below Recent searches, the 5
    latest bookmarks ("Recent bookmarks") as cards to swipe sideways (folder and line; no
    source or Ang, the cards are small, owner), hidden when there are none.
  - Stored in **user.db**, a separate Room database (`UserDatabase`,
    schema exported to `app/schemas/app.baniforall.data.user.UserDatabase/`),
    never in the bundled gurbani.db (replaced on data updates;
    `DatabaseInstaller` only deletes `gurbani-*` files). Shabads and lines by
    their stable Shabad OS IDs; lines missing after a data update are
    skipped. Any schema change needs a Room migration, never a destructive
    fallback (it would wipe people's bookmarks). Version 2 (0.1.19) added
    folder colors (`MIGRATION_1_2`: existing folders colored in creation
    order, the counter continuing after them); version 3 the Track page's
    tables; version 4 daswand, which version 5 (0.1.41, `MIGRATION_4_5`)
    dropped again with its tables and entries (see "Daswand"); version 3
    goes straight to 5 (`MIGRATION_3_5`, nothing to do). The code names
    daswand only where it must: the drop and its test, and `4.json`. One shared `UserDatabase.open` instance. Android backup is allowed,
    so it's backed up with the phone.

- **App icon** (owner's pick "K", 0.1.26; mockups "App icon: 5 new ideas"
  and "Sunrise B: ੴ as one unit" on the keypad canvas): a sun rising behind
  an open book on a deep blue sky (neela, `#14286B` to `#4A8AD8`;
  owner's pick "A" of "App icon: new background colors", Jan 2027; until
  1.9.11 navy to plum to kesri, which looked muddy), ੴ across the spread, ੧
  on the left page and the onkar on the right, each 1.26 units off the fold
  (owner halved both with the new colors), over faint lines of text that run
  parallel to the book's top and bottom edges (`text_lines`; owner noticed
  the old ones didn't). **The sun is basanti `#F4C430` and ੴ surmai (navy)
  `#0E3759`, the Nishan Sahib's colors** (owner's idea, 1.9.13; taken from
  the flag image the owner shared). Dark sky on top, light at the horizon,
  as at dawn: flipping it was mocked up and dropped. Owner's tuning: ੴ as
  one unit, not two separate letters; the ੧ about 20% taller than inside ੴ (full onkar height was too
  big), taken from a lighter weight (500) so its strokes match the onkar's.
  All three adaptive layers (`ic_launcher_background/foreground/monochrome`)
  are **generated** by `tools/icon/build_icon.py` from Noto Sans Gurmukhi
  (`tools/icon/NotoSansGurmukhi.ttf`, the app's font until 1.7.0, kept
  there only for this; fontTools + skia-pathops, build-time only); edit the
  script, not the XML. The README's logo, `docs/icon.svg`, is made from those layers
  by `tools/icon/icon_svg.py` (run it after `build_icon.py`). The monochrome layer (themed icons) cuts the letters
  out of the pages and keeps the sun clear of the book. About shows the
  same layers.

- **Track** (`ui/track/`, `data/TrackRepository.kt`; owner's spec, mockups
  "Track page: daily grid, wheels, counters" on the keypad canvas, after the
  owner's habit-tracker screenshot). One page, three sections, **all empty
  by default** (dashed hint cards that also add).
  **Everything is by hand; nothing in the readers changes or reads it**
  (owner: no one does sehaj paath on the phone). **No history, no dates**:
  the only thing kept over time is 7 days of ticks.
  - Daily paath: a habit tracker's grid. Rows are the person's own paaths
    (own title, a color from the folders' VIBGYOR, no icons; a new one is
    offered the color after the last one added, `next_daily_color`). Days
    are columns, **today first**, then the 6 days before; 3 on screen, the
    rest by swiping (all rows scroll together). Two states only: tick (in
    the row's color) or -. A day starts at local midnight; a paath done
    after midnight is ticked in yesterday's column (no special rule).
    Ticks older than 6 days ago are deleted.
    Each day's date sits in a thin ring that fills as its paaths are
    ticked; a day with every paath ticked becomes a solid green circle
    with its name in green (`DayHeader`; owner picked design C of "Daily
    paath: a day with everything done" on the keypad canvas, 0.1.40). The
    green is one fixed tone, deeper in light mode, never the wallpaper's.
  - Sehaj paath: own title, the Ang (SGGS, 1-1430) and pankti to start from
    next time, set on two iPhone-style wheels (`WheelPicker`); the pankti
    wheel lists every line on that Ang (start of the line, then "…"),
    stored by Shabad OS line ID. No notes, no dates.
  - Counters: own title, - and + (never below 0). No goal, no dates.
  - Haptics, no sound (owner): ticking and unticking a day `VirtualKey`,
    the same as counters' + and − (owner, Dec 2026; until then ticking was
    `SegmentTick` and unticking the lighter `SegmentFrequentTick`, and before
    0.1.34 Android's `ToggleOn`/`ToggleOff`, which felt too long; an app
    can't set a vibration's length without the VIBRATE permission); the Ang and pankti wheels
    a `SegmentFrequentTick` for each row passing the middle band, like
    iPhone pickers (not on opening). Through Compose's `LocalHapticFeedback`,
    so they follow the phone's touch-vibration setting.
  - Long-press (or tap a title) for Edit/Rename and Delete (with a confirm
    dialog). On a counter only the title side (left of −) opens the menu;
    the count and the gaps around − and + do nothing (owner, 0.1.40: a
    slightly missed + opened it). Stored in user.db (version 3, `MIGRATION_2_3`: new tables only).

- **Daswand: taken out in 0.1.41** (owner). It was a page off Track for
  money set aside and given, until 0.1.40. Owner: a money tracker
  doesn't fit a bani app (Track is three kinds of paath, and Daswand stood
  out), and money records are sensitive enough to want a lock, which would
  need the `USE_BIOMETRIC` permission; the app has none. It may become an
  app of its own (several "piggy banks", daswand one of them). Its
  decisions are kept in `~/Claude/Daswand/SPEC.md` (outside this repo) and
  its code at the local git tag `daswand-archive` (0.1.40; not pushed).
  user.db version 5 drops its tables (pre-release, no users relying on it).
  Don't bring money features back into this app.

- **Simran maala** (`ui/maala/`; owner's idea, design C of the mockups
  "Simran maala: 3 designs" on the keypad canvas). Opened from a small
  maala icon left of Settings on home (owner: for now; its place isn't
  settled). A 27-bead hand maala, white on **pure black whatever the
  theme**, **full screen** (status and navigation bars hidden, unlike the
  readers; a Close button since the first edge swipe may only reveal the
  bars), screen kept on. Close, hand, reset and sound sit where other
  pages' top-bar icons do (`TopBarInsets`, a 64dp bar, 4dp in; owner: they
  were lower). The thumb pulls a bead in the strip right of the maala
  (**left hand**: a swap button mirrors the whole maala, strip on the left,
  beads turning anticlockwise; `maala_left_hand`, saved, right by default;
  owner, Dec 2026): **only downward, one bead per pull** (counts after one bead's
  length, then nothing until the finger lifts; let go early and it slips
  back). Each bead: a heavy click (`HapticFeedbackConstants.LONG_PRESS`;
  owner asked for stronger than 0.1.31's `CONFIRM`; no permission, follows
  the phone's touch-vibration setting; stronger still would need the
  VIBRATE permission) and a tick (**our own synthesized sounds**,
  `tools/sound/bead_tick.py`: `bead_tick_high.wav` played, owner asked for
  higher; `bead_tick.wav`, 0.1.31's, kept to switch back; media volume).
  **Played through one steady stream** (`BeadPlayer`, an `AudioTrack` running
  while the maala is in front and the sound is on, each bead mixed into
  silence), not SoundPool, which starts and stops a track per bead: it
  doubled the 3rd tick ("ta-tak", 0.1.40) and made the Pop crackle for a few
  beads at a time (1.3.0; gone in 1.3.1, owner confirmed on the S25+). Sounds are 48 kHz. A finished round (27): two heavy clicks and "Round N complete". The guru bead (sumeru)
  stays at the top; beads slip behind it. **The count starts from 0 on
  every opening** (owner); only the sound and the hand are saved.
  **Sound choice (owner, Dec 2026):** the speaker button opens a small menu,
  Tick (default, `bead_tick_high`), Pop (`bead_pop`: short, soft, 620 to
  760 Hz, our own synthesis after phone keyboards' pop; those recordings
  are GPL, never copy one) and Off. Picking a sound plays it and keeps the
  menu open to compare. Drawn in the page, not a `DropdownMenu` (a focused
  popup can bring the hidden navigation bar back). Saved as `maala_sound`
  (on/off, as before) plus `maala_sound_choice`.
  Not scaled by the app text size.

## Code layout

- Feature packages (`ui/home`, `ui/bookmarks`, `ui/track`, `ui/reader`,
  `ui/search`, `ui/settings`, `ui/maala`) depend on `ui/components` and
  `ui/theme`, not on each other (only navigation wires them together, and
  the reader uses bookmarks' `WithBookmark`). Anything two features
  share goes in `ui/components` (Dec 2026 tidy): `PageScaffold` (the
  frame most pages use), `Sheets.kt` (`ActionsSheet`, `SheetButtons`),
  `FileImport.kt` (`fileImporter`: file picker, reading, error dialog),
  `Groups.kt` (`groupShape`, `TintedIcon`), `Rainbow.kt` (the VIBGYOR
  palette: `rainbowColors`, `rainbowColor`, `ColorChoice`). Light/dark
  is `isLightTheme()` in `ui/theme`. Since the review before 1.9.7 also:
  `MenuRow.kt` (`MenuRow`, `IconBadge`: the rows of Settings, Backup and
  Reader settings), `GurbaniText.kt` (what we do to gurbani's text for
  display: vishraams, markers) and `HitText.kt`, both out of `GurbaniLine.kt`.
- One screen per file (`NitnemScreen`, `FolderScreen`), and big screens keep
  their parts beside them (`TrackViewModel`, `DailyGrid`, `TrackSheets`; the
  reader's `PageTurnButtons`). In `BaniNavHost`, `page<Route>` is a screen
  that follows the app text size, plain `entry<Route>` one that doesn't.
  `page` takes the size as `State`, never a plain number: NavDisplay keeps an
  open page's content, so in 1.9.7 Appearance didn't change live.
- `SettingsRepository` keeps the reader's numbers in range when reading them
  (an edited backup file can hold anything): do the same for new ones.
- Imports are sorted as Android Studio does it; keep them so.

## Gotchas

- **Long-press haptics come with `combinedClickable`** (it performs
  `LongPress` itself when there's an `onLongClick`). Don't add another by
  hand: until 0.1.34 bookmarks and Track did, so a long-press buzzed twice.

- **Sheets that open the keyboard use `TextBoxSheet`** (`Sheets.kt`; New
  folder, Add daily paath): the text box is focused only once the sheet has
  finished opening. A settled Material sheet follows the keyboard by itself,
  frame by frame; one still opening restarts its animation whenever the
  keyboard moves, so it got covered and jumped up late (owner, Dec 2026).
  Material's slide is a spring that looks done at ~0.2 s but ends at
  ~0.5 s, and the keyboard felt slow (owner, 1.4.2), so this sheet slides
  for 250 ms instead, through Material's `MotionScheme`. Owner: no custom
  sheet of ours just for this.

- **The reader's title bar** hides on scroll with Material's
  `enterAlwaysScrollBehavior`, through two corrections of ours
  (`ui/reader/TopBarReveal.kt`, 0.1.37): a hidden bar comes back only
  after a 24dp pull down (`REVEAL_PULL`; any slip of a finger landing to
  stop a scroll made its icons peek out), and its color (the band left
  over the notch while hidden) comes from the list's real position, not
  Material's scroll count, which resets to 0 when a finger stops a fling,
  so the band vanished into the page color (owner wants it always there
  while scrolled).

- **Portrait only** (`android:screenOrientation="portrait"` on `MainActivity`;
  owner: the Gurmukhi keypad doesn't fit in landscape, a problem for another
  day). Android 16+ ignores this on large screens (tablets, unfolded
  foldables, smallest width 600dp+) for apps targeting API 36+, so the app
  can still rotate there; phones stay portrait.

- compileSdk is 37.2 (newer Compose needs 37.1+). targetSdk 37.
- Navigation 3: `rememberSaveableStateHolderNavEntryDecorator` lives in
  `androidx.navigation3.runtime`. The swipe edge in `predictivePopTransitionSpec`
  is 0 = left, 1 = right (currently unused).
- **Release signing:** the key is `~/keys/bani-for-all.jks` (alias `bani-for-all`),
  with credentials in `~/.gradle/gradle.properties` (`baniforall.*`). Neither is
  ever committed. Without them, release builds fall back to the debug key. Every
  public APK must be signed with this key, or users can't update.
- **Releases:** tagged `vX.Y.Z`, with the APK attached. 0.1.x were
  pre-releases (`--prerelease`); **1.0.0 (Dec 14, 2026) was the first full
  release**, and releases since are full releases (marked Latest), titled with
  the version only (e.g. "1.0.1": the app may be renamed before a store
  release; the package ID `app.baniforall` must never change, or installs
  can't update). 1.1.0 (transliteration) was a pre-release, withdrawn
  and deleted with its tag; 1.0.1 (code 45) is 1.0.0's app and data again,
  published as a preview (owner's choice) so phones on 1.1.0 could update
  back. Version codes only go up: never reuse or lower one. Bump `versionCode` and `versionName` in
  `app/build.gradle.kts` for every release; Android won't update to an equal or
  lower `versionCode`.
  Releases are built and signed only on the owner's computer (the key never
  leaves it; the owner doesn't use cloud sessions for this project). Release
  notes follow the previous release's format: "Changes since", Install,
  SHA-256, the Shabad OS commit (1.0.0's listed the features instead). After publishing, download the asset back and
  compare its checksum, and check the prerelease flag and tag.
- `FirstLetters.normalizeGurmukhi`/`normalizeLatin` silently drop digits, so
  `SearchViewModel` must classify the query (letters / digits / mixed) BEFORE
  normalizing, or "snk1" would search "snk".
- **Every gap between gurbani lines, wrapped or separate, is equal and set
  only by line spacing** (owner's rule). Compose trims line-height space
  above the first and below the last line of a text block by default, so
  `GurbaniLine` uses `Trim.None` (centered), and has no vertical padding.
  Since Sant Lipi (1.8.0) that isn't enough: the font asks for 1.66x its
  size per line (hhea 1130/-532) and the default spacing is 1.3x, and when
  a line height is shorter than the font, Compose adds padding above the
  first line and below the last one of each text (so tall marks aren't
  clipped), never between wrapped lines: separate lines drifted apart
  (owner noticed). So `evenLines` in `GurbaniLine.kt` sizes each gurbani
  and teeka block by its baselines: one (rounded-up) line height per line,
  baselines where Compose centers them (`FONT_ASCENT`/`FONT_DESCENT`, Sant
  Lipi's metrics: update them if the font changes). Robolectric doesn't
  lay out text with real font metrics, so no unit test can see this: check
  on the phone.
- **Never draw Sant Lipi in a see-through color letter by letter.** Its
  letters overlap where their top lines join, so a translucent text color
  paints the overlaps twice and shows a faint bright seam at every join
  (owner saw it in the teeka, 1.8.1). Draw the text solid and fade it as a
  whole with `graphicsLayer { alpha = ... }` (an offscreen layer), as the
  teeka does; put the layer inside `evenLines` so tall marks aren't clipped.
- **Sant Lipi's top line must start and end on whole pixels** (`sharpText`
  in `ui/components/SharpText.kt`, after 1.8.2). Where an edge of the
  shirorekha falls partway through a pixel row, overlapping letters paint
  that soft row twice: a bump at every join, distracting in gurbani too
  (owner). The font has no hinting to prevent it. shabados.com looks cleaner
  because its text size happens to put the top edge on a whole pixel
  (measured from screenshots). So `GurbaniLine` nudges the size (~1%) and
  the font weight (up to half a pixel of thickness) so both edges land on
  pixels, for gurbani, teeka, search results and Recent. Line height still
  comes from the size picked. Side effect: the line's thickness moves in
  whole pixels, so some neighbouring steps of the Thickness slider look the
  same. The edge heights are measured from the font: measure again if it
  changes. **Everywhere, not just gurbani** (owner: once you notice it,
  it's hard to unnotice): any Gurmukhi text of more than one letter (bani
  names, reader titles, home, Track, bookmarks, search box and hint,
  Translations) takes its style through `sharpGurmukhi(style)`; use it for
  new ones too. Single letters (keypad keys, slider labels) and Nitnem's
  numbers have no joins, so they don't.
  **Whole pixels must be those of the size really drawn** (`drawnDensity`,
  after 1.9.6): `Text` doesn't use `AppTextScale`'s own conversion, only
  its density and font scale, so at Medium and Large the nudge was worked
  out for a size never drawn. A text field does use `LocalDensity` itself
  (the search box passes it). A sheet has its own density: call
  `sharpGurmukhi` inside it, never pass in a style made outside.
- **Bindi before bihari is swapped for display** (`drawableBindi` in
  `GurbaniText.kt`, after 1.9.9): Shabad OS stores ਂ + U+200D + ੀ (67
  lines, all SGGS, e.g. 7CM5, Ang 695), but Android's text engine
  (HarfBuzz) ends the syllable at the joiner and draws a dotted circle
  under the ੀ. We show ੀ + ਂ + U+FE00 instead, Sant Lipi's own form for
  HarfBuzz (its README, "Bihari Nasals"; shabados.com uses it too); it
  looks the same as intended, bindi first. The database keeps the joiner. So
  any gurbani line shown must go through `withoutVishraams` or
  `withVishraamColors`. Not in the Faridkot Teeka (checked). `hb-shape`
  with the font shows such problems on the computer (look for `uni25CC`).
  Four other lines get a dotted circle from Shabad OS's own text, a mark
  right after a space: left as is, see Known issues.
- Verse-number markers (॥੪॥੨॥ at any depth, and Dasam Granth's
  ॥੧॥੪੮॥ਅਫਜੂੰ॥) never wrap halfway: `keepMarkersTogether` in `GurbaniText.kt`
  adds an invisible U+2060 word joiner after each ॥ followed by a digit, or
  closing a number and followed directly by letters. Display only (the DB is
  untouched). Owner's rules: a lone ॥, a ॥ between plain words
  (`word॥word`) and ॥ ਰਹਾਉ ॥ (it has spaces) wrap as before; markers wider
  than the whole line may still break. Every marker in the data sits inside
  one line, so none spans two lines or Angs (checked Dec 2026).
- **Subscript numerals in some headings** (Dec 19, 2026): 36 raag
  headings carry Latin subscript digits (U+2080-2089) in Shabad OS's text,
  e.g. "ਗਉੜੀ₂ ਮਹਲਾ ੫ ॥" (line J88V, Ang 212), "ਗਉੜੀ ਕਬੀਰ ਜੀ ਤਿਪਦੇ₁₅ ॥",
  all in SGGS, Angs 204-393, Gauri and Asa only. **The printed saroop has
  them** (owner's saroop PDF, Ang 212): a tiny, thin Gurmukhi numeral right
  under the word's last letter (੨ under ੜ of ਗਉੜੀ). Shabad OS's site draws
  them so too; STTM hides them. **Kept** (owner): Sant Lipi draws each as a
  small Gurmukhi numeral with zero advance width under the word (`uni2082`
  bounds x -228..-44, y -403..-100, 1000 upm). (Under Noto, until 1.7.0,
  they fell back to Roboto and looked like English digits.) Meaning
  unknown: not the number of shabads under the heading; in Mahala 5's
  Gauri they count 1-6 and restart at "ਰਾਗੁ" headings, elsewhere they jump.
  The owner is asking Shabad OS and elders. First-letter search ignores them.
  They reach 0.42-0.47x the text size below the baseline, past a line's own
  space (0.35x at spacing 1.3), so a highlighted line right under one is
  drawn behind its neighbours (`zIndex(-1f)` in `ReaderScreens.kt`), or its
  background cuts the numeral (owner, 1.8.3; chosen over extra spacing,
  which would break the equal gaps).
- **The highlight ends 0.1x the text size above** the bottom of its line's
  own space (`HIGHLIGHT_TRIM` in `GurbaniLine.kt`; owner, after 1.9.0: its
  bottom edge hugged the next line; the top was right, so it never moves).
  Sant Lipi's letters sit high in their line: on average 0.15x the size
  above the tallest mark, 0.25x below the lowest (all of SGGS, at
  spacing 1.4; the 0.1x difference is the same at any spacing). Only the
  color is trimmed, never the text. Measure again if the font changes.
- English search maps each English letter to a set of Gurmukhi letters
  (`FirstLetters.LATIN_TO_GURMUKHI`, documented in `docs/english-search-mapping.txt`;
  keep them in sync) and runs ONE SQLite `GLOB` query over the Gurmukhi
  `first_letters` column, e.g. `[ਟਠਤਥ][ਕਖ]`. Don't generate letter combinations
  and query each: they multiply (4 options per letter). Both searches ignore a
  leading ੴ when ranking. The `first_letters_latn` column is unused (always empty).
  Search performance is settled (Dec 2026): the query reads all 141k lines (any
  "match anywhere" search must), about 19 ms median and 36 ms worst on a laptop,
  where reading the rows alone takes 12 ms. A covering index and an in-memory
  matcher were measured and rejected as not worth it; FTS can't do the letter
  groups. Don't re-optimize without a measured problem.

## Known issues

- **One test fails now and then**: `TranslationsTest`, "a file opened with
  the app that isn't ours is refused with a message", times out after 10 s
  waiting for the import to finish (twice on Jan 1, 2027, each time in the
  first full run after a code or resource change). Cause not found: it
  passed 15 other full runs, 7 of them under heavy CPU load, and with a file
  that took 3 s to read, so a slow file isn't it. If it fails again, keep
  that run's report before rerunning (a rerun overwrites it).

- **Jitter at the end of opening a page is still there** (owner, Dec 14,
  2026), less than before 0.1.38's fractional slides but visible. Tried in
  1.2.1 (withdrawn, reverted; version code 47 is used up): Samsung's own
  timing, measured from a 120 Hz screen recording of its Settings (opening
  450 ms, `CubicBezierEasing(0.2, 0.6, 0.05, 1)`; back button 410 ms,
  `(0.2, 0.4, 0.05, 1)`). The jitter got **more** obvious, so duration and
  curve aren't the cause: something per frame is, and a longer slow glide
  only shows it for longer. Suspects to check next, measuring before
  changing anything: (1) whether the fractional `graphicsLayer` translation
  really reaches the screen fractionally, or text is snapped to whole
  pixels as it's drawn (glyph positions, or the layer itself); (2) uneven
  frame pacing (a late or doubled frame) during the slide, e.g. from
  composition or layout work while it runs. Compare frame by frame with a
  recording of Samsung's Settings (which records every 8.3 ms while
  moving); the analysis approach from Dec 14 (match each frame to the
  settled page shifted sideways) gives the page's position per frame.

- **Four lines show a dotted circle because of the text itself** (found Dec
  30, 2026): a vowel sign or bindi right after a space, with no letter to
  sit on. The only four such lines in the data:
  - WC1E, shabad F25, Sri Dasam Granth Ang 77, Chandi Charittar Ukat Bilas,
    the dohra after ॥੨੭॥: `ਚੰਡ ਕੋਪ ਕਰਿ ਚੰਡਿਕ ਾ; ਏ ਆਯੁਧ ਕਰਿ ਲੀਨ ॥`
    (Shabad OS's source: SGPC's Das Granthi, July 2014).
  - PFJE, shabad 27A, Divan-i-Goya, Rubaiyia, in the verse ending ॥੫॥:
    `ਮਾਣ ਜਾਨਿਬਿ ਗ਼ੈਰ ਚੂੰ ਂਨਿਗਾਹ ਬਿਕੁਨੇਮ ॥`
  - DWKA, shabad 948, Zindagi Nama ॥੩੬੨॥: `ਜਾਂ ਬ-ਜਾਨਾਂ ਦਿਹ ਕਿ ਤਾ ਜਾਨਾਂ ਂਸ਼ਵੀ ॥੩੬੨॥`
  - Q51Y, shabad 948, Zindagi Nama ॥੪੮੭॥: `ਯਾ ਇਲਾਹੀ ਦੂਰ ਦਾਰ ਅਜ਼ ਂਚਸ਼ਮਿ ਬਦ ॥੪੮੭॥`
    (source of these three: Shabad OS's GSNL; their README lists Bhai Nand
    Lal Granthavali, ed. Ganda Singh, 2009, on archive.org).

  shabados.com shows the circle too (WC1E, owner checked). BaniDB, which
  Sikhi To The Max uses, has the same spacing in WC1E and Q51Y (the other
  two not checked), so the two may share an older digital text (not
  confirmed). **Typo or deliberate: not known**, no print checked yet.
  Owner: **no change in our app**; later, ask Shabad OS neutrally to confirm
  from printed saroops whether it's deliberate or a typo. Don't suggest an
  answer or a corrected spelling: we don't want to influence their decision.

## Fixed (kept for the record)

- Opening a page (most visible Home -> Track) looked jittery towards the
  end of the slide; going back didn't (owner, Dec 2026). **Measured
  (Dec 14, 2026, S25+ over USB):** every app frame took ~1 ms of its
  8.3 ms; screen recordings of 6 Settings openings showed a new position
  every 8.3 ms with no missed frames, the page moving in whole-pixel steps
  that shrink to 4, 4, 2, 2, 2, 1 px in the emphasized curve's long slow
  end, which is on screen when opening (the eye follows the text) and off
  the right edge when going back. (0.1.35's 40 ms wait before the slide
  didn't help and was reverted.) **Fixed in 0.1.38** (owner: smoother)
  by fractional-pixel slides (`NavSlide`, see "Predictive back" above),
  and opening search in English in 0.1.39 (the keyboard waits for the
  slide). If the end ever feels draggy, try a curve with a shorter slow
  end.
  Recording the owner's screen over adb needs the owner's go-ahead, and
  any script that taps must check the app is in front before every tap
  (a stray Back once sent taps to the launcher and another app).

## Parked ideas

- A "sunrise to night" Nitnem card: a fixed diagonal gradient (lime-yellow
  sun, orange evening, violet, deep blue moon) with morning, evening and
  night colored bani buttons. Mockups on the canvas ("Nitnem card: sunrise
  to night"). The owner liked the idea but not how it looked in light mode;
  revisit later. A yellow button can't stand out on a light yellow card
  (contrast ~1.4:1), so it needs a different light-mode treatment.

## Roadmap (not implemented yet)

- **Sant Lipi: what's left of the retune** (the reader's defaults are done:
  38, 400, 1.3). Check ~10 marked lines on the S25+ against shabados.com
  (e.g. ਕਥ︁ਯੋ open yayya, line 00AA; ਸਗਲਂ‍ੀ, 0QM8; ਗਉੜੀ₂, J88V), then with the
  owner if needed: teeka 0.7 and its line height, search result size;
  check FitColumnsGrid, the one-line search bar and the keypad still fit.

0. **Web version from the same codebase** (Compose Multiplatform, web target):
   follow the step-by-step plan in `docs/web-support.md`, one step at a time,
   ticking steps off there and writing findings under them. Owner: small
   steps, Android app unchanged at every step. PR #1 (a separate JavaScript
   web app by another contributor) stays open meanwhile; reply on it when
   there's news.

1. **Transliteration: waiting on Shabad OS** (owner, Dec 14, 2026). Built in
   1.1.0 (pre-release, withdrawn): English and Hindi from Shabad OS's
   `gurmukhi` library, a reader setting Off / English / Hindi. Removed because
   the library's `Latin` style spells like ISO 15919 (ਚ = c, ਛ = ch, ੈ = ē,
   ੌ = ō, ॥ = ‖: "sac", "hē"), not as sangat reads (sach, hai). A respelling
   table of ours would have fixed it, but the owner doesn't want to change
   gurbani's English on our own terms: Shabad OS should handle it. **Next:**
   the owner raises it with Shabad OS after they answer the open ticket
   (missing banis, translation licensing); until then, don't bring it back. Hindi (`Script.DEVANAGARI`) looked right. The whole
   implementation is in commit `adb908d` (reverted in the next commit), ready
   to bring back: `translit_hi` column (gurbani.db version 2), build_db.py
   building the library from the pinned commit (`packages/gurmukhi`, Rust
   1.98.1 via rustup in `~/.cargo/bin`, `cargo build --release --features
   bindgen`, then `uniffi-bindgen generate --language python`, cached per
   commit), the Aa-sheet setting, readers only, search without it. The
   library isn't on PyPI/npm/Maven despite its README (checked Dec 2026).
2. **Translations.** Settings page and import done (see "Translations"
   under App settings); the reader part is next. Status of the sources
   (researched Dec 18, 2026; Shabad OS answered ticket #47 "In short -
   yes!", pointing to their README's public-domain statement, but they
   don't hold the translators' copyrights): Faridkot Teeka is public
   domain (written 1877-1883, published 1906-1924; Bhai Baljinder Singh's
   © on his 2005 retyped edition covers only his typing; we checked
   Shabad OS's text matches it word for word), shipped first. English:
   only Sant Singh Khalsa (DSSK) and Manmohan Singh (SBMS) cover all of
   SGGS in the data. DSSK is the preferred English (modern, most used)
   but under copyright: ask SikhNet for permission first; SBMS (SGPC,
   translator died 1969 per one source) is the fallback. Sahib Singh
   (PSST, died 1977) is under copyright in India until 2038.
   Older notes: check each translator's copyright and license first. Shabad
   OS lists sources (e.g. Sahib Singh, Bhai Vir Singh, Manmohan Singh) without
   clearing them, and v1 deliberately ships none.
   **Parked, decided: an add-on, never bundled** (owner, Dec 16, 2026), even
   if we get permission to bundle: other apps ship every translation and
   pass 100 MB, when people read one at a time and many read none. Idea:
   the app links to a file, the person downloads it in the browser (no
   network permission) and imports it, one translation per file.
   Findings (Dec 16, 2026): `shabados/database` release `v5.0.0-next.0`
   (May 2025, a pre-release in the archived repo, so it may vanish) has one
   SQLite per source, `asset-<ID>.sqlite`, table `asset_lines` (`line_id`,
   `type` = 'translation', `data`, language in the `additional` JSON). Every
   line ID in SBMS and PSST is in our DB. SGGS: DSSK (Sant Singh Khalsa, en,
   10 MB), SBMS (Manmohan Singh, en + pa, 25 MB), PSST (Sahib Singh, pa,
   31 MB), NKFT (Faridkot Teeka, pa, 19 MB; probably out of copyright,
   unconfirmed). Design notes: check the file, copy only its translations
   into a separate database, look them up by line ID; keep that database out
   of Android's backup (25 MB limit per app, or bookmarks may stop being
   backed up). **Before building or linking:** linking lowers the copyright
   risk but doesn't remove it, so ask Shabad OS (ticket #47) whether
   linking is fine and which translations they have permission for.
   **Ticket #47 (Dec 18, 2026):** Harjot said "In short - yes!" (their
   README's public-domain statement); bhajneet asked what AI agents tell
   us, to improve their docs. The owner replied the same day: explained
   why the modern translations' basis is unclear and asked whether Shabad
   OS has permission (e.g. from Dr. Sant Singh Khalsa or SGPC) that
   extends to apps, and if not, whether we should ask the rights holders
   ourselves. Waiting on their answer before shipping any modern
   translation.
3. ~~Bookmarks in folders~~: done (see "Bookmarks" above).
5. **Larivaar** (gurbani with the words joined; in README's "Planned"):
   waiting on the owner, who is consulting elders and looking at a
   relative's Larivaar saroop. Findings, questions for elders and a
   checklist for the saroop: https://claude.ai/artifact/GunskRNcEFnsgsyDxpWCvm
   (Dec 14, 2026). Technical notes: display only (join words, the DB stays
   padd chhed), an invisible U+200B between words so lines still break at
   word ends, alongside `keepMarkersTogether` in `GurbaniText.kt`; open
   questions include spacing of ॥ and verse numbers, headings, a "Larivaar
   Assist", and vishraam colors. Don't build until the owner has answers.
6. **Missing banis: Shabad OS said yes, PRs welcome** (owner's ticket on
   `shabados/shabados`, posted Dec 14, 2026, also asking about translation
   licensing). Elders pointed out common banis missing from More banis; the
   text is in the data, only Shabad OS's bani definitions are missing:
   Basant Ki Vaar = shabad `QMT` (Ang 1193, one whole shabad); Sukhmana
   Sahib = the six Bilaval Mahalla 4 ashtpadis `LWG`, `33E`, `DXZ`, `EGE`,
   `CM9`, `9ND` (Angs 833-836; confirm with elders it's all six). Owner:
   **never define banis ourselves** (no table of our own in the DB); the
   ticket asked whether Shabad OS will add them. **Both Harjot and
   bhajneet (Dec 18, 2026): send PRs, "don't be shy about adding any
   banis you want to use if it's already sourced from our DB".** Owner
   plans PRs following the Sundar Gutka (Basant Ki Vaar, Sukhmana Sahib,
   Kuchajji and more); they reach the app through `build_db.py --update`.
   Confirm each bani's exact panktis with the elders first.
4. ~~Track page~~: done (see "Track" above). Daswand was built, then taken
   out (see "Daswand").
