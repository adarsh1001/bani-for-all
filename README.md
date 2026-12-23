<p align="center">
  <img src="docs/icon.svg" width="128" alt="Bani For All app icon: a sun rising behind an open book, ੴ across its pages">
</p>

<h1 align="center">Bani For All</h1>

An offline, open-source Android app for reading gurbani: search any shabad by
the first letter of each word, and open daily banis (Nitnem, Rehras Sahib,
Sohila Sahib and more) in one tap.

> [!NOTE]
> **Found a problem?** Bani For All is in active development. If you find a
> bug, a rendering problem, or a mistake in how gurbani is displayed, please
> [open an issue](https://github.com/adarsh1001/bani-for-all/issues). Reports
> with the bani or shabad, the line, your phone model and a screenshot help most.

<p align="center">
<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/home-dark.jpg">
  <img src="docs/screenshots/home-light.jpg" width="30%" alt="Home: Nitnem, More banis, Bookmarks and Track, with recent searches">
</picture>
<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/nitnem-dark.jpg">
  <img src="docs/screenshots/nitnem-light.jpg" width="30%" alt="Nitnem: the daily banis in reading order">
</picture>
<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/reader-dark.jpg">
  <img src="docs/screenshots/reader-light.jpg" width="30%" alt="Japji Sahib in the reader">
</picture>
</p>
<p align="center">
<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/search-dark.jpg">
  <img src="docs/screenshots/search-light.jpg" width="30%" alt="First-letter search with the Gurmukhi keypad">
</picture>
<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/bookmarks-dark.jpg">
  <img src="docs/screenshots/bookmarks-light.jpg" width="30%" alt="Bookmarks in colored folders">
</picture>
<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/track-dark.jpg">
  <img src="docs/screenshots/track-light.jpg" width="30%" alt="Paath tracker: daily paath, sehaj paath">
</picture>
</p>
<p align="center"><sub>Screenshots follow your browser's light or dark theme.</sub></p>

## Features

- **Zero permissions.** The app asks for no permissions at all, not even
  internet: everything works offline, and the build fails if a network
  permission ever sneaks in (see `app/build.gradle.kts`).
- **Modern and lightweight.** Material You design that takes its colors from
  your wallpaper, in light, dark or automatic theme, with an AMOLED black
  option. Built with Kotlin and Jetpack Compose to current Android standards;
  the whole app, gurbani included, is about 17 MB.
- **Daily banis** in one tap, in reading order: Japji Sahib, Jaap Sahib, Tav
  Prasad Savaiye, Chaupai Sahib, Anand Sahib, Rehras Sahib and Sohila Sahib,
  plus Ardaas.
- **22 more banis**, such as Sukhmani Sahib, Asa Ki Vaar, Shabad Hazare and
  Salok Mehla 9; pin the ones you read to the top. **Sukhmani Sahib** opens one ashtpadi per page, picks up at
  the ashtpadi you last read, and lets you jump to any of the 24.
- **First-letter search** with an on-screen Gurmukhi keypad (ੳ ਅ ੲ ਸ ਹ …), or
  in English letters: type the first English letter of each word, e.g. `ncr` for
  ਨਹੀ ਛੋਡਉ ਰੇ ਬਾਬਾ. One English letter covers every Gurmukhi letter it can
  stand for (here `c` = ਚ or ਛ); see [`docs/english-search-mapping.txt`](docs/english-search-mapping.txt).
  Type a number to open an Ang of Sri Guru Granth Sahib or Sri Dasam Granth,
  filter results by scripture, and reopen recent shabads.
- **Bookmarks:** save shabads into folders, each in a color you pick; the
  latest ones show on the home page. Share a folder as a file; tap one
  that someone sent you and open it with the app to import it.
- **Share a shabad:** sends where it's from and a link to its page on Shabad OS's site.
- **Paath tracker:** tick your daily paaths over the last 7 days, keep your
  place in a sehaj paath (Ang and pankti), and count extra paaths.
- **Comfortable reading:** text size, thickness, line spacing and color;
  optional vishraam (pause) coloring; auto-scroll for banis at a speed you set;
  a scroll handle for long pages; and a larger text size for the rest of the
  app.
- **Private by design:** no accounts, no ads, no tracking, nothing collected.
  Your bookmarks and tracker stay on your phone (included in Android's own
  backup, if you use it).
- **Backup:** export your bookmarks, progress, recent searches and settings
  to one file, and import it on another phone.
- Up-to-date gurbani text from the [Shabad OS](https://github.com/shabados/shabados)
  database, displayed exactly as published.

Planned: transliteration, translations, and Larivaar (gurbani with the words joined, as in a Larivaar saroop).

Requires Android 12 or newer. Built with Kotlin, Jetpack Compose, Material 3 and Room.

## Gurbani text: Shabad OS

All gurbani in this app comes from the **[Shabad OS Database](https://github.com/shabados/shabados/tree/main/database)**,
a digital representation of Sikh Bani and other Panthic texts with a public,
sangat-sourced log of corrections, maintained by the
[Shabad OS](https://www.shabados.com) volunteers. Bani For All would not exist
without their work. Thank you.

- Shabad OS identifies gurbani and panthic texts as being in the
  [public domain](https://creativecommons.org/publicdomain/mark/1.0/), on the
  condition that the honor and reputation of the original works are maintained:
  no adding to, deleting from, altering or adapting the words. Bani For All
  displays the text unchanged.
- The exact Shabad OS commit the bundled data was built from is recorded in
  [`tools/build-db/shabados.lock.json`](tools/build-db/shabados.lock.json).
- Text corrections belong upstream: if a word itself is wrong, please report it
  to [Shabad OS](https://github.com/shabados/shabados/issues) so every app
  benefits. If it's wrong only in this app, report it [here](https://github.com/adarsh1001/bani-for-all/issues).

See [`NOTICE.md`](NOTICE.md) for all third-party attributions.

## Building

Requirements: Android Studio (or the Android SDK with its bundled JDK) and
Python 3.11+ (for the data pipeline only).

```sh
./gradlew installDebug        # build and install on a connected phone
./gradlew assembleRelease     # optimized build
```

Published APKs (the GitHub releases) are signed with the project's own
release key, which is kept offline and never committed. Builds made without it
are signed with the local debug key, so they install fine for testing but
can't update a released install.

### Updating the gurbani data

The bundled database (`app/src/main/assets/db/gurbani.db`) is generated from
Shabad OS's source files and committed, so app builds never need the network.

```sh
python3 tools/build-db/build_db.py --update   # pin the latest Shabad OS commit and rebuild
python3 tools/build-db/build_db.py            # rebuild from the pinned commit
```

If you change a table in `app/src/main/java/app/baniforall/data/db/Entities.kt`,
compile the app first (Room exports the schema to `app/schemas/`), then rebuild
the data.

## License

Bani For All is released under the [MIT License](LICENSE).

Third-party components keep their own licenses, all compatible with MIT:
gurbani text from Shabad OS (public domain, with Shabad OS code under MIT), Shabad
OS's Sant Lipi font (SIL Open Font License 1.1; the app icon's letters come
from Noto Sans Gurmukhi, also OFL) and AndroidX/Kotlin libraries
(Apache 2.0, plus one BSD-3-Clause component). Details and full license texts:
[`NOTICE.md`](NOTICE.md) and [`licenses/`](licenses/).
