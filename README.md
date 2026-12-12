# Bani For All

An offline, open-source Android app for reading gurbani: search any shabad by
the first letter of each word, and open daily banis (Nitnem, Rehras Sahib,
Sohila Sahib and more) in one tap.

> [!WARNING]
> **Bani For All is in active development.** If you find a bug, a rendering
> problem, or a mistake in how gurbani is displayed, please
> [open an issue](https://github.com/adarsh1001/bani-for-all/issues). Reports
> with the bani or shabad, the line, your phone model and a screenshot help most.

## Features

- **Fully offline.** The app has no internet permission at all, and the build
  fails if one ever sneaks in (see `app/build.gradle.kts`).
- **First-letter search** with an on-screen Gurmukhi keypad (ੳ ਅ ੲ ਸ ਹ …), or
  in English letters: type the first English letter of each word, e.g. `ncr` for
  ਨਹੀ ਛੋਡਉ ਰੇ ਬਾਬਾ. One English letter covers every Gurmukhi letter it can
  stand for (here `c` = ਚ or ਛ); see [`docs/english-search-mapping.txt`](docs/english-search-mapping.txt).
- **Daily banis** in reading order: Japji Sahib, Jaap Sahib, Tav Prasad Savaiye,
  Benti Chaupai Sahib, Anand Sahib, Rehras Sahib, Sohila Sahib, plus Aarti, Asa
  Ki Vaar, Salok Mehla 9, Shabad Hazare, Sukhmani Sahib and Ardaas. Where banis
  differ by tradition, the SGPC (Sikh Rehat Maryada) version is used.
- **Comfortable reading:** adjustable text size, thickness and line spacing;
  optional vishraam (pause) coloring; Material You colors from your wallpaper;
  light, dark or automatic theme; AMOLED black mode.
- Up-to-date gurbani text from the [Shabad OS](https://github.com/shabados/shabados)
  database, displayed exactly as published.

Planned: transliteration, translations, and bookmarking shabads into folders.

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

Release builds are currently signed with the local debug key, for testing only.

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
gurbani text from Shabad OS (public domain, with Shabad OS code under MIT), the
Noto Sans Gurmukhi font (SIL Open Font License 1.1) and AndroidX/Kotlin libraries
(Apache 2.0, plus one BSD-3-Clause component). Details and full license texts:
[`NOTICE.md`](NOTICE.md) and [`licenses/`](licenses/).
