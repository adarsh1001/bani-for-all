#!/usr/bin/env python3
"""
Builds the app icon's three adaptive-icon layers from Noto Sans Gurmukhi.

The design is our pick "K" from the keypad canvas ("Sunrise B: ੴ as
one unit"), in its colors "A", neela (the row "App icon: new background
colors"): a basanti sun rising behind an open book on a deep blue sky; ੴ printed across
the book, ੧ on the left page and the onkar on the right, over faint lines of
text. The letters are the real outlines of Noto Sans Gurmukhi (OFL), kept
here only for the icon (the app itself draws gurbani in Sant Lipi since Dec
2026); the icon carries the outlines, not the font.

Writes, in app/src/main/res/drawable/:
  ic_launcher_background.xml   the blue sky
  ic_launcher_foreground.xml   sun, rays, book, fold, lines and ੴ
  ic_launcher_monochrome.xml   one-color version for Android's themed icons:
                               sun and book as one silhouette, the letters cut
                               out of the pages, a gap between sun and book,
                               no lines or shading

Needs fontTools (MIT) and skia-pathops (BSD); only to build, never shipped:
  python3 -m venv /tmp/iconenv && /tmp/iconenv/bin/pip install fonttools skia-pathops
  /tmp/iconenv/bin/python tools/icon/build_icon.py

Coordinates are the adaptive icon's 108 x 108 canvas; launchers show about
the middle 72 (18..90), and every shape stays inside the 66-wide safe circle.
"""
from pathlib import Path

import pathops
from fontTools.pens.boundsPen import BoundsPen
from fontTools.pens.recordingPen import DecomposingRecordingPen
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.svgLib.path import parse_path
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont

ROOT = Path(__file__).resolve().parents[2]
FONT = ROOT / "tools/icon/NotoSansGurmukhi.ttf"
OUT = ROOT / "app/src/main/res/drawable"

# The sky, top to bottom over the visible part (18..90).
NAVY, BLUE, SKY = "#14286B", "#2450A4", "#4A8AD8"
# The Nishan Sahib's two colors: basanti for the sun, surmai for the ink.
BASANTI, SURMAI = "#F4C430", "#0E3759"
CREAM, FOLD = "#FFF4E0", "#D9C4A0"

# The open book as one spread, meeting at a soft fold on x = 54.
SPREAD = ("M28 49.5 C36 49 45 50 54 54 C63 50 72 49 80 49.5 L80 76 "
          "C72 75.5 63 77 54 80 C45 77 36 75.5 28 76 Z")
SUN = "M43 46 A11 11 0 1 0 65 46 A11 11 0 1 0 43 46 Z"
RAYS = "M54 30 V25.5 M42 35 L39 32 M66 35 L69 32 M38 46 H33.5 M70 46 H74.5"
FOLD_LINE = "M54 54.5 V79.5"


def text_lines(count=5, start=32.0, end=51.5):
    """Faint lines of text that follow the book: each is a blend of the left
    page's top and bottom edges (the curves in SPREAD), evenly spaced between
    them, cut to x start..end and mirrored onto the right page."""
    top = [(28, 49.5), (36, 49), (45, 50), (54, 54)]
    bottom = [(28, 76), (36, 75.5), (45, 77), (54, 80)]

    def blossom(points, *ts):
        for t in ts:
            points = [(a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t)
                      for a, b in zip(points, points[1:])]
        return points[0]

    def t_at(x):  # both edges have the same x positions, left to right
        low, high = 0.0, 1.0
        for _ in range(40):
            mid = (low + high) / 2
            low, high = (mid, high) if blossom(top, mid, mid, mid)[0] < x else (low, mid)
        return low

    a, b = t_at(start), t_at(end)
    parts = []
    for i in range(1, count + 1):
        k = i / (count + 1)
        line = [(p[0], p[1] + (q[1] - p[1]) * k) for p, q in zip(top, bottom)]
        cut = [blossom(line, *ts) for ts in ((a, a, a), (a, a, b), (a, b, b), (b, b, b))]
        for page in (cut, [(108 - x, y) for x, y in cut]):
            m, c1, c2, e = (f"{x:.2f} {y:.2f}" for x, y in page)
            parts.append(f"M{m} C{c1} {c2} {e}")
    return " ".join(parts)


LINES = text_lines()

# ੴ: 14 units tall, centred on y 64.5; its ੧ and its onkar each 1.26
# units off the fold (our choice; 2.52 until 1.9.11 was too far apart). The ੧ is drawn about 20% taller than it is inside ੴ (760 of
# the onkar's 883 font units, our choice) and comes from the font's weight
# 500 so its scaled-up strokes match the onkar's weight-600 strokes.
SIZE, CENTER_Y, GAP = 14.0, 64.5, 1.26
IK_HEIGHT, IK_WEIGHT, ONKAR_WEIGHT = 760, 500, 600


def glyph_contours(weight):
    """ੴ at a font weight, as (recording, bounds) per contour."""
    font = instantiateVariableFont(TTFont(FONT), {"wght": weight})
    glyphs = font.getGlyphSet()
    rec = DecomposingRecordingPen(glyphs)
    glyphs[font.getBestCmap()[ord("ੴ")]].draw(rec)
    contours, current = [], []
    for op, args in rec.value:
        current.append((op, args))
        if op in ("closePath", "endPath"):
            contours.append(current)
            current = []
    result = []
    for contour in contours:
        bounds = BoundsPen(glyphs)
        for op, args in contour:
            getattr(bounds, op)(*args)
        result.append((contour, bounds.bounds))
    return result


def to_path(contours, transform):
    path = pathops.Path()
    pen = TransformPen(path.getPen(), transform)
    for contour, _ in contours:
        for op, args in contour:
            getattr(pen, op)(*args)
    return path


def svg_path(d):
    path = pathops.Path()
    parse_path(d, path.getPen())
    return path


def path_data(path):
    pen = SVGPathPen(None, ntos=lambda v: f"{v:.3f}".rstrip("0").rstrip("."))
    path.draw(pen)
    return pen.getCommands()


def onkar_path():
    s = SIZE / 889                      # ੴ's height in font units: -6 to 883
    ty = CENTER_Y + (883 - 6) / 2 * s   # baseline
    regular = glyph_contours(ONKAR_WEIGHT)
    onkar = [c for c in regular if c[1][0] > 525]       # ਓ with its arc, and the bar
    tx = 54 + GAP - min(c[1][0] for c in onkar) * s     # left edge just off the fold
    lighter = glyph_contours(IK_WEIGHT)
    ik = min(lighter, key=lambda c: c[1][0])            # the ੧: leftmost contour
    b = ik[1]
    k = IK_HEIGHT / (b[3] - b[1]) * s
    ik_tx = (54 - GAP) - b[2] * k                    # right edge just off the fold
    letters = to_path(onkar, (s, 0, 0, -s, tx, ty))
    letters = pathops.op(letters, to_path([ik], (k, 0, 0, -k, ik_tx, ty)), pathops.PathOp.UNION)
    return letters


def vector(body, aapt=False):
    ns = ' xmlns:aapt="http://schemas.android.com/aapt"' if aapt else ""
    return (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        "<!-- Generated by tools/icon/build_icon.py: edit that, not this. -->\n"
        f'<vector xmlns:android="http://schemas.android.com/apk/res/android"{ns}\n'
        '    android:width="108dp"\n'
        '    android:height="108dp"\n'
        '    android:viewportWidth="108"\n'
        '    android:viewportHeight="108">\n'
        f"{body}"
        "</vector>\n"
    )


def gradient(start, end, stops):
    items = "".join(
        f'                <item android:offset="{o}" android:color="{c}" />\n' for o, c in stops
    )
    (sx, sy), (ex, ey) = start, end
    return (
        '        <aapt:attr name="android:fillColor">\n'
        f'            <gradient android:type="linear" android:startX="{sx}" android:startY="{sy}"\n'
        f'                android:endX="{ex}" android:endY="{ey}">\n'
        f"{items}"
        "            </gradient>\n"
        "        </aapt:attr>\n"
    )


def main():
    letters = path_data(onkar_path())

    background = vector(
        '    <path android:pathData="M0,0h108v108h-108z">\n'
        + gradient((0, 18), (0, 90), [(0, "#FF" + NAVY[1:]), (0.55, "#FF" + BLUE[1:]), (1, "#FF" + SKY[1:])])
        + "    </path>\n",
        aapt=True,
    )

    foreground = vector(
        f'    <path android:fillColor="{BASANTI}" android:pathData="{SUN}" />\n'
        f'    <path android:strokeColor="{BASANTI}" android:strokeWidth="2.4" android:strokeLineCap="round"\n'
        f'        android:pathData="{RAYS}" />\n'
        f'    <path android:fillColor="{CREAM}" android:pathData="{SPREAD}" />\n'
        f'    <path android:pathData="{SPREAD}">\n'
        + gradient((28, 0), (80, 0), [(0.38, "#008A5A2B"), (0.5, "#298A5A2B"), (0.62, "#008A5A2B")])
        + "    </path>\n"
        f'    <path android:strokeColor="{FOLD}" android:strokeWidth="0.7" android:pathData="{FOLD_LINE}" />\n'
        # Faint lines of text: surmai at 12% (0x1F).
        f'    <path android:strokeColor="#1F{SURMAI[1:]}" android:strokeWidth="1.1" android:strokeLineCap="round"\n'
        f'        android:pathData="{LINES}" />\n'
        f'    <path android:fillColor="{SURMAI}" android:pathData="{letters}" />\n',
        aapt=True,
    )

    # Themed icon: the system tints every opaque pixel one color, so the
    # letters are holes in the pages, and the sun stops 2 units short of the
    # book so the two don't merge into one blob.
    halo = svg_path(SPREAD)
    halo.stroke(4, pathops.LineCap.ROUND_CAP, pathops.LineJoin.ROUND_JOIN, 4)
    halo.convertConicsToQuads()  # round joins make conics, which path ops and Android lack
    halo = pathops.op(halo, svg_path(SPREAD), pathops.PathOp.UNION)
    sun = pathops.op(svg_path(SUN), halo, pathops.PathOp.DIFFERENCE)
    pages = pathops.op(svg_path(SPREAD), onkar_path(), pathops.PathOp.DIFFERENCE)
    monochrome = vector(
        f'    <path android:fillColor="#FFFFFFFF" android:pathData="{path_data(sun)}" />\n'
        f'    <path android:strokeColor="#FFFFFFFF" android:strokeWidth="2.4" android:strokeLineCap="round"\n'
        f'        android:pathData="{RAYS}" />\n'
        f'    <path android:fillColor="#FFFFFFFF" android:pathData="{path_data(pages)}" />\n'
    )

    (OUT / "ic_launcher_background.xml").write_text(background)
    (OUT / "ic_launcher_foreground.xml").write_text(foreground)
    (OUT / "ic_launcher_monochrome.xml").write_text(monochrome)
    print("wrote", ", ".join(f.name for f in sorted(OUT.glob("ic_launcher_*.xml"))))


if __name__ == "__main__":
    main()
