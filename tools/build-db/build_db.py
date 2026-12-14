#!/usr/bin/env python3
"""Build Bani For All's bundled gurbani database from Shabad OS source data.

Shabad OS keeps its database as TOML files in the shabados/shabados monorepo
(database/collections). This script:

  1. checks out those files at the commit pinned in shabados.lock.json
     (or, with --update, at the latest commit on main, and re-pins);
  2. creates an empty SQLite database from the schema Room exported to
     app/schemas/ (so the app's Room layer accepts it as-is);
  3. loads sources, sections, shabads, lines and banis, adding search columns;
  4. writes app/src/main/assets/db/gurbani.db and gurbani.version.

Usage (from the repository root):
    python3 tools/build-db/build_db.py            # build from the pinned commit
    python3 tools/build-db/build_db.py --update   # move the pin to latest main, then build

Transliteration (English: lines.translit; Hindi: lines.translit_hi) comes from
Shabad OS's `gurmukhi` library, taken from the same commit as the data
(packages/gurmukhi), so the two never drift apart. It isn't published as a
package yet, so the script builds it: Rust via rustup (~/.cargo/bin), the
toolchain Shabad OS pins (rust-toolchain.toml), then its Python binding. The
result is cached per commit in ~/.cache/bani-for-all/gurmukhi/<commit>; the
first build takes a couple of minutes. Without Rust the script stops: the app
expects transliteration.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import sqlite3
import subprocess
import sys
import tomllib
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parents[2]
LOCK_FILE = Path(__file__).with_name("shabados.lock.json")
SCHEMA_DIR = REPO_ROOT / "app/schemas/app.baniforall.data.db.GurbaniDatabase"
ASSET_DIR = REPO_ROOT / "app/src/main/assets/db"
CHECKOUT = Path(os.environ.get("SHABADOS_CHECKOUT", Path.home() / ".cache/bani-for-all/shabados"))
UPSTREAM = "https://github.com/shabados/shabados.git"
COLLECTIONS = "database/collections"
GURMUKHI_PACKAGE = "packages/gurmukhi"
GURMUKHI_CACHE = Path(os.environ.get("GURMUKHI_CACHE", Path.home() / ".cache/bani-for-all/gurmukhi"))
CARGO_BIN = Path.home() / ".cargo/bin"

# Scripture order for reading and for ranking search results.
SOURCE_ORDER = ["SGGS", "SDGR", "VBGJ", "KSBG", "GZNL", "ZNNL", "JBNL", "GJNL", "SRBL", "ARDS"]
# Display names: upstream stores lowercase scholarly transliterations.
SOURCE_NAMES = {
    "SGGS": "Sri Guru Granth Sahib",
    "SDGR": "Sri Dasam Granth",
    "VBGJ": "Vaaran Bhai Gurdas",
    "KSBG": "Kabitt Savaiye Bhai Gurdas",
    "GZNL": "Divan-i-Goya, Bhai Nand Lal",
    "ZNNL": "Zindagi Nama, Bhai Nand Lal",
    "JBNL": "Jot Bigas, Bhai Nand Lal",
    "GJNL": "Ganj Nama, Bhai Nand Lal",
    "SRBL": "Sarabloh Granth",
    "ARDS": "Ardaas",
}
# Daily banis first, in the order they are read; all others follow by name.
BANI_ORDER = ["JAPJ", "JAAP", "TPSS", "BNCP", "ANND", "RHRS", "SHLA", "ARDS"]

# --- First-letter search -----------------------------------------------------
# Must match app/src/main/java/app/baniforall/data/FirstLetters.kt.
VOWEL_CARRIERS = {
    "ਆ": "ਅ", "ਐ": "ਅ", "ਔ": "ਅ",
    "ਇ": "ੲ", "ਈ": "ੲ", "ਏ": "ੲ",
    "ਉ": "ੳ", "ਊ": "ੳ", "ਓ": "ੳ",
    "ਸ਼": "ਸ", "ਖ਼": "ਖ", "ਗ਼": "ਗ", "ਜ਼": "ਜ", "ਫ਼": "ਫ", "ਲ਼": "ਲ",
}
# Sant Lipi markup (variation selectors, joiners) and subscript reference digits.
MARKUP = re.compile("[︀-️‌‍₀-₉]")
VISHRAAMS = ";,."

# The source text follows Sant Lipi conventions, which only the Sant Lipi font
# renders. Convert them to standard Unicode so any Gurmukhi font works.
# Table copied from Shabad OS's gurmukhi library (MIT):
# packages/gurmukhi/src/unicode.rs, SANT_LIPI_TO_UNICODE_CONSORTIUM_REPLACEMENTS.
SANT_LIPI_TO_UNICODE = [
    ("︀︁ਯ", "੍ਯ"),  # half-yayya (pairin) variants
    ("︀ਯ", "੍ਯ"),
    ("︁ਯ", "ਯ"),
    ("ਂ‍ੀ", "ੀਂ"),  # bindi written before bihari
    # Not in upstream's table: a Sant Lipi presentation hint after bindi
    # (e.g. ਜਾਈਂ︀). Standard fonts ignore it, so drop it.
    ("ਂ︀", "ਂ"),
]
SANT_LIPI_LEFTOVER = re.compile("[︀-️‍]")


def sant_lipi_to_unicode(text: str) -> str:
    for old, new in SANT_LIPI_TO_UNICODE:
        text = text.replace(old, new)
    return text


def is_gurmukhi_letter(c: str) -> bool:
    o = ord(c)
    return 0x0A05 <= o <= 0x0A39 or 0x0A5C <= o <= 0x0A5E or 0x0A72 <= o <= 0x0A74


def words(text: str) -> list[str]:
    text = MARKUP.sub("", text).replace("-", " ")
    return [w.rstrip(VISHRAAMS) for w in text.split()]


def gurmukhi_first_letters(text: str) -> str:
    out = []
    for w in words(text):
        if not w:
            continue
        c = VOWEL_CARRIERS.get(w[0], w[0])
        if is_gurmukhi_letter(c):
            out.append(c)
    return "".join(out)


def strip_vishraams(text: str) -> str:
    return " ".join(words(text))


# --- Transliteration ---------------------------------------------------------
def gurmukhi_module(commit: str) -> Path:
    """Builds (or reuses) Shabad OS's `gurmukhi` Python binding for `commit`; returns its folder."""
    out = GURMUKHI_CACHE / commit
    if (out / "gurmukhi.py").exists() and (out / "libgurmukhi.so").exists():
        return out
    src = CHECKOUT / GURMUKHI_PACKAGE
    toolchain = tomllib.loads((src / "rust-toolchain.toml").read_text())["toolchain"]["channel"]
    rustup = CARGO_BIN / "rustup"
    if not rustup.exists():
        sys.exit("Transliteration needs Rust: install rustup (https://rustup.rs), then run this again.")
    # Only the host is needed; rust-toolchain.toml also lists iOS, Android and WASM targets.
    env = {**os.environ, "PATH": f"{CARGO_BIN}:{os.environ['PATH']}", "RUSTUP_TOOLCHAIN": toolchain}
    print(f"Building Shabad OS's gurmukhi library (Rust {toolchain}); the first time takes a few minutes")
    subprocess.run([str(rustup), "toolchain", "install", toolchain, "--profile", "minimal"], check=True, env=env)
    subprocess.run(["cargo", "build", "--release", "--locked", "--features", "bindgen"], cwd=src, check=True, env=env)
    lib = src / "target/release/libgurmukhi.so"
    tmp = out.with_name(out.name + ".tmp")
    subprocess.run(["rm", "-rf", str(tmp)], check=True)
    tmp.mkdir(parents=True)
    subprocess.run([str(src / "target/release/uniffi-bindgen"), "generate", "--library", str(lib),
                    "--language", "python", "--out-dir", str(tmp), "--no-format"], cwd=src, check=True, env=env)
    (tmp / "libgurmukhi.so").write_bytes(lib.read_bytes())
    subprocess.run(["rm", "-rf", str(out)], check=True)
    tmp.rename(out)
    return out


_gurmukhi = None


def _init_worker(module_dir: str) -> None:
    global _gurmukhi
    sys.path.insert(0, module_dir)
    import gurmukhi  # Shabad OS's library, built by gurmukhi_module()
    _gurmukhi = gurmukhi


def _transliterate(text: str) -> tuple[str, str]:
    """(English, Hindi) for one line, vishraam marks removed first."""
    plain = strip_vishraams(text)
    return (_gurmukhi.transcribe(plain, _gurmukhi.Script.LATIN),
            _gurmukhi.transcribe(plain, _gurmukhi.Script.DEVANAGARI))


def transliterate_all(texts: list[str], module_dir: Path) -> list[tuple[str, str]]:
    """Transliterates every line, in order, spread over the CPU's cores."""
    from concurrent.futures import ProcessPoolExecutor
    print(f"Transliterating {len(texts)} lines (English and Hindi)")
    with ProcessPoolExecutor(initializer=_init_worker, initargs=(str(module_dir),)) as pool:
        return list(pool.map(_transliterate, texts, chunksize=2000))


# --- Source checkout ---------------------------------------------------------
def git(*args: str, cwd: Path = CHECKOUT) -> str:
    return subprocess.run(["git", *args], cwd=cwd, check=True, capture_output=True, text=True).stdout.strip()


def ensure_checkout(commit: str | None) -> tuple[str, str]:
    """Check out the collections and the gurmukhi library at `commit` (None = latest main). Returns (sha, date)."""
    if not (CHECKOUT / ".git").exists():
        CHECKOUT.parent.mkdir(parents=True, exist_ok=True)
        print(f"Cloning {UPSTREAM} (sparse) into {CHECKOUT}")
        git("clone", "--filter=blob:none", "--sparse", "--no-checkout", "--depth", "1", UPSTREAM, str(CHECKOUT), cwd=CHECKOUT.parent)
    git("sparse-checkout", "set", COLLECTIONS, GURMUKHI_PACKAGE)
    print(f"Fetching {'latest main' if commit is None else commit[:12]}")
    git("fetch", "--depth", "1", "origin", commit or "main")
    git("checkout", "--quiet", "--detach", "FETCH_HEAD")
    return git("rev-parse", "HEAD"), git("show", "-s", "--format=%cI", "HEAD")


# --- Build -------------------------------------------------------------------
def load_dir(name: str) -> dict[str, dict]:
    root = CHECKOUT / COLLECTIONS / name
    return {p.stem: tomllib.loads(p.read_text("utf-8")) for p in sorted(root.rglob("*.toml"))}


def schema_file() -> Path:
    """The newest schema Room exported (e.g. 2.json)."""
    files = sorted(SCHEMA_DIR.glob("*.json"), key=lambda f: int(f.stem))
    if not files:
        sys.exit(f"No schema in {SCHEMA_DIR}. Build the app once so Room exports it.")
    return files[-1]


def create_schema(db: sqlite3.Connection) -> None:
    schema = json.loads(schema_file().read_text())["database"]
    for entity in schema["entities"]:
        table = entity["tableName"]
        db.execute(entity["createSql"].replace("${TABLE_NAME}", table))
        for index in entity.get("indices", []):
            db.execute(index["createSql"].replace("${TABLE_NAME}", table))
    for query in schema["setupQueries"]:
        db.execute(query)
    # Room reads user_version to decide whether the database needs creating or
    # migrating. Matching the schema version tells it: neither.
    db.execute(f"PRAGMA user_version = {schema['version']}")


def build(out: Path, commit: str, commit_date: str) -> dict[str, int]:
    module_dir = gurmukhi_module(commit)

    print("Reading TOML collections")
    sources, sections, authors = load_dir("sources"), load_dir("sections"), load_dir("authors")
    line_groups, banis = load_dir("line-groups"), load_dir("banis")
    lines = load_dir("lines")

    missing_sources = set(sources) - set(SOURCE_ORDER)
    source_order = SOURCE_ORDER + sorted(missing_sources)

    out.unlink(missing_ok=True)
    db = sqlite3.connect(out)
    create_schema(db)

    for i, sid in enumerate(source_order):
        if sid not in sources:
            continue
        name = sources[sid]["name"]
        db.execute("INSERT INTO sources VALUES (?,?,?,?)", (sid, SOURCE_NAMES.get(sid, name["Latn"].title()), name["Guru"], i))

    for aid, a in authors.items():
        db.execute("INSERT INTO authors VALUES (?,?,?)", (aid, a["name"].get("Latn"), a["name"].get("Guru")))

    # Walk sources → sections → shabads → lines to give every line its reading order.
    line_shabad: dict[str, str] = {}
    line_order: list[str] = []
    section_ord = shabad_ord = 0
    for sid in source_order:
        for sec_id in sources.get(sid, {}).get("sections", []):
            sec = sections[sec_id]
            db.execute("INSERT INTO sections VALUES (?,?,?,?,?)", (sec_id, sid, sec["name"].get("Latn"), sec["name"].get("Guru"), section_ord))
            section_ord += 1
            for lg_id in sec["lineGroups"]:
                lg = line_groups[lg_id]
                db.execute("INSERT INTO shabads VALUES (?,?,?,?)", (lg_id, sec_id, lg.get("author"), shabad_ord))
                shabad_ord += 1
                for line_id in lg["lines"]:
                    if line_id not in line_shabad:
                        line_shabad[line_id] = lg_id
                        line_order.append(line_id)

    # Lines outside any shabad (if any) go last, so nothing is dropped.
    unplaced = sorted(set(lines) - set(line_shabad))
    line_order += unplaced

    print(f"Writing {len(line_order)} lines")
    leftover_markup: list[tuple[str, str]] = []
    rows = []
    for line_id in line_order:
        content = lines[line_id]["content"]
        # Lines can have several primary readings; the first is the preferred one.
        primary = next(c for c in content if c["type"] == "primary")
        text = sant_lipi_to_unicode(primary["data"])
        if SANT_LIPI_LEFTOVER.search(text):
            leftover_markup.append((line_id, text))
        rows.append((line_id, primary, text))
    translits = transliterate_all([text for _, _, text in rows], module_dir)
    for ord_, ((line_id, primary, text), (english, hindi)) in enumerate(zip(rows, translits)):
        db.execute(
            "INSERT INTO lines (id, shabad_id, ord, gurmukhi, translit, translit_hi, first_letters,"
            " first_letters_latn, page, line_no) VALUES (?,?,?,?,?,?,?,?,?,?)",
            (
                line_id, line_shabad.get(line_id), ord_, text, english, hindi,
                gurmukhi_first_letters(text),
                None,  # first_letters_latn: unused, kept empty (see Entities.kt)
                primary.get("page"), primary.get("line"),
            ),
        )

    rest = sorted((b for b in banis if b not in BANI_ORDER), key=lambda b: banis[b]["name"]["Latn"])
    missing_lines = 0
    for i, bid in enumerate([b for b in BANI_ORDER if b in banis] + rest):
        bani = banis[bid]
        db.execute("INSERT INTO banis VALUES (?,?,?,?)", (bid, bani["name"]["Latn"], bani["name"]["Guru"], i))
        for s_i, section in enumerate(bani["sections"]):
            for l_i, line_id in enumerate(section["lines"]):
                if line_id not in lines:
                    missing_lines += 1
                    continue
                db.execute("INSERT INTO bani_lines VALUES (?,?,?,?)", (bid, s_i, l_i, line_id))

    info = {
        "shabados_commit": commit,
        "shabados_commit_date": commit_date,
        "translit": f"gurmukhi {commit[:12]}",
    }
    db.executemany("INSERT INTO data_info VALUES (?,?)", info.items())
    db.commit()
    db.execute("VACUUM")
    db.close()

    for line_id, text in leftover_markup[:10]:
        print(f"  unconverted Sant Lipi markup in {line_id}: {text!r}", file=sys.stderr)

    return {
        "unconverted_markup": len(leftover_markup),
        "sources": len(sources), "sections": section_ord, "shabads": shabad_ord,
        "lines": len(line_order), "unplaced_lines": len(unplaced),
        "banis": len(banis), "missing_bani_lines": missing_lines,
    }


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--update", action="store_true", help="move the pin to the latest commit on main")
    args = parser.parse_args()

    pinned = None if args.update else json.loads(LOCK_FILE.read_text())["commit"]
    commit, commit_date = ensure_checkout(pinned)
    if args.update:
        LOCK_FILE.write_text(json.dumps({"repo": UPSTREAM, "commit": commit, "date": commit_date}, indent=2) + "\n")
        print(f"Pinned {commit[:12]} ({commit_date})")

    ASSET_DIR.mkdir(parents=True, exist_ok=True)
    out = ASSET_DIR / "gurbani.db"
    stats = build(out, commit, commit_date)

    # The version changes whenever the database content changes, so the app
    # knows to replace its installed copy after an update.
    digest = hashlib.sha256(out.read_bytes()).hexdigest()[:16]
    (ASSET_DIR / "gurbani.version").write_text(digest + "\n")

    for k, v in stats.items():
        print(f"  {k:>20}: {v}")
    print(f"Wrote {out.relative_to(REPO_ROOT)} ({out.stat().st_size / 1e6:.1f} MB), version {digest}")


if __name__ == "__main__":
    main()
