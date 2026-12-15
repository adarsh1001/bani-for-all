"""Synthesizes the simran maala's bead sounds (app/src/main/res/raw/).

Our own sounds (MIT, like the app), made from scratch so no license needs
clearing: a small hard bead hitting another (once, or with a rebound), a few
damped tones plus a tiny burst of noise. Deterministic (fixed noise seed).

The maala offers Tick (bead_tick_high) and Pop (bead_pop):
- bead_tick.wav: the first tick (0.1.31), lower, around 2.3 kHz; not
  offered, kept to switch back.
- bead_tick_high.wav: higher and brighter, around 4.4 kHz, and a single
  hit (0.1.32): with a rebound it could sound like two ticks,
  "ta-tak", through a phone speaker.
- bead_pop.wav: a short, soft, low pop, 620 rising to 760 Hz (Dec 2026),
  after the pop of phone keyboards. Only that general character: the
  keyboard packs' recordings are often GPL, so never copy or trace one.

Run: python3 tools/sound/bead_tick.py
"""
import math
import random
import struct
import wave
from pathlib import Path

# The phone's own output rate (48 kHz on the S25+ and most phones), so
# SoundPool plays the tick as is, with no resampling (0.1.40; was 44.1 kHz).
RATE = 48000
LENGTH = 0.045  # seconds
OUT_DIR = Path(__file__).resolve().parents[2] / "app/src/main/res/raw"

# Per variant: tones as (frequency Hz, amplitude, decay time s), the bead's
# ring; and hits as (start s, loudness), the main click and a softer rebound.
VARIANTS = {
    "bead_tick": {
        "tones": [(2300, 1.0, 0.0050), (3700, 0.55, 0.0035), (5600, 0.30, 0.0022), (1250, 0.35, 0.0070)],
        "hits": [(0.0, 1.0), (0.0075, 0.42)],
    },
    "bead_tick_high": {
        "tones": [(4400, 1.0, 0.0040), (6600, 0.55, 0.0028), (9200, 0.30, 0.0018), (2900, 0.25, 0.0050)],
        "hits": [(0.0, 1.0)],
    },
}


def render(tones, hits) -> list[float]:
    rng = random.Random(108)

    def hit(t: float) -> float:
        if t < 0:
            return 0.0
        tone = sum(a * math.exp(-t / tau) * math.sin(2 * math.pi * f * t) for f, a, tau in tones)
        noise = rng.uniform(-1, 1) * 0.6 * math.exp(-t / 0.0007)
        return tone + noise

    samples = []
    for n in range(int(RATE * LENGTH)):
        t = n / RATE
        samples.append(sum(level * hit(t - start) for start, level in hits))
    # Fade the last 5 ms so the sound never ends in a click of its own.
    fade = int(RATE * 0.005)
    for i in range(fade):
        samples[-1 - i] *= i / fade
    return samples


def render_pop(start=620, end=760, bend=0.003, length=0.024, tau=0.009) -> list[float]:
    """One sine easing from [start] to [end] Hz, with a rounded 1 ms onset and a smooth fade to silence."""
    samples = []
    phase = 0.0
    for n in range(int(RATE * length)):
        t = n / RATE
        phase += 2 * math.pi * (end + (start - end) * math.exp(-t / bend)) / RATE
        rise = min(1.0, t / 0.001)
        onset = rise * rise * (3 - 2 * rise)
        samples.append(onset * math.cos(math.pi / 2 * t / length) * math.exp(-t / tau) * math.sin(phase))
    return samples


def write(name: str, samples: list[float]) -> None:
    peak = max(abs(s) for s in samples)
    out = OUT_DIR / f"{name}.wav"
    with wave.open(str(out), "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(RATE)
        w.writeframes(b"".join(struct.pack("<h", int(s / peak * 0.8 * 32767)) for s in samples))
    print(out, len(samples), "samples")


for name, v in VARIANTS.items():
    write(name, render(v["tones"], v["hits"]))
write("bead_pop", render_pop())
