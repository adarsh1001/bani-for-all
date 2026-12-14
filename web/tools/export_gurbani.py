"""Generate static web data from the Bani For All Android SQLite asset."""

import argparse
import json
import sqlite3
from pathlib import Path

NITNEM = "JAPJ JAAP TPSS BNCP ANND RHRS SHLA ARDS".split()
MORE_FIRST = "ASKV SHZR TPDK ARTI SKMI SLK9".split()
DISPLAY = {
    "JAPJ": ("Japji Sahib", None),
    "TPSS": ("Tav Prasad Savaiye", "ਤ੍ਵ ਪ੍ਰਸਾਦਿ ਸਵਯੇ"),
    "BNCP": ("Chaupai Sahib", "ਚੌਪਈ ਸਾਹਿਬ"),
    "RHRS": ("Rehras Sahib", "ਰਹਰਾਸਿ ਸਾਹਿਬ"),
}
SHORT_NAMES = dict(zip(
    "SGGS SDGR VBGJ KSBG GZNL ZNNL JBNL GJNL SRBL ARDS".split(),
    ["Guru Granth Sahib", "Dasam Granth", "Vaaran Bhai Gurdas", "Kabitt Savaiye",
     "Divan-i-Goya", "Zindagi Nama", "Jot Bigas", "Ganj Nama", "Sarabloh Granth", "Ardaas"],
))


def export(database, output):
    output.mkdir(parents=True, exist_ok=True)
    files = []

    def write(filename, data):
        (output / filename).write_text(
            json.dumps(data, ensure_ascii=False, separators=(",", ":")) + "\n",
            encoding="utf-8",
        )
        files.append(filename)

    with sqlite3.connect(database.resolve().as_uri() + "?mode=ro", uri=True) as db:
        banis = []
        for id_, latin, guru in db.execute("SELECT id, name_latn, name_guru FROM banis ORDER BY ord"):
            name, subtitle = DISPLAY.get(id_, (latin, guru))
            banis.append({"id": id_, "name": name, "guru": subtitle or guru})
            write(f"bani-{id_}.json", list(db.execute("""
                SELECT l.id, l.gurmukhi, l.translit FROM bani_lines bl
                JOIN lines l ON l.id = bl.line_id WHERE bl.bani_id = ?
                ORDER BY bl.section_ord, bl.line_ord
            """, (id_,))))

        sources = []
        for id_, name in db.execute("SELECT id, name_latn FROM sources ORDER BY ord"):
            lines = list(db.execute("""
                SELECT l.id, l.gurmukhi, l.translit, l.shabad_id, l.first_letters, l.page, l.line_no
                FROM lines l JOIN shabads sh ON sh.id = l.shabad_id
                JOIN sections se ON se.id = sh.section_id
                WHERE se.source_id = ? ORDER BY l.ord
            """, (id_,)))
            sources.append({"id": id_, "name": name, "short": SHORT_NAMES.get(id_, name),
                            "maxAng": max((row[5] or 0 for row in lines), default=0)})
            write(f"source-{id_}.json", lines)

        version = dict(db.execute("SELECT key, value FROM data_info"))
        write("catalog.json", {
            "banis": banis, "nitnem": NITNEM, "sources": sources,
            "more": MORE_FIRST + [b["id"] for b in banis if b["id"] not in NITNEM + MORE_FIRST],
            "version": version, "files": files.copy(),
        })


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("database", type=Path)
    parser.add_argument("--output", type=Path, default=Path("dist/data"))
    args = parser.parse_args()
    export(args.database, args.output)
