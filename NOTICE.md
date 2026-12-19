# Third-party notices

Bani For All's own code is MIT licensed (see `LICENSE`). It bundles or derives
from the following works.

## Gurbani text: Shabad OS Database

Source: https://github.com/shabados/shabados (`database/collections`). The
exact commit is recorded in `tools/build-db/shabados.lock.json`.

Shabad OS identifies the gurbani and panthic texts as being in the
[public domain](https://creativecommons.org/publicdomain/mark/1.0/), on this
condition:

> The honor and reputation of the original works are to be maintained.
> Derogatory treatments (including adding to, deleting from, altering of, or
> adapting) the words in a way that distorts or mutilates the original work is
> forbidden.

Bani For All displays the text unchanged. The only exceptions are display
options, such as hiding vishraam (pause) marks, which the user chooses.
Translations and commentaries from the database are **not** included.

Shabad OS database code: MIT License, Copyright (c) Shabad OS Organization and
Contributors. Full text in `licenses/MIT-ShabadOS-database.txt`.

The source text uses Sant Lipi markup for a few letter forms (e.g. pairin
yayya). The data pipeline (`tools/build-db/build_db.py`) converts it to standard
Unicode, using the conversion table from Shabad OS's `gurmukhi` library
(https://github.com/shabados/shabados/tree/main/packages/gurmukhi, MIT License;
full text in `licenses/MIT-ShabadOS-gurmukhi.txt`). The letters are unchanged;
only how they are encoded changes.

## GitHub mark (Octicons)

The GitHub logo on the About screen (`res/drawable/ic_github.xml`) comes from
GitHub's Octicons (https://github.com/primer/octicons, `mark-github-24.svg`).
MIT License, Copyright (c) 2026 GitHub Inc.; full text in
`licenses/MIT-Octicons.txt`. It is used only to link to GitHub, as GitHub's
logo guidelines allow.

## Sant Lipi font

The app draws all Gurmukhi in Sant Lipi (`res/font/sant_lipi.ttf`), Shabad
OS's typeface, made for their gurbani text. Source:
https://github.com/shabados/shabados (`packages/sant-lipi`; the file is
`apps/android/app/src/main/assets/SantLipi-VF.ttf` at the Shabad OS commit
our data is pinned to). Copyright (c) 2022 - Present, Shabad OS. Licensed
under the SIL Open Font License 1.1; full text in `licenses/OFL-SantLipi.txt`.
The ੳ in the Translations icon (`GurmukhiToEnglish.kt`) is an outline from it.

## Noto Sans Gurmukhi font (app icon only)

The app icon's letters are outlines taken from Noto Sans Gurmukhi
(`tools/icon/NotoSansGurmukhi.ttf`, used only by `tools/icon/build_icon.py`;
the font itself is not in the app). Source:
https://github.com/google/fonts/tree/main/ofl/notosansgurmukhi
Copyright 2022 The Noto Project Authors. Licensed under the SIL Open Font
License 1.1; full text in `licenses/OFL-NotoSansGurmukhi.txt`.

## Android libraries

The app ships 143 libraries (as of December 2026). All are licensed under the
Apache License 2.0 (AndroidX, including Jetpack Compose, Material 3, Room,
Navigation 3, Lifecycle and DataStore; the Kotlin standard library and kotlinx;
Okio; Guava), except:

- `androidx.datastore:datastore-preferences-external-protobuf`, a repackaged
  copy of Protocol Buffers: BSD 3-Clause License.
- SQLite, compiled into `androidx.sqlite:sqlite-bundled`: public domain.

Full license texts: https://www.apache.org/licenses/LICENSE-2.0 and
https://github.com/protocolbuffers/protobuf/blob/main/LICENSE.
